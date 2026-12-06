package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonObject;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.render.CheckBoxRenderer;
import cr7.mentality.kitty.module.settings.SettingRenderer;

import java.util.ArrayList;
import java.util.List;


public class CheckBox extends Setting<Boolean> {
    private final List<Setting<?>> groupChildren = new ArrayList<>();

    public CheckBox(String name, boolean defaultValue) {
        super(name, defaultValue);
    }

    public void toggle() {
        setValue(!getValue());
    }

    public CheckBox group(Setting<?>... children) {
        for (Setting<?> child : children) {
            child.setListHidden(true);
            this.groupChildren.add(child);
        }
        return this;
    }

    public List<Setting<?>> getGroupChildren() {
        return this.groupChildren;
    }

    public boolean hasGroupChildren() {
        return !this.groupChildren.isEmpty();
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
