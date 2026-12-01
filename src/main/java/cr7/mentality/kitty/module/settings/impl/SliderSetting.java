package cr7.mentality.kitty.module.settings.impl;

import com.google.gson.JsonObject;
import lombok.Getter;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.render.SliderRenderer;

import java.math.BigDecimal;
import java.math.RoundingMode;


@Getter
public class SliderSetting extends Setting<Float> {
    private final float min;
    private final float max;
    private final float step;
    private final int decimalPlaces;

    public SliderSetting(String name, float defaultValue, float min, float max, float step) {
        super(name, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step;

        String stepStr = Float.toString(step);
        int dot = stepStr.indexOf('.');
        if (dot >= 0 && !stepStr.endsWith(".0")) {
            this.decimalPlaces = stepStr.length() - dot - 1;
        } else {
            this.decimalPlaces = 0;
        }

        setValue(defaultValue);
    }

    @Override
    public void setValue(Float value) {
        if (value == null) return;

        float clamped = Math.max(min, Math.min(max, value));
        float stepsCount = Math.round((clamped - min) / step);
        float stepped = min + stepsCount * step;
        BigDecimal bd = BigDecimal.valueOf(stepped).setScale(this.decimalPlaces, RoundingMode.HALF_UP);
        float result = bd.floatValue();

        super.setValue(Math.max(min, Math.min(max, result)));
    }
    @Override
    public void save(JsonObject json) {
        json.addProperty(getName(), getValue());
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(getName())) setValue(json.get(getName()).getAsFloat());
    }
    @Override
    public SettingRenderer<?> createRenderer() {
        return new SliderRenderer(this);
    }
}