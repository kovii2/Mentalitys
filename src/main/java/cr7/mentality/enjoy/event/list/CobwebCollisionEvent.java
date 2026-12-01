package cr7.mentality.enjoy.event.list;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import cr7.mentality.enjoy.event.Event;

@Getter
@Setter
public final class CobwebCollisionEvent extends Event {
    private final BlockPos pos;
    private final Entity entity;

    public CobwebCollisionEvent(BlockPos pos, Entity entity) {
        this.pos = pos;
        this.entity = entity;
    }
}