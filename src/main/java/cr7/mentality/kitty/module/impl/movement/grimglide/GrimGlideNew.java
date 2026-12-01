package cr7.mentality.kitty.module.impl.movement.grimglide;

import cr7.mentality.enjoy.event.list.UpdateVelocityEvent;
import net.minecraft.client.player.LocalPlayer;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.kitty.module.impl.movement.GrimGlide;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class GrimGlideNew extends Choice {

    public GrimGlideNew() {
        super("Новый");
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof UpdateVelocityEvent elytraEvent) {
            if (elytraEvent.getEntity() instanceof LocalPlayer player) {
                if (!player.onGround() && player.isFallFlying()) {
                    elytraEvent.setOldVelocity(GrimGlide.calculateGlideVelocity(player));
                }
            }
        }
    }
}