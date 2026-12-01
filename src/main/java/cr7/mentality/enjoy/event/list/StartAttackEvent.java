package cr7.mentality.enjoy.event.list;

import cr7.mentality.enjoy.event.Event;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class StartAttackEvent extends Event {
    private final Phase phase;

    public enum Phase {
        PRE, POST
    }
}