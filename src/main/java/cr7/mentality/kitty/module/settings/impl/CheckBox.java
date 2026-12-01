package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonObject;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.render.CheckBoxRenderer;
import cr7.mentality.kitty.module.settings.SettingRenderer;


public class CheckBox extends Setting<Boolean> {
    public CheckBox(String name, boolean defaultValue) {
        super(name, defaultValue);
    }

    public void toggle() {
        setValue(!getValue());
    }
    @Override
    public void save(JsonObject json) {
        json.addProperty(getName(), getValue());
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(getName())) setValue(json.get(getName()).getAsBoolean());
    }
    @Override
    public SettingRenderer<?> createRenderer() {
        return new CheckBoxRenderer(this);
    }
}