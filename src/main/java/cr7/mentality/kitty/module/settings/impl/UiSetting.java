package cr7.mentality.kitty.module.settings.impl;

import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.render.UiSettingRenderer;

import java.util.List;


public final class UiSetting extends MultiModeSetting {

    public UiSetting(String name, List<String> defaultActive, String... modes) {
        super(name, defaultActive, modes);
    }

    @Override
    public SettingRenderer<?> createRenderer() {
        return new UiSettingRenderer(this);
    }
}
