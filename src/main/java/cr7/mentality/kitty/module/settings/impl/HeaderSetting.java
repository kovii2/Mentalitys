package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonObject;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.render.HeaderRenderer;


public class HeaderSetting extends Setting<String> {

    public HeaderSetting(String name) {
        super(name, name);
    }
    @Override
    public SettingRenderer<?> createRenderer() {
        return new HeaderRenderer(this);
    }
}