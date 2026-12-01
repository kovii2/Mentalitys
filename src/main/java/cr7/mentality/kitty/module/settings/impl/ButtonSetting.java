package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonObject;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.render.ButtonSettingRenderer;


public class ButtonSetting extends Setting<Runnable> {

    public ButtonSetting(String name, Runnable action) {
        super(name, action);
    }

    public void run() {
        if (getValue() != null) {
            getValue().run();
        }
    }
    @Override
    public SettingRenderer<?> createRenderer() {
        return new ButtonSettingRenderer(this);
    }
}