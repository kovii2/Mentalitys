package cr7.mentality.enjoy.event.list;

import lombok.Getter;
import cr7.mentality.enjoy.event.Event;


@Getter
public final class CharacterInputEvent extends Event {
    private long window;
    private int codePoint;

    public CharacterInputEvent set(long window, int codePoint) {
        this.setCancelled(false);
        this.window = window;
        this.codePoint = codePoint;
        return this;
    }
}