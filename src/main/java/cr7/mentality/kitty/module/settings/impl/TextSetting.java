package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonObject;
import lombok.Getter;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.render.TextRenderer;


@Getter
public class TextSetting extends Setting<String> {
    private String placeholder = "";

    public TextSetting(String name, String defaultValue) {
        super(name, defaultValue != null ? defaultValue : "");
    }

    public TextSetting(String name, String defaultValue, String placeholder) {
        super(name, defaultValue != null ? defaultValue : "");
        this.placeholder = placeholder != null ? placeholder : "";
    }

    public String get() {
        return getValue();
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
        return new TextRenderer(this);
    }
}