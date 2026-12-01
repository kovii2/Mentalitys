package cr7.mentality.enjoy.event.list;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import cr7.mentality.enjoy.event.Event;


@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public final class BlockBreakEvent extends Event {
    private BlockPos pos;
    private BlockState state;

    public BlockBreakEvent(BlockPos pos) {
        this.pos = pos;
    }
}