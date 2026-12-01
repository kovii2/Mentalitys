package cr7.mentality.enjoy.event.list;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.enjoy.event.Event;

@Getter
@Setter
@AllArgsConstructor
public class FireworkEvent extends Event {
    private final LivingEntity boostedEntity;
    private final Vec3 oldVelocity;
    private Vec3 velocity;
}