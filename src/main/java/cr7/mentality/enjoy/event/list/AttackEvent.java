package cr7.mentality.enjoy.event.list;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import net.minecraft.world.entity.Entity;
import cr7.mentality.enjoy.event.Event;


@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public final class AttackEvent extends Event {
    private Entity target;
}