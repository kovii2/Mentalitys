package cr7.mentality.enjoy.event.list;

import cr7.mentality.enjoy.event.Event;
import lombok.Generated;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

@Getter
@Setter
public class UpdateVelocityEvent extends Event {
    private final LivingEntity entity;
    private Vec3 oldVelocity;


    @Generated
    public UpdateVelocityEvent(LivingEntity entity, Vec3 oldVelocity) {
        this.entity = entity;
        this.oldVelocity = oldVelocity;
    }
}