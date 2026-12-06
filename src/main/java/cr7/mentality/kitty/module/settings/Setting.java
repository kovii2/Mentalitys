package cr7.mentality.kitty.module.settings;

import com.google.gson.JsonObject;
import lombok.Getter;
import lombok.Setter;

import java.util.function.Consumer;
import java.util.function.Supplier;

@Getter
public abstract class Setting<T> {
    private final String name;
    private final SettingBind bind = new SettingBind();
    private T value;
    protected final T defaultValue;

    @Setter
    protected Supplier<Boolean> visible = () -> true;

    @Setter
    private boolean listHidden = false;

    @Setter
    protected Consumer<T> onChanged = ignored -> {};

    public Setting(String name, T defaultValue) {
        this.name = name;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
        onChange();
    }


    public void setValue(T value) {
        this.value = value;
        onChange();
    }

    public T get() {
        return getValue();
    }

    @SuppressWarnings("unchecked")
    public <S extends Setting<T>> S visible(Supplier<Boolean> condition) {
        this.visible = condition != null ? condition : () -> true;
        return (S) this;
    }


    public void resetSetting() {
        setValue(this.defaultValue);
    }

    protected void onChange() {
        if (onChanged != null) {
            onChanged.accept(value);
        }
    }

    public boolean isVisible() {
        try {
            return visible == null || visible.get();
        } catch (Exception e) {
            return true;
        }
    }

    public static abstract class Basic<T, Self extends Basic<T, Self>> extends Setting<T> {
        public Basic(String name, T defaultValue) {
            super(name, defaultValue);
        }

        @SafeVarargs
        public final Self visible(Supplier<Boolean>... visible) {
            this.setVisible(new MultiBoolSupplier(visible));
            return self();
        }

        @SuppressWarnings("unchecked")
        protected Self self() {
            return (Self) this;
        }
    }

    public void save(JsonObject json) {}
    public void load(JsonObject json) {}
    public abstract SettingRenderer<?> createRenderer();
}