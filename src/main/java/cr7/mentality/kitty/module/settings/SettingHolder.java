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

    public CheckBox checkbox(String name, boolean defaultValue) {
        return register(new CheckBox(name, defaultValue));
    }

    public MultiSetting multi(String name, boolean defaultValue) {
        return register(new MultiSetting(this, name, defaultValue));
    }

    public TextSetting text(String name, String defaultValue) {
        return register(new TextSetting(name, defaultValue));
    }

    public SliderSetting slider(String name, float defaultValue, float min, float max, float step) {
        return register(new SliderSetting(name, defaultValue, min, max, step));
    }

    public ModeSetting mode(String name, String defaultMode, String... modes) {
        return register(new ModeSetting(name, defaultMode, modes));
    }

    public MultiModeSetting multiMode(String name, List<String> defaultActive, String... modes) {
        return register(new MultiModeSetting(name, defaultActive, modes));
    }

    public MultiModeSetting multiMode(String name, String... modes) {
        return register(new MultiModeSetting(name, new ArrayList<>(), modes));
    }

    public <E extends Enum<E>> EnumSetting<E> enumSetting(String name, E defaultMode) {
        return register(new EnumSetting<>(name, defaultMode));
    }

    @SafeVarargs
    public final <E extends Enum<E>> MultiEnumSetting<E> multiEnum(String name, E... defaultActive) {
        return register(new MultiEnumSetting<>(name, defaultActive));
    }

    @SafeVarargs
    public final <E extends Enum<E>> MultiEnumSetting<E> multiEnum(String name, Class<E> clazz, E... defaultActive) {
        return register(new MultiEnumSetting<>(name, clazz, defaultActive));
    }

    public BindSetting bind(String name, int defaultKey) {
        return register(new BindSetting(name, defaultKey));
    }

    public ButtonSetting button(String name, Runnable action) {
        return register(new ButtonSetting(name, action));
    }

    public HeaderSetting header(String name) {
        return register(new HeaderSetting(name));
    }

    public ColorSetting color(String name, int defaultColor) {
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