package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.enjoy.event.Event;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.movement.fly.FlyMotion;
import cr7.mentality.kitty.module.impl.movement.fly.FlyVanilla;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;


public final class Fly extends Module {

    public static Fly INSTANCE;

    public final ChoiceSetting mode = choiceSetting("Mode",
            new FlyVanilla(),
            new FlyMotion()
    );

    public Fly() {
        super("Fly", "Позволяет летать в воздухе", Category.MOVEMENT);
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
}