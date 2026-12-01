package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.auxiliary.player.InventoryUtil;
import cr7.mentality.auxiliary.player.SwapManager;
import cr7.mentality.auxiliary.player.TaskUtil;
import cr7.mentality.cc.utils.RayTraceUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.KeyboardInputEvent;
import cr7.mentality.enjoy.event.list.MouseInputEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.render.ViewModel;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.sosiski.friend.FriendManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

public final class ClickAction extends Module {

    public final BindSetting key = bind("Pearl", GLFW.GLFW_KEY_UNKNOWN);
    private final BindSetting keyf = bind("Friend Add", KeyUtil.UNBOUND);

    private boolean throwQueued = false;

    public ClickAction() {
        super("ClickAction", "Кидает по бинду чё-то", Category.UTILITY);
        sub("Equip");
    }

    @Override
    protected void onDisable() {
        reset();
    }

    private void reset() {
        throwQueued = false;
        SwapManager.INSTANCE.reset();
        InventoryUtil.desyncCounter = 0.0F;
    }

    private boolean isMenuOpen() {
        if (PanelRefractions.isOpen() || PanelRefractions.isTyping()) return true;
        if (ViewModel.INSTANCE != null && ViewModel.INSTANCE.isEditorOpen()) return true;
        try { if (screen() != null) return true; } catch (Throwable ignored) {}
        try { if (mc.gui != null && mc.gui.screen() != null) return true; } catch (Throwable ignored) {}
        return false;
    }

    @EventTarget
    public void onKeyboardInput(KeyboardInputEvent event) {
        if (isMenuOpen()) return;
        if (event.getAction() == GLFW.GLFW_PRESS && keyf.matches(event.getKey())) {
            handleAction();
        }
        if (event.getAction() == GLFW.GLFW_PRESS && key.matches(event.getKey())) {
            queueThrow();
        }
    }

    @EventTarget
    public void onMouseInput(MouseInputEvent event) {
        if (isMenuOpen()) return;
        if (event.getAction() == GLFW.GLFW_PRESS && keyf.matchesMouse(event.getButton())) {
            if (handleAction()) {
                event.cancel();
            }
        }
        if (event.getAction() == GLFW.GLFW_PRESS && key.matchesMouse(event.getButton()) && queueThrow()) {
            event.cancel();
        }
    }

    private boolean queueThrow() {
        if (isMenuOpen() || mc.player == null) return false;
        if (SwapManager.INSTANCE.waitSwapping || TaskUtil.hasTasks()) return false;

        throwQueued = true;
        return true;
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;

        if (!inGame() || player() == null || mc.gameMode == null || isMenuOpen()) {
            throwQueued = false;
            return;
        }

        if (InventoryUtil.desyncCounter > 0.0F) {
            InventoryUtil.desyncCounter -= 1.0F;
        }

        if (throwQueued) {
            throwQueued = false;

            LocalPlayer player = player();
            if (SwapManager.INSTANCE.waitSwapping || TaskUtil.hasTasks()) return;
            if (player.getCooldowns().isOnCooldown(new ItemStack(Items.ENDER_PEARL))) return;

            InventoryUtil.legitThrow(Items.ENDER_PEARL);
        }
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (player() == null) return;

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
            if (matches >= 36 || (matches >= 34 && (lastItem.is(Items.ENDER_PEARL) || InventoryUtil.desyncCounter == 0.0F))) {
                if (matches >= 36 || (matches >= 34 && InventoryUtil.desyncCounter == 0.0F && !lastItem.is(Items.ENDER_PEARL))) {
                    InventoryUtil.desyncCounter++;
                }
                event.cancel();
            }
        }

        if (event.getPacket() instanceof ClientboundContainerSetSlotPacket packet && InventoryUtil.desyncCounter == 0.0F && packet.getItem().is(Items.ENDER_PEARL)) {
            event.cancel();
        }
       // }
    }

    private boolean handleAction() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) return false;

        Entity target = RayTraceUtils.getTargetEntity(6.0);
        if (target instanceof Player player && player != mc.player) {
            String name = player.getGameProfile().name();
            boolean added = FriendManager.getInstance().toggle(name);
            if (added) {
                ChatUtil.success("Игрок §a" + name + "§r добавлен в список друзей!");
            } else {
                ChatUtil.error("Игрок §c" + name + "§r удален из списка друзей!");
            }
            return true;
        }
        return false;
    }
}