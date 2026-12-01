package cr7.mentality.enjoy.event.list;

import net.minecraft.world.entity.Entity;
import cr7.mentality.enjoy.event.Event;


public class EntityAddEvent extends Event {
    private final Entity entity;

    public EntityAddEvent(Entity entity) {
        this.entity = entity;
    }

    public Entity getEntity() {
        return this.entity;
    }
}