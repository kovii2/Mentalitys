package cr7.mentality.enjoy.event.list;

import cr7.mentality.enjoy.event.Event;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class AttackConsumeClickEvent extends Event {
    private boolean pressed;
}