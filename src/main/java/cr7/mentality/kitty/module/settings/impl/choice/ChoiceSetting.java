package cr7.mentality.kitty.module.settings.impl.choice;

import com.google.gson.JsonObject;
import lombok.Getter;
import lombok.Setter;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.render.ChoiceRenderer;

import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

@Getter
public class ChoiceSetting extends Setting<Choice> {
    private final List<Choice> choices;
    private final Module module;
    private final BooleanSupplier activeSupplier;
    @Setter
    private boolean opened = false;

    public ChoiceSetting(String name, Module module, BooleanSupplier activeSupplier, Choice... choices) {
        super(name, choices[0]);
        this.module = module;
        this.activeSupplier = activeSupplier != null ? activeSupplier : () -> true;
        this.choices = Arrays.asList(choices);
        for (Choice c : choices) {
            c.setParentSetting(this);
            c.initSettingsVisibility();
        }
    }

    public ChoiceSetting(String name, Module module, Choice... choices) {
        this(name, module, module != null ? module::isEnabled : () -> true, choices);
    }

    public boolean isActive() {
        return activeSupplier.getAsBoolean();
    }

    public void select(Choice choice) {
        if (getValue() != choice) {
            if (isActive()) {
                getValue().onDisabled();
            }
            setValue(choice);
            if (isActive()) {
                choice.onEnabled();
            }
        }
    }

    public void onEnabled() {
        if (getValue() != null) getValue().onEnabled();
    }

    public void onDisabled() {
        if (getValue() != null) getValue().onDisabled();
    }

    public void onEvent(Event event) {
        if (getValue() != null) {
            getValue().onEvent(event);
        }
    }

    @Override
    public SettingRenderer<?> createRenderer() {
        return new ChoiceRenderer(this);
    }

    @Override
    public void save(JsonObject json) {
        if (getValue() != null) {
            json.addProperty(getName(), getValue().getName());
        }
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(getName())) {
            String choiceName = json.get(getName()).getAsString();
            for (Choice c : this.choices) {
                if (c.getName().equalsIgnoreCase(choiceName)) {
                    select(c);
                    break;
                }
            }
        }
    }
}