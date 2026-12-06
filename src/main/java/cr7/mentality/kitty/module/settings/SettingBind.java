package cr7.mentality.kitty.module.settings;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import lombok.Getter;
import cr7.mentality.kitty.module.settings.impl.BindSetting;

import java.util.ArrayList;
import java.util.List;

@Getter
public final class SettingBind {

    @Getter
    public static final class Entry {
        private final int code;
        private final int value;
        private final BindMode mode;

        public Entry(int code, int value) {
            this(code, value, BindMode.TOGGLE);
        }

        public Entry(int code, int value, BindMode mode) {
            this.code = code;
            this.value = value;
            this.mode = mode == null ? BindMode.TOGGLE : mode;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public int size() {
        return entries.size();
    }

    public boolean has(int index) {
        return index >= 0 && index < entries.size();
    }

    public Entry get(int index) {
        return has(index) ? entries.get(index) : null;
    }

    public boolean matchesCode(int bindCode) {
        for (Entry entry : entries) {
            if (entry.getCode() == bindCode) return true;
        }
        return false;
    }

    public void add(int code, int value) {
        add(code, value, BindMode.TOGGLE);
    }

    public void add(int code, int value, BindMode mode) {
        entries.add(new Entry(code, value, mode));
    }

    public void set(int index, int code, int value) {
        if (has(index)) {
            set(index, code, value, entries.get(index).getMode());
        } else {
            add(code, value);
        }
    }

    public void set(int index, int code, int value, BindMode mode) {
        if (has(index)) {
            entries.set(index, new Entry(code, value, mode));
        } else {
            add(code, value, mode);
        }
    }

    public void remove(int index) {
        if (has(index)) {
            entries.remove(index);
        }
    }

    public void clear() {
        entries.clear();
    }

    public JsonElement write() {
        JsonArray array = new JsonArray();
        for (Entry entry : entries) {
            JsonObject obj = new JsonObject();
            obj.addProperty("key", entry.getCode());
            obj.addProperty("value", entry.getValue());
            obj.addProperty("mode", entry.getMode().name());
            array.add(obj);
        }
        return array;
    }

    public void read(JsonElement element) {
        entries.clear();
        if (element == null || !element.isJsonArray()) return;
        for (JsonElement item : element.getAsJsonArray()) {
            if (item == null || !item.isJsonObject()) continue;
            JsonObject obj = item.getAsJsonObject();
            if (!obj.has("key")) continue;
            int code = obj.get("key").getAsInt();
            int value = obj.has("value") ? obj.get("value").getAsInt() : -1;
            BindMode mode = BindMode.TOGGLE;
            if (obj.has("mode")) {
                try {
                    mode = BindMode.valueOf(obj.get("mode").getAsString());
                } catch (IllegalArgumentException ignored) {
                }
            }
            if (BindSetting.isValidKey(code)) {
                entries.add(new Entry(code, value, mode));
            }
        }
    }
}
