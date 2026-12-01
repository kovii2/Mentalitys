package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.*;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import lombok.Generated;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.effect.MobEffects;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;


public class Sprint extends Module {
    public static Sprint INSTANCE;
    public final CheckBox keepSprint = checkbox("KeepSprint",false);
    public Sprint() {
        super("Sprint", "Само за тебя Стантит", Category.MOVEMENT);
        sub("Basic");INSTANCE=this;
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof AttackEvent e && this.keepSprint.getValue() && !e.isCancelled()) {
            int slot = mc.player.getInventory().getSelectedSlot();
            NetworkUtils.sendSilentPacket(new ServerboundSetCarriedItemPacket(slot % 8 + 1));
            NetworkUtils.sendSilentPacket(new ServerboundSetCarriedItemPacket(slot));
        }

        if (event instanceof SetSprintEvent e) {
            e.setSprint(
                    !mc.player.isSprinting()
                            && !mc.player.isFallFlying()
                            && mc.player.input.hasForwardImpulse()
                            && mc.player.isSprintingPossible(mc.player.getAbilities().flying)
                            && !mc.player.isSlowDueToUsingItem()
                            && (!mc.player.isMovingSlowly() || mc.player.isUnderWater())
                            && (!mc.player.horizontalCollision || mc.player.minorHorizontalCollision)
            );
        }

        if (event instanceof SprintEvent e && mc.player.isFallFlying()) {
            e.setSprinting(false);
        }
    }
    @Generated
    public CheckBox getKeepSprint() {
        return this.keepSprint;
    }
}