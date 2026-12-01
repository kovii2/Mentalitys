package cr7.mentality.enjoy.event.list;

import lombok.Getter;
import cr7.mentality.enjoy.event.Event;


@Getter
public final class KeyboardInputEvent extends Event {
    private long window;
    private int key;
    private int scanCode;
    private int action;
    private int modifiers;

    public KeyboardInputEvent set(long window, int key, int scanCode, int action, int modifiers) {
        this.setCancelled(false);
        this.window = window;
        this.key = key;
        this.scanCode = scanCode;
        this.action = action;
        this.modifiers = modifiers;
        return this;
    }
}