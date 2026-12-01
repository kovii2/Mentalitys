package cr7.mentality.enjoy.event.list;

import cr7.mentality.enjoy.event.Event;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class ContinueAttackEvent extends Event {
    private final Phase phase;
    private boolean down;

    public enum Phase {
        PRE, POST, INSTANT_CHECK
    }
}