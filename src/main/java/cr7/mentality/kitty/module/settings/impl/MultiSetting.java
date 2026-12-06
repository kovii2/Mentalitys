package cr7.mentality.kitty.module.settings.impl;

import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingHolder;

import java.util.List;


public class MultiSetting extends CheckBox {
    private final SettingHolder owner;

    public MultiSetting(SettingHolder owner, String name, boolean defaultValue) {
        super(name, defaultValue);
        this.owner = owner;
    }

    public MultiSetting(String name, boolean defaultValue) {
        this(null, name, defaultValue);
    }

    @Override
    public MultiSetting group(Setting<?>... children) {
        super.group(children);
        return this;
    }

    private SettingHolder owner() {
        if (this.owner == null) {
            throw new IllegalStateException("MultiSetting \"" + getName() + "\" создан без владельца, используй multi(...) модуля");
        }
        return this.owner;
    }

    private <S extends Setting<?>> S add(S child) {
        group(child);
        return child;
    }

    public MultiSetting multi(String name, boolean defaultValue) {
        return add(owner().multi(name, defaultValue));
    }

    public CheckBox checkbox(String name, boolean defaultValue) {
        return add(owner().checkbox(name, defaultValue));
    }

    public SliderSetting slider(String name, float defaultValue, float min, float max, float step) {
        return add(owner().slider(name, defaultValue, min, max, step));
    }

    public ModeSetting mode(String name, String defaultMode, String... modes) {
        return add(owner().mode(name, defaultMode, modes));
    }

    public MultiModeSetting multiMode(String name, String... modes) {
        return add(owner().multiMode(name, modes));
    }

    public MultiModeSetting multiMode(String name, List<String> defaultActive, String... modes) {
        return add(owner().multiMode(name, defaultActive, modes));
    }

    public <E extends Enum<E>> EnumSetting<E> enumSetting(String name, E defaultMode) {
        return add(owner().enumSetting(name, defaultMode));
    }

    @SafeVarargs
    public final <E extends Enum<E>> MultiEnumSetting<E> multiEnum(String name, E... defaultActive) {
        return add(owner().multiEnum(name, defaultActive));
    }

    public BindSetting bind(String name, int defaultKey) {
        return add(owner().bind(name, defaultKey));
    }

    public ButtonSetting button(String name, Runnable action) {
        return add(owner().button(name, action));
    }

    public ColorSetting color(String name, int defaultColor) {
        return add(owner().color(name, defaultColor));
    }

    public TextSetting text(String name, String defaultValue) {
        return add(owner().text(name, defaultValue));
    }
}
