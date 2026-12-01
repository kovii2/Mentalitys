package cr7.mentality.kitty.module.impl.movement.fly;

import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class FlyMotion extends Choice {

    public final SliderSetting horizontalSpeed = slider("Скорость XZ", 1.2F, 0.1F, 5.0F, 0.05F);
    public final SliderSetting verticalSpeed = slider("Скорость Y", 0.6F, 0.1F, 3.0F, 0.05F);
    public final CheckBox hover = checkbox("Зависание", true);

    public FlyMotion() {
        super("Motion");
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof PlayerTickEvent tick && tick.getPhase() == PlayerTickEvent.Phase.PRE) {
            if (mc.player == null) return;

            double motionY = 0.0;
            if (mc.options.keyJump.isDown()) {
                motionY = verticalSpeed.getValue();
            } else if (mc.options.keyShift.isDown()) {
                motionY = -verticalSpeed.getValue();
            } else if (!hover.getValue()) {
                motionY = -0.04;
            }

            mc.player.setDeltaMovement(0.0, motionY, 0.0);

            if (MoveUtility.isMoving()) {
                MoveUtility.setSpeed(horizontalSpeed.getValue());
            }
        }
    }
}