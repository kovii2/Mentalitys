package cr7.mentality.kitty.module.impl.movement.speed;

import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.impl.movement.Speed;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class SpeedMotion extends Choice {
    public final SliderSetting motionSpeed = slider("Скорость Motion", 1.35F, 0.5F, 3.0F, 0.05F);
    public final CheckBox jump = checkbox("Прыгать", true);

    public SpeedMotion() {
        super("Motion");
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof PlayerTickEvent tick && tick.getPhase() == PlayerTickEvent.Phase.PRE) {
            if (!MoveUtility.isMoving()) return;

            if (this.jump.getValue() && mc.player.onGround()) {
                mc.player.jumpFromGround();
            }

            double baseSpeed = Speed.getBaseMoveSpeed() * this.motionSpeed.getValue();
            double currentSpeed = Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z);
            double targetSpeed = mc.player.onGround() ? baseSpeed : Math.max(currentSpeed, baseSpeed * 0.985);

            MoveUtility.setSpeed(targetSpeed);
        }
    }
}