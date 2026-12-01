package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonObject;
import lombok.Getter;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.render.ModeRenderer;
import cr7.mentality.kitty.module.settings.SettingRenderer;

import java.util.Arrays;
import java.util.List;


@Getter
public class ModeSetting extends Setting<String> {
    private final List<String> modes;

    public ModeSetting(String name, String defaultMode, String... modes) {
        super(name, defaultMode);
        this.modes = Arrays.asList(modes);
    }

    public void cycle() {
        int index = modes.indexOf(getValue());
        index = (index + 1) % modes.size();
        setValue(modes.get(index));
    }

    public boolean is(String mode) {
        return getValue().equalsIgnoreCase(mode);
    }
    @Override
    public void save(JsonObject json) {
        json.addProperty(getName(), getValue());
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(getName())) setValue(json.get(getName()).getAsString());
    }
    @Override
    public SettingRenderer<?> createRenderer() {
        return new ModeRenderer(this);
    }
}