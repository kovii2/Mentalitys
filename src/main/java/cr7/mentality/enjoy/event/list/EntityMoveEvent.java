package cr7.mentality.enjoy.event.list;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.enjoy.event.Event;

@Getter
@Setter
public final class EntityMoveEvent extends Event {
    private Vec3 movement;
    private final MoverType type;

    public EntityMoveEvent(Vec3 movement, MoverType type) {
        this.movement = movement;
        this.type = type;
    }
}