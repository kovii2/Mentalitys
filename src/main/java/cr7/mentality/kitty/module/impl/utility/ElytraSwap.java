package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.auxiliary.player.InventoryUtil;
import cr7.mentality.auxiliary.player.MoveBlockUtility;
import cr7.mentality.auxiliary.player.SwapManager;
import cr7.mentality.auxiliary.player.TaskUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.ClickEvent;
import cr7.mentality.enjoy.event.list.KeyboardInputEvent;
import cr7.mentality.enjoy.event.list.MouseInputEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public final class ElytraSwap extends Module {

    public final CheckBox autoFly = checkbox("Auto Fly", true);
    public final BindSetting swapKey = bind("Swap Key", GLFW.GLFW_KEY_UNKNOWN);
    public final BindSetting fireworkKey = bind("Firework Key", GLFW.GLFW_KEY_UNKNOWN);

    public boolean swap;
    public boolean firework;
    public boolean jumping;
    private boolean deployedElytra = false;

    public ElytraSwap() {
        super("ElytraSwap", "rtx", Category.UTILITY);
        sub("Equip");
    }

    @Override
    protected void onDisable() {
        this.swap = false;
        this.firework = false;
        this.jumping = false;
        this.deployedElytra = false;
        InventoryUtil.desyncCounter = 0.0F;
        SwapManager.INSTANCE.reset();
        MoveBlockUtility.unblock(this);
    }

    @EventTarget
    public void onKeyboardInput(KeyboardInputEvent event) {
        if (event.getAction() != GLFW.GLFW_PRESS || screen() != null || mc.player == null) return;

        if (this.swapKey.matches(event.getKey())) {
            this.swap = true;
        }
        if (this.fireworkKey.matches(event.getKey())) {
            this.firework = true;
        }
    }

    @EventTarget
    public void onMouseInput(MouseInputEvent event) {
        if (event.getAction() != GLFW.GLFW_PRESS || screen() != null || mc.player == null) return;

        if (this.swapKey.matchesMouse(event.getButton())) {
            this.swap = true;
            event.cancel();
        }
        if (this.fireworkKey.matchesMouse(event.getButton())) {
            this.firework = true;
            event.cancel();
        }
    }

    @EventTarget
    public void onPlayerInput(PlayerInputEvent event) {
        if (!inGame() || player() == null || mc.level == null) return;
        this.jumping = this.autoFly.getValue() && handleAutoFly(event);
    }

    private boolean handleAutoFly(PlayerInputEvent event) {
        LocalPlayer player = player();
        if (player == null || !player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
            this.deployedElytra = false;
            return false;
        }

        if (SwapManager.INSTANCE.waitSwapping || TaskUtil.hasTasks() || MoveBlockUtility.isFrozen() || player.isInWater()) {
            this.deployedElytra = false;
            return false;
        }

        if (player.isFallFlying()) {
            this.deployedElytra = false;
            return false;
        }

        if (player.onGround()) {
            this.deployedElytra = false;

            double effectiveJumpHeight = player.maxUpStep();
            Vec3 allowedMovement = player.collide(new Vec3(0.0, effectiveJumpHeight, 0.0));
            if (allowedMovement.y < 0.5) {
                return false;
            }

            event.setJump(true);
            return true;
        } else {
            double ySpeed = player.getDeltaMovement().y;

            if (ySpeed < 0.15 && player.fallDistance > 0.04F) {
                event.setJump(true);
                if (!this.deployedElytra) {
                    player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
                    player.startFallFlying();
                    this.deployedElytra = true;
                }
                return true;
            } else {
                event.setJump(false);
                return true;
            }
        }
    }

    @EventTarget
    public void onClick(ClickEvent event) {
        if (GuiWalk.INSTANCE != null && GuiWalk.INSTANCE.isEnabled()) return;

        if (screen() instanceof InventoryScreen && this.jumping && event.getType() == ClickEvent.Type.PRE && !ClickEvent.skip) {
            int containerId = event.getContainerId();
            int slot = event.getSlot();
            int button = event.getButton();
            ContainerInput input = event.getContainerInput();
            TaskUtil.addTask(1, () -> {
                ClickEvent.skip = true;
                if (mc.gameMode != null && player() != null) {
                    mc.gameMode.handleContainerInput(containerId, slot, button, input, player());
                }
                ClickEvent.skip = false;
            });

            event.cancel();
        }
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;
        if (!inGame() || player() == null) return;

        LocalPlayer player = player();

        if (this.swap && !SwapManager.INSTANCE.waitSwapping) {
            this.swap = false;
            boolean toElytra = player.getItemBySlot(EquipmentSlot.CHEST).getItem() != Items.ELYTRA;
            InventoryUtil.swapArmor(toElytra);
        }

        if (!player.isFallFlying() || player.onGround()) {
            this.firework = false;
            return;
        }

        if (this.firework && !SwapManager.INSTANCE.waitSwapping) {
            this.firework = false;
            InventoryUtil.legitThrow(Items.FIREWORK_ROCKET);
        }
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (!inGame() || player() == null) return;

        if (event.getPacket() instanceof ServerboundContainerClosePacket closePacket && screen() instanceof InventoryScreen && this.jumping) {
            if (GuiWalk.INSTANCE != null && GuiWalk.INSTANCE.isEnabled()) return;
            TaskUtil.addTask(1, () -> NetworkUtils.sendSilentPacket(closePacket));
            event.cancel();
            return;
        }

        if (event.getPacket() instanceof ClientboundContainerSetContentPacket packet && !InventoryUtil.savedItems.isEmpty()) {
            if (InventoryUtil.desyncCounter >= 2.0F) {
                InventoryUtil.savedItems = NonNullList.withSize(36, ItemStack.EMPTY);
                return;
            }

            int matches = 0;
            for (int i = 0; i < 36; i++) {
                int value = i + 9;
                if (value < packet.items().size()) {
                    ItemStack serverItem = packet.items().get(value);
                    int targetIndex = value >= 36 ? value - 36 : value;
                    if (targetIndex < InventoryUtil.savedItems.size() && serverItem.getItem().equals(InventoryUtil.savedItems.get(targetIndex).getItem())) {
                        matches++;
                    }
                }
            }

            ItemStack lastItem = packet.items().isEmpty() ? ItemStack.EMPTY : packet.items().getLast();
            if (matches >= 36 || (matches >= 34 && (lastItem.is(Items.FIREWORK_ROCKET) || InventoryUtil.desyncCounter == 0.0F))) {
                if (matches >= 36 || (matches >= 34 && InventoryUtil.desyncCounter == 0.0F && !lastItem.is(Items.FIREWORK_ROCKET))) {
                    InventoryUtil.desyncCounter++;
                }
                event.cancel();
            }
        }

        if (event.getPacket() instanceof ClientboundContainerSetSlotPacket packet && InventoryUtil.desyncCounter == 0.0F && packet.getItem().is(Items.FIREWORK_ROCKET)) {
            event.cancel();
        }
    }
}