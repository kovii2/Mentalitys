package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.enjoy.event.Event;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.movement.speed.*;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;
import net.minecraft.world.effect.MobEffects;

public final class Speed extends Module {

    public static Speed INSTANCE;

    public final ChoiceSetting mode = choiceSetting("Mode",
            new SpeedMotion(),
            new SpeedMetaHvH(),
            new SpeedTargetSpeed()
    );

    public Speed() {
        super("Speed", "Игрок становится будто на лошади быстрой", Category.MOVEMENT);
        sub("Rage");
        INSTANCE = this;
    }

    @Override
    protected void onEnable() {
        mode.onEnabled();
    }

    @Override
    protected void onDisable() {
        mode.onDisabled();
    }

    @Override
    public void onEvent(Event event) {
        if (mc.player == null || mc.player.isSpectator()) return;
        mode.onEvent(event);
    }

    public static double getBaseMoveSpeed() {
        double baseSpeed = 0.2873D;
        if (mc.player != null && mc.player.hasEffect(MobEffects.SPEED)) {
            int amplifier = mc.player.getEffect(MobEffects.SPEED).getAmplifier();
            baseSpeed *= 1.0D + 0.2D * (amplifier + 1);
        }
        return baseSpeed;
    }
}