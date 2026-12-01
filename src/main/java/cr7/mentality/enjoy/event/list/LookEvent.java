package cr7.mentality.enjoy.event.list;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import cr7.mentality.enjoy.event.Event;


@Getter
@Setter
@AllArgsConstructor
public class LookEvent extends Event {
    private double cursorDeltaX;
    private double cursorDeltaY;
}