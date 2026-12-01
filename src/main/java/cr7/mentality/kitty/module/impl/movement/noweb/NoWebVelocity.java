package cr7.mentality.kitty.module.impl.movement.noweb;

import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.impl.movement.NoWeb;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class NoWebVelocity extends Choice {
    public final CheckBox grimusik = checkbox("Lg test",true);
    public final SliderSetting horizontal = slider("Скорость XZ", 0.45f, 0.05f, 2.0f, 0.01f).visible(()->!grimusik.get());
    public final SliderSetting vertical = slider("Скорость Y", 0.40f, 0.05f, 2f, 0.01f).visible(()->!grimusik.get());

    public NoWebVelocity() {
        super("Velocity");
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof PlayerTickEvent tick && tick.getPhase() == PlayerTickEvent.Phase.PRE) {
            if (!NoWeb.isInCobweb()) return;

            double targetY = mc.player.getDeltaMovement().y;
            if (mc.options.keyJump.isDown()) {
                targetY = grimusik.get() ? 0 : vertical.get();
            } else if (mc.options.keyShift.isDown()) {
                targetY = grimusik.get() ? -1.5f : -vertical.get();
            }

            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, targetY, mc.player.getDeltaMovement().z);

            if (MoveUtility.isMoving()) {
                MoveUtility.setSpeed(grimusik.get() ? 0.63f : -horizontal.get());
            }
        }
    }
}