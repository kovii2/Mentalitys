package cr7.mentality.kitty.module.settings;

import java.util.Locale;

public enum BindMode {
    TOGGLE,
    HOLD;

    public String displayName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
