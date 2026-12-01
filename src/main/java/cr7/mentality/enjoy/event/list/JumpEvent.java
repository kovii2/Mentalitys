package cr7.mentality.enjoy.event.list;

import lombok.*;
import lombok.experimental.FieldDefaults;
import net.minecraft.world.entity.player.Player;
import cr7.mentality.enjoy.event.Event;


@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class JumpEvent extends Event {
    Player player;
}
