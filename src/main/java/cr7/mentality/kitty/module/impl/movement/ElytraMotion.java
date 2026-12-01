package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.Client;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.UpdateVelocityEvent;
import cr7.mentality.kitty.module.impl.combat.AuraModule;
import lombok.Generated;
import lombok.Getter;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;


@Getter
public class ElytraMotion extends Module {

    public boolean active;
    public ElytraMotion() {
        super("ElytraMotion", "Остановка перед целью на элитрах", Category.MOVEMENT);sub("Basic");
    }

    @Override
    public void onDisable() {
        this.active = false;
        super.onDisable();
    }
    @Override
    public void onEvent(Event event) {
        if (event instanceof UpdateVelocityEvent e && e.getEntity() == mc.player) {
            AuraModule aura = Client.getInstance().moduleManager.getAuraModule();
            LivingEntity target =aura != null && aura.isEnabled() ?aura.getTarget() : null;
            if (target != null && !target.isFallFlying()) {
                double distance = player().getEyePosition().distanceTo(target.getBoundingBox().getCenter());
                if (distance < 2.5) {
                    e.setOldVelocity(Vec3.ZERO);
                    this.active = true;
                } else {
                    this.active = false;
                }
            } else {
                this.active = false;
            }
        }
    }

}