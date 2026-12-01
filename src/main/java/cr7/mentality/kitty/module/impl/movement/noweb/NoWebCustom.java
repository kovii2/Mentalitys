package cr7.mentality.kitty.module.impl.movement.noweb;

import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.impl.movement.NoWeb;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class NoWebCustom extends Choice {

    public final SliderSetting customHorizontal = slider("Горизонтальная скорость", 0.19175f, 0.01f, 1.5f, 0.001f);
    public final SliderSetting customVertical = slider("Вертикальная скорость", 0.995f, 0.01f, 1.5f, 0.001f);

    public NoWebCustom() {
        super("Custom");
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof PlayerTickEvent tick && tick.getPhase() == PlayerTickEvent.Phase.PRE) {
            if (!NoWeb.isInCobweb()) return;

            double targetY = 0.0;
            if (mc.options.keyJump.isDown()) {
                targetY = customVertical.getValue();
            } else if (mc.options.keyShift.isDown()) {
                targetY = -customVertical.getValue();
            }

            mc.player.setDeltaMovement(0.0, targetY, 0.0);
            MoveUtility.setSpeed(customHorizontal.getValue());
        }
    }
}