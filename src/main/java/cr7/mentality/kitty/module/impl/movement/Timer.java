package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.Client;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;


public class Timer extends Module {

    public final SliderSetting speed = slider("Speed", 2.0F, 0.1F, 10.0F,0.1f);

    public Timer() {
        super("Timer", "Ускоряет время (типо остановка времени в школе)", Category.MOVEMENT);
        sub("Rage");
    }

    @Override
    protected void onEnable() {
        Client.Timer = speed.getValue();
    }

    @Override
    protected void onDisable() {
        Client.Timer = 1.0F;
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() == PlayerTickEvent.Phase.PRE) {
            Client.Timer = speed.getValue();
        }
    }
}