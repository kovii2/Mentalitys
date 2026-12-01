package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonObject;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.render.ColorRenderer;


public class ColorSetting extends Setting<Integer> {
    public ColorSetting(String name, int defaultColor) {
        super(name, defaultColor);
    }
    @Override
    public void save(JsonObject json) {
        json.addProperty(getName(), getValue());
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(getName())) setValue(json.get(getName()).getAsInt());
    }
    @Override
    public SettingRenderer<?> createRenderer() {
        return new ColorRenderer(this);
    }
}