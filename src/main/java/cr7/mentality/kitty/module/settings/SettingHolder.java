package cr7.mentality.kitty.module.settings;

import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.*;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

@Getter
public abstract class SettingHolder {
    protected final List<Setting<?>> settings = new ArrayList<>();
    protected final List<SettingRenderer<?>> settingRenderers = new ArrayList<>();

    public <T extends Setting<?>> T register(T setting) {
        this.settings.add(setting);
        this.settingRenderers.add(setting.createRenderer());
        return setting;
    }

    public void addSettings(Setting<?>... customSettings) {
        for (Setting<?> s : customSettings) register(s);
    }

    public BooleanSupplier getActiveCondition() {
        if (this instanceof Module module) {
            return module::isEnabled;
        }
        return () -> true;
    }

    protected CheckBox checkbox(String name, boolean defaultValue) {
        return register(new CheckBox(name, defaultValue));
    }

    protected TextSetting text(String name, String defaultValue) {
        return register(new TextSetting(name, defaultValue));
    }

    protected SliderSetting slider(String name, float defaultValue, float min, float max, float step) {
        return register(new SliderSetting(name, defaultValue, min, max, step));
    }

    protected ModeSetting mode(String name, String defaultMode, String... modes) {
        return register(new ModeSetting(name, defaultMode, modes));
    }

    protected MultiModeSetting multiMode(String name, List<String> defaultActive, String... modes) {
        return register(new MultiModeSetting(name, defaultActive, modes));
    }

    protected MultiModeSetting multiMode(String name, String... modes) {
        return register(new MultiModeSetting(name, new ArrayList<>(), modes));
    }

    protected <E extends Enum<E>> EnumSetting<E> enumSetting(String name, E defaultMode) {
        return register(new EnumSetting<>(name, defaultMode));
    }

    @SafeVarargs
    protected final <E extends Enum<E>> MultiEnumSetting<E> multiEnum(String name, E... defaultActive) {
        return register(new MultiEnumSetting<>(name, defaultActive));
    }

    @SafeVarargs
    protected final <E extends Enum<E>> MultiEnumSetting<E> multiEnum(String name, Class<E> clazz, E... defaultActive) {
        return register(new MultiEnumSetting<>(name, clazz, defaultActive));
    }

    protected BindSetting bind(String name, int defaultKey) {
        return register(new BindSetting(name, defaultKey));
    }

    protected ButtonSetting button(String name, Runnable action) {
        return register(new ButtonSetting(name, action));
    }

    protected HeaderSetting header(String name) {
        return register(new HeaderSetting(name));
    }

    protected ColorSetting color(String name, int defaultColor) {
        return register(new ColorSetting(name, defaultColor));
    }

    protected ChoiceSetting choiceSetting(String name, Choice... choices) {
        Module parentModule = (this instanceof Module m) ? m : null;
        ChoiceSetting setting = new ChoiceSetting(name, parentModule, getActiveCondition(), choices);
        register(setting);
        for (Choice c : choices) {
            for (Setting<?> sub : c.getSettings()) {
                register(sub);
            }
        }
        return setting;
    }
}