package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonObject;
import lombok.Getter;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.render.EnumRenderer;

import java.util.Arrays;
import java.util.List;

@Getter
public class EnumSetting<E extends Enum<E>> extends Setting<E> {
    private final List<E> modes;

    public EnumSetting(String name, E defaultMode) {
        super(name, defaultMode);
        this.modes = Arrays.asList(defaultMode.getDeclaringClass().getEnumConstants());
    }

    public E get() {
        return getValue();
    }

    public void cycle() {
        int index = modes.indexOf(getValue());
        index = (index + 1) % modes.size();
        setValue(modes.get(index));
    }

    public boolean is(E mode) {
        return getValue() == mode;
    }

    @SafeVarargs
    public final boolean isAny(E... modes) {
        for (E mode : modes) {
            if (getValue() == mode) return true;
        }
        return false;
    }

    public boolean is(int ordinal) {
        return getValue().ordinal() == ordinal;
    }

    @Override
    public SettingRenderer<?> createRenderer() {
        return new EnumRenderer<>(this);
    }

    @Override
    public void save(JsonObject json) {
        if (getValue() != null) {
            json.addProperty(getName(), getValue().name());
        }
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(getName())) {
            String val = json.get(getName()).getAsString();
            for (E mode : this.modes) {
                if (mode.name().equalsIgnoreCase(val)) {
                    setValue(mode);
                    break;
                }
            }
        }
    }
}