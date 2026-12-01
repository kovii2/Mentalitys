package cr7.mentality.enjoy.event.list;

import cr7.mentality.enjoy.event.Event;
import lombok.*;

public final class SetSprintEvent extends Event {
    private boolean sprinting;
    @Generated
    public void setSprint(boolean sprinting) {
        this.sprinting = sprinting;
    }
    @Generated
    public boolean isSprint() {
        return this.sprinting;
    }

    @Generated
    public SetSprintEvent(boolean sprinting) {
        this.sprinting = sprinting;
    }
}