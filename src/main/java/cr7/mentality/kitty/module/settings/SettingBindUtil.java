package cr7.mentality.kitty.module.settings;

import com.google.gson.JsonObject;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiEnumSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class SettingBindUtil {

    private record HoldSnapshot(int value, boolean checkValue) {
    }

    private static final Map<Setting<?>, HoldSnapshot> HOLD_SNAPSHOTS = new IdentityHashMap<>();
    private static final Map<Setting<?>, Integer> MODE_TOGGLE_MEMORY = new IdentityHashMap<>();
    private static final Map<Setting<?>, Integer> ENUM_TOGGLE_MEMORY = new IdentityHashMap<>();
    private static final Map<Setting<?>, List<String>> MULTI_MODE_TOGGLE_MEMORY = new IdentityHashMap<>();

    private SettingBindUtil() {
    }

    public static List<String> valueNames(Setting<?> setting) {
        List<String> names = new ArrayList<>();
        if (setting instanceof ModeSetting mode) {
            names.addAll(mode.getModes());
        } else if (setting instanceof MultiModeSetting mode) {
            names.addAll(mode.getModes());
        } else if (setting instanceof EnumSetting<?> en) {
            for (Object mode : en.getModes()) {
                names.add(enumName(mode));
            }
        } else if (setting instanceof MultiEnumSetting<?> en) {
            for (Object mode : en.getModes()) {
                names.add(enumName(mode));
            }
        } else if (setting instanceof ChoiceSetting choice) {
            for (Choice item : choice.getChoices()) {
                names.add(item.getName());
            }
        }
        return names;
    }

    public static String valueLabel(Setting<?> setting, int index) {
        List<String> names = valueNames(setting);
        if (index < 0 || index >= names.size()) return "";
        return Localization.get(names.get(index));
    }

    public static int currentValue(Setting<?> setting) {
        if (setting instanceof ModeSetting mode) {
            return Math.max(0, mode.getModes().indexOf(mode.getValue()));
        }
        if (setting instanceof MultiModeSetting mode) {
            List<String> modes = mode.getModes();
            for (int i = 0; i < modes.size(); i++) {
                if (mode.isEnabled(modes.get(i))) return i;
            }
            return 0;
        }
        if (setting instanceof EnumSetting<?> en) {
            int index = 0;
            for (Object mode : en.getModes()) {
                if (mode == en.getValue()) return index;
                index++;
            }
            return 0;
        }
        if (setting instanceof MultiEnumSetting<?> en) {
            int index = 0;
            for (Object mode : en.getModes()) {
                if (en.getValue() != null && en.getValue().contains(mode)) return index;
                index++;
            }
            return 0;
        }
        if (setting instanceof ChoiceSetting choice) {
            return Math.max(0, choice.getChoices().indexOf(choice.getValue()));
        }
        return 0;
    }

    public static boolean isActive(Setting<?> setting, int valueIndex) {
        if (setting instanceof CheckBox checkbox) {
            return Boolean.TRUE.equals(checkbox.get());
        }
        List<String> names = valueNames(setting);
        if (valueIndex < 0 || valueIndex >= names.size()) return false;
        if (setting instanceof MultiModeSetting mode) {
            return mode.isEnabled(mode.getModes().get(valueIndex));
        }
        if (setting instanceof MultiEnumSetting<?> en) {
            if (valueIndex >= en.getModes().size()) return false;
            return en.getValue() != null && en.getValue().contains(en.getModes().get(valueIndex));
        }
        return currentValue(setting) == valueIndex;
    }

    public static void apply(Setting<?> setting, int valueIndex, int action, BindMode mode) {
        BindMode bindMode = mode == null ? BindMode.TOGGLE : mode;
        if (bindMode == BindMode.HOLD) {
            if (action == GLFW.GLFW_PRESS) {
                HOLD_SNAPSHOTS.put(setting, snapshot(setting, valueIndex));
                applyOnce(setting, valueIndex);
            } else if (action == GLFW.GLFW_RELEASE) {
                restore(setting);
            }
            return;
        }
        if (action == GLFW.GLFW_PRESS) {
            if (setting instanceof ModeSetting || setting instanceof MultiModeSetting
                    || setting instanceof EnumSetting<?>) {
                toggleBack(setting, valueIndex);
            } else {
                applyOnce(setting, valueIndex);
            }
        }
    }

    private static void toggleBack(Setting<?> setting, int valueIndex) {
        if (setting instanceof ModeSetting mode) {
            List<String> modes = mode.getModes();
            if (valueIndex < 0 || valueIndex >= modes.size()) return;

            int current = currentValue(setting);
            Integer previous = MODE_TOGGLE_MEMORY.remove(setting);

            if (current == valueIndex && previous != null && previous >= 0 && previous < modes.size()) {
                mode.setValue(modes.get(previous));
                return;
            }

            MODE_TOGGLE_MEMORY.put(setting, current);
            mode.setValue(modes.get(valueIndex));
            return;
        }

        if (setting instanceof EnumSetting<?> en) {
            List<?> modes = en.getModes();
            if (valueIndex < 0 || valueIndex >= modes.size()) return;

            int current = currentValue(setting);
            Integer previous = ENUM_TOGGLE_MEMORY.remove(setting);

            if (current == valueIndex && previous != null && previous >= 0 && previous < modes.size()) {
                setEnumIndex(en, previous);
                return;
            }

            ENUM_TOGGLE_MEMORY.put(setting, current);
            setEnumIndex(en, valueIndex);
            return;
        }

        if (setting instanceof MultiModeSetting mode) {
            List<String> modes = mode.getModes();
            if (valueIndex < 0 || valueIndex >= modes.size()) return;

            String value = modes.get(valueIndex);
            if (mode.isEnabled(value)) {
                List<String> previous = MULTI_MODE_TOGGLE_MEMORY.remove(setting);
                if (previous != null) {
                    mode.setValue(new ArrayList<>(previous));
                    return;
                }
            }

            MULTI_MODE_TOGGLE_MEMORY.put(setting, new ArrayList<>(mode.getValue()));
            if (!mode.isEnabled(value)) {
                mode.toggle(value);
            }
            return;
        }

        applyOnce(setting, valueIndex);
    }

    private static HoldSnapshot snapshot(Setting<?> setting, int valueIndex) {
        if (setting instanceof CheckBox checkbox) {
            return new HoldSnapshot(0, Boolean.TRUE.equals(checkbox.get()));
        }
        if (setting instanceof MultiModeSetting || setting instanceof MultiEnumSetting<?>) {
            return new HoldSnapshot(valueIndex, false);
        }
        return new HoldSnapshot(currentValue(setting), false);
    }

    private static void restore(Setting<?> setting) {
        HoldSnapshot snapshot = HOLD_SNAPSHOTS.remove(setting);
        if (snapshot == null) return;
        if (setting instanceof CheckBox checkbox) {
            checkbox.setValue(snapshot.checkValue());
            return;
        }
        applyOnce(setting, snapshot.value());
    }

    private static void applyOnce(Setting<?> setting, int valueIndex) {
        if (setting instanceof CheckBox checkbox) {
            checkbox.toggle();
            return;
        }

        List<String> names = valueNames(setting);
        if (valueIndex < 0 || valueIndex >= names.size()) return;

        if (setting instanceof ModeSetting mode) {
            mode.setValue(mode.getModes().get(valueIndex));
        } else if (setting instanceof MultiModeSetting mode) {
            mode.toggle(mode.getModes().get(valueIndex));
        } else if (setting instanceof EnumSetting<?> en) {
            setEnum(en, valueIndex);
        } else if (setting instanceof MultiEnumSetting<?> en) {
            toggleEnum(en, valueIndex);
        } else if (setting instanceof ChoiceSetting choice) {
            choice.select(choice.getChoices().get(valueIndex));
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void setEnumIndex(EnumSetting<?> setting, int index) {
        List modes = setting.getModes();
        if (index >= 0 && index < modes.size()) {
            ((EnumSetting) setting).setValue((Enum) modes.get(index));
        }
    }

    private static <E extends Enum<E>> void setEnum(EnumSetting<E> setting, int index) {
        List<E> modes = setting.getModes();
        if (index >= 0 && index < modes.size()) {
            setting.setValue(modes.get(index));
        }
    }

    private static <E extends Enum<E>> void toggleEnum(MultiEnumSetting<E> setting, int index) {
        List<E> modes = setting.getModes();
        if (index >= 0 && index < modes.size()) {
            setting.toggle(modes.get(index));
        }
    }

    private static String enumName(Object mode) {
        if (mode instanceof EnumChoice choice) {
            return choice.getRenderName();
        }
        return mode instanceof Enum<?> en ? en.name() : String.valueOf(mode);
    }

    public static JsonObject write(Collection<Setting<?>> settings) {
        JsonObject out = new JsonObject();
        int index = 0;
        for (Setting<?> setting : settings) {
            if (setting != null) {
                SettingBind bind = setting.getBind();
                if (bind != null && !bind.isEmpty()) {
                    out.add(key(setting, index), bind.write());
                }
            }
            index++;
        }
        return out;
    }

    public static void read(Collection<Setting<?>> settings, JsonObject json) {
        int index = 0;
        for (Setting<?> setting : settings) {
            if (setting != null) {
                SettingBind bind = setting.getBind();
                bind.clear();
                String key = key(setting, index);
                if (json != null && json.has(key)) {
                    bind.read(json.get(key));
                }
            }
            index++;
        }
    }

    private static String key(Setting<?> setting, int index) {
        return setting.getName() + "@" + index;
    }
}
