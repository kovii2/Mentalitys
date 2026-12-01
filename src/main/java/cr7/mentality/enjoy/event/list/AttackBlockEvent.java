package cr7.mentality.enjoy.event.list;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import cr7.mentality.enjoy.event.Event;


@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public final class AttackBlockEvent extends Event {
    private BlockPos pos;
    private Direction direction;
}