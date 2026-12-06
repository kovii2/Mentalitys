package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.enjoy.event.list.ItemsUseEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;

import java.lang.classfile.instruction.NewMultiArrayInstruction;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class NoSlow extends Module {
    public static NoSlow INSTANCE;

    public final ModeSetting mode = mode("Mode", "Huita", "Huita", "Tick", "FunTime", "Vanilla");
    public final ModeSetting ftWeapon = mode("FT Weapon", "Crossbow", "Crossbow", "Bow", "Both").visible(() -> mode.is("FunTime"));
    public final MultiModeSetting items = multiMode("Items", "Food/Potions", "Bow", "CrossBow", "Shield").visible(() -> !mode.is("Huita") ,()->!mode.is("FunTime"));
    public final CheckBox sprint = checkbox("Keep Sprint", true);

    private int grimTickCounter = 0;
    private final Queue<ServerboundPongPacket> DelayedPongs = new ConcurrentLinkedQueue<>();
    private volatile int stage = 0;
    private int stageticks = 0;
    private boolean MovementSent = false;
    private boolean InternalAction = false;
    private volatile int PingId = Integer.MIN_VALUE;

    public NoSlow() {
        super("NoSlow", "nd", Category.MOVEMENT);
        sub("Rage");
        INSTANCE = this;
    }

    @Override
    public void onDisable() {
        resets();
        super.onDisable();

    }

    @EventTarget
    public void onItemUseSlowdown(ItemsUseEvent itemsUseEvent) {
        if (!inGame() || player() == null) return;
        LocalPlayer player = player();
        if (itemsUseEvent.getStage() == ItemsUseEvent.Stage.Use) {
            if (mode.is("Vanilla")) {
                if (isApplicable(player.getUseItem())) {
                    applySprint(player);
                    itemsUseEvent.cancel();
                }
                return;
            }
            if (mode.is("Tick")) {
                if (isApplicable(player.getUseItem())) {applySprint(player);if (mc.player.tickCount %2 ==0) {
                    itemsUseEvent.cancel();}}
                return;
            }
            if (mode.is("FunTime")) {
                boolean isCrossbow = player.getUseItem().is(Items.CROSSBOW);
                boolean isBow = player.getUseItem().is(Items.BOW);
                boolean matched = (ftWeapon.is("Crossbow") && isCrossbow) || (ftWeapon.is("Bow") && isBow) || (ftWeapon.is("Both") && (isCrossbow || isBow));
                if (matched) {
                    if (player.getTicksUsingItem() <= 4) {
                        NetworkUtils.sendPacket(new ServerboundUseItemPacket(player.getUsedItemHand(), 0, player.getYRot(), player.getXRot()));
                    }
                    applySprint(player);
                    itemsUseEvent.cancel();
                }
                return;
            }
            if (mode.is("Huita")) {
                ItemUseAnimation anim = player.getUseItem().getUseAnimation();
                if ( anim == ItemUseAnimation.CROSSBOW  ) return;
                if (stage == 7) {
                    applySprint(player);
                    itemsUseEvent.cancel();
                }
            }
        }
        if (itemsUseEvent.getStage() == ItemsUseEvent.Stage.Start) {
            if (mode.is("Huita")) {
                if (InternalAction) return;
                if (stage != 0) {
                    itemsUseEvent.cancel();
                    return;
                }
                if (itemsUseEvent.getHand() != InteractionHand.MAIN_HAND) return;
                ItemUseAnimation useAction = player.getMainHandItem().getUseAnimation();
                if (useAction != ItemUseAnimation.EAT && useAction != ItemUseAnimation.DRINK && useAction != ItemUseAnimation.BOW ) return;
                stage = 1;
                stageticks = 0;
                MovementSent = false;
            }
        }
    }

    @EventTarget
    public void onPlayerTick(PlayerTickEvent event) {
        if (!event.isPre() || !inGame() || player() == null || mc.gameMode == null) return;
        LocalPlayer player = player();
        if (mode.is("Huita") && stage != 0) {
            stageticks++;
            if (stage < 7 && !mc.options.keyUse.isDown()) {
                resets();
                return;
            }
            if (stage == 1 && MovementSent) {
                stage = 2;stageticks = 0;MovementSent = false;InternalAction = true;
                try {
                    NetworkUtils.sendPacket(new ServerboundPlayerActionPacket(Action.RELEASE_USE_ITEM, BlockPos.ZERO, Direction.DOWN));
                } finally {
                    InternalAction = false;
                }
            } else if (stage == 4 && MovementSent) {
                InternalAction = true;
                try {
                    PingId = Integer.MIN_VALUE;
                    mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                } finally {
                    InternalAction = false;
                }
                if (player.isUsingItem()) {
                    stage = 5;stageticks = 0;
                }
            } else if (stage >= 7 && !player.isUsingItem()) {
                resets();
                return;
            }
            if (stageticks > (stage == 7 ? 80 : 40)) {
                resets();
            }
        }
    }

    @EventTarget
    public void onPacket(PacketEvent packetEvent) {
        if (!inGame() || player() == null || !mode.is("Huita")) return;

        if (packetEvent.isReceive()) {
            Packet<?> packet = packetEvent.getPacket();
            if (packet instanceof ClientboundSetEntityDataPacket entityTrackerUpdateS2CPacket && entityTrackerUpdateS2CPacket.id() == player().getId()) {
                for (DataValue<?> serializedEntry : entityTrackerUpdateS2CPacket.packedItems()) {
                    if (serializedEntry.id() == 8 && serializedEntry.value() instanceof Byte byteValue) {
                        boolean flag = (byteValue & 1) != 0;
                        if (stage == 2 && !flag) {
                            stage = 3;stageticks = 0;
                        } else if (stage == 5 && flag) {
                            stage = 6;stageticks = 0;PingId = Integer.MIN_VALUE;
                        }
                        break;
                    }
                }
            }
            if (stage == 6 && PingId == Integer.MIN_VALUE && packet instanceof ClientboundPingPacket commonPingS2CPacket) {
                PingId = commonPingS2CPacket.getId();
            }
        }

        if (packetEvent.isSend()) {
            Packet<?> packet = packetEvent.getPacket();
            if (packet instanceof ServerboundMovePlayerPacket && stage >= 1 && stage <= 4) {MovementSent = true;}
            if (packet instanceof ServerboundPongPacket commonPongC2SPacket) {
                if (stage == 3) {
                    stage = 4;stageticks = 0;
                } else if (stage == 6) {
                    if (commonPongC2SPacket.getId() == PingId) {
                        stage = 7;stageticks = 0;
                        packetEvent.cancel();
                        DelayedPongs.add(commonPongC2SPacket);
                    }
                } else if (stage == 7) {
                    packetEvent.cancel();
                    DelayedPongs.add(commonPongC2SPacket);
                }
            }
            if (packet instanceof ServerboundPlayerActionPacket actionPacket && actionPacket.getAction() == Action.RELEASE_USE_ITEM && stage != 0 && !InternalAction) {
                resets();
            }
        }
    }

    private void resets() {
        stage = 0;
        stageticks = 0;
        MovementSent = false;
        InternalAction = false;
        PingId = Integer.MIN_VALUE;
        if (mc.getConnection() != null) {
            ServerboundPongPacket pong;
            while ((pong = DelayedPongs.poll()) != null) {
                NetworkUtils.sendSilentPacket(pong);
            }
        } else {
            DelayedPongs.clear();
        }

    }

    public void applySprint(LocalPlayer player) {
        if (!sprint.getValue()) return;
        if (!player.isShiftKeyDown() && !player.horizontalCollision && player.getFoodData().getFoodLevel() > 6 && !player.hasEffect(MobEffects.BLINDNESS)) {
            player.setSprinting(true);
        }
    }

    public boolean canSprint(LocalPlayer player) {
        if (!sprint.getValue() || !player.isUsingItem()) return false;
        if (mode.is("Vanilla")) return true;
        if (mode.is("Tick") || mode.is("FunTime")) return grimTickCounter >= 1;
        if (mode.is("Huita")) return stage == 7;

        return false;
    }

    private boolean isApplicable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ItemUseAnimation anim = stack.getUseAnimation();

        if (anim == ItemUseAnimation.EAT || anim == ItemUseAnimation.DRINK) {
            return items.isEnabled("Food/Potions");
        }
        if (anim == ItemUseAnimation.BOW) {
            return items.isEnabled("Bow");
        }
        if (anim == ItemUseAnimation.BLOCK) {
            return items.isEnabled("Shield");
        }
        if (anim == ItemUseAnimation.CROSSBOW) {
            return items.isEnabled("CrossBow");
        }
        return true;
    }
}