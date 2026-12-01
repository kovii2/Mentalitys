package cr7.mentality.kitty.module.impl.movement.fly;

import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class FlyVanilla extends Choice {

    public final SliderSetting speed = slider("Скорость", 1.0F, 0.1F, 5.0F, 0.1F);

    public FlyVanilla() {
        super("Vanilla");
    }

    @Override
    public void onEnabled() {
        if (mc.player != null) {
            mc.player.getAbilities().mayfly = true;
            mc.player.getAbilities().flying = true;
        }
    }

    @Override
    public void onDisabled() {
        if (mc.player != null && !mc.player.isCreative() && !mc.player.isSpectator()) {
            mc.player.getAbilities().mayfly = false;
            mc.player.getAbilities().flying = false;
        }
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof PlayerTickEvent tick && tick.getPhase() == PlayerTickEvent.Phase.PRE) {
            if (mc.player == null) return;
            mc.player.getAbilities().mayfly = true;
            mc.player.getAbilities().setFlyingSpeed(0.05F * speed.getValue());
        }
    }
}