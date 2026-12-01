package cr7.mentality.enjoy.event.list;

import cr7.mentality.enjoy.event.Event;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public final class SprintEvent extends Event {
    private boolean sprinting = true;
}