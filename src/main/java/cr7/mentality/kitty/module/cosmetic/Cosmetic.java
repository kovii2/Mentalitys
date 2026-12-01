package cr7.mentality.kitty.module.cosmetic;

import cr7.mentality.IMinecraft;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventListener;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.kitty.module.settings.SettingHolder;
import lombok.Getter;


@Getter
public abstract class Cosmetic extends SettingHolder implements EventListener<Event>, IMinecraft {
    private final String name;
    private final String description;
    private boolean state;

    protected Cosmetic(String name, String description) {
        this.name = name;
        this.description = description;
        Cosmetics.register(this);
    }

    public boolean isEnabled() {
        return this.state;
    }

    public void setEnabled(boolean enabled) {
        setState(enabled);
    }

    public void toggle() {
        setState(!this.state);
    }

    public void setState(boolean state) {
        if (this.state != state) {
            this.state = state;
            if (state) {
                EventManager.register(this);
                onEnable();
            } else {
                EventManager.unregister(this);
                onDisable();
            }
        }
    }

    protected void onEnable() {}

    protected void onDisable() {}

    @Override
    public void onEvent(Event event) {}
}
