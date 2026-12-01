package cr7.mentality.kitty.module.settings.impl.choice;

import cr7.mentality.kitty.module.settings.SettingHolder;
import lombok.Getter;
import lombok.Setter;
import cr7.mentality.IMinecraft;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventListener;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;


@Getter
public abstract class Choice extends SettingHolder implements IMinecraft, EventListener<Event> {
    private final String name;
    private final List<Setting<?>> settings = new ArrayList<>();

    @Setter
    private ChoiceSetting parentSetting;

    public Choice(String name) {
        this.name = name;
    }

    public boolean isSelected() {
        return parentSetting != null && parentSetting.getValue() == this;
    }

    public void onEnabled() {}
    public void onDisabled() {}

    @Override
    public void onEvent(Event event) {}

    public <T extends Setting<?>> T register(T setting) {
        this.settings.add(setting);
        return setting;
    }


    protected SliderSetting slider(String name, float def, float min, float max, float inc) {
        return register(new SliderSetting(name, def, min, max, inc));
    }

    protected SliderSetting slider(String name, float def, float min, float max, float inc, Supplier<Boolean> condition) {
        SliderSetting s = new SliderSetting(name, def, min, max, inc);
        s.visible(condition);
        return register(s);
    }


    protected CheckBox checkbox(String name, boolean def) {
        return register(new CheckBox(name, def));
    }

    protected CheckBox checkbox(String name, boolean def, Supplier<Boolean> condition) {
        CheckBox c = new CheckBox(name, def);
        c.visible(condition);
        return register(c);
    }


    protected ModeSetting mode(String name, String def, String... modes) {
        return register(new ModeSetting(name, def, modes));
    }

    protected ModeSetting mode(String name, String def, Supplier<Boolean> condition, String... modes) {
        ModeSetting m = new ModeSetting(name, def, modes);
        m.visible(condition);
        return register(m);
    }


    protected ColorSetting color(String name, int def) {
        return register(new ColorSetting(name, def));
    }

    protected ColorSetting color(String name, int def, Supplier<Boolean> condition) {
        ColorSetting c = new ColorSetting(name, def);
        c.visible(condition);
        return register(c);
    }


    @SuppressWarnings("unchecked")
    public void initSettingsVisibility() {
        for (Setting<?> setting : this.settings) {
            Supplier<Boolean> userCondition = extractVisibleSupplier(setting);
            setting.visible(() -> isSelected() && (userCondition == null || Boolean.TRUE.equals(userCondition.get())));
        }
    }

    @SuppressWarnings("unchecked")
    private static Supplier<Boolean> extractVisibleSupplier(Setting<?> setting) {
        try {
            Method method = setting.getClass().getMethod("getVisible");
            Object res = method.invoke(setting);
            if (res instanceof Supplier) {
                return (Supplier<Boolean>) res;
            }
        } catch (Throwable ignored) {}

        Class<?> clazz = setting.getClass();
        while (clazz != null && clazz != Object.class) {
            for (Field field : clazz.getDeclaredFields()) {
                if (Supplier.class.isAssignableFrom(field.getType()) || field.getName().equalsIgnoreCase("visible")) {
                    try {
                        field.setAccessible(true);
                        Object val = field.get(setting);
                        if (val instanceof Supplier) {
                            return (Supplier<Boolean>) val;
                        }
                    } catch (Throwable ignored) {}
                }
            }
            clazz = clazz.getSuperclass();
        }
        return () -> true;
    }
}