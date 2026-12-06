package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import lombok.Getter;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.render.MultiModeRenderer;
import cr7.mentality.kitty.module.settings.SettingRenderer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Getter
public class MultiModeSetting extends Setting.Basic<List<String>, MultiModeSetting> {
    private final List<String> modes;

    public MultiModeSetting(String name, List<String> defaultActive, String... modes) {
        super(name, new ArrayList<>(defaultActive));
        this.modes = Arrays.asList(modes);
    }

    public boolean isEnabled(String mode) {
        return getValue().contains(mode);
    }

    public void toggle(String mode) {
        if (getValue().contains(mode)) {
            getValue().remove(mode);
        } else {
            getValue().add(mode);
        }
    }

    @Override
    public void save(JsonObject json) {
        if (getValue() != null) {
            JsonArray array = new JsonArray();
            for (String s : getValue()) if (s != null) array.add(s);
            json.add(getName(), array);
        }
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(getName()) && json.get(getName()).isJsonArray()) {
            List<String> list = new ArrayList<>();
            for (JsonElement el : json.getAsJsonArray(getName())) list.add(el.getAsString());
            setValue(list);
        }
    }

    @Override
    public SettingRenderer<?> createRenderer() {
        return new MultiModeRenderer(this);
    }
}