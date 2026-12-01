package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import lombok.Getter;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.render.MultiEnumRenderer;

import java.util.*;

@Getter
public class MultiEnumSetting<E extends Enum<E>> extends Setting<Set<E>> {
    private final List<E> modes;

    @SafeVarargs
    public MultiEnumSetting(String name, E... defaultActive) {
        super(name, defaultActive.length > 0
                ? new HashSet<>(Arrays.asList(defaultActive))
                : new HashSet<>());

        if (defaultActive.length == 0) {
            throw new IllegalArgumentException("MultiEnumSetting requires at least one default constant or class reference.");
        }
        this.modes = Arrays.asList(defaultActive[0].getDeclaringClass().getEnumConstants());
    }

    public MultiEnumSetting(String name, Class<E> clazz) {
        super(name, new HashSet<>());
        this.modes = Arrays.asList(clazz.getEnumConstants());
        for (E mode : this.modes) {
            if (mode instanceof EnumChoice choice && choice.isDefaultEnabled()) {
                getValue().add(mode);
            }
        }
    }

    @SafeVarargs
    public MultiEnumSetting(String name, Class<E> clazz, E... defaultActive) {
        super(name, new HashSet<>(Arrays.asList(defaultActive)));
        this.modes = Arrays.asList(clazz.getEnumConstants());
    }

    public boolean isEnabled(E mode) {
        return getValue().contains(mode);
    }

    public void toggle(E mode) {
        if (getValue().contains(mode)) {
            getValue().remove(mode);
        } else {
            getValue().add(mode);
        }
    }

    public boolean isEmpty() {
        return getValue().isEmpty();
    }

    @SafeVarargs
    public final MultiEnumSetting<E> select(E... entries) {
        getValue().addAll(Arrays.asList(entries));
        return this;
    }

    @Override
    public SettingRenderer<?> createRenderer() {
        return new MultiEnumRenderer<>(this);
    }

    @Override
    public void save(JsonObject json) {
        if (getValue() != null) {
            JsonArray array = new JsonArray();
            for (E mode : getValue()) {
                if (mode != null) array.add(mode.name());
            }
            json.add(getName(), array);
        }
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(getName()) && json.get(getName()).isJsonArray()) {
            Set<E> set = new HashSet<>();
            for (JsonElement el : json.getAsJsonArray(getName())) {
                String val = el.getAsString();
                for (E mode : this.modes) {
                    if (mode.name().equalsIgnoreCase(val)) {
                        set.add(mode);
                        break;
                    }
                }
            }
            setValue(set);
        }
    }
}