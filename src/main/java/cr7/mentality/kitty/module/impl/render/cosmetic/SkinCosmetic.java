package cr7.mentality.kitty.module.impl.render.cosmetic;

import cr7.mentality.auxiliary.client.clients.Skins;
import cr7.mentality.kitty.module.cosmetic.Cosmetic;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.TextSetting;
import net.minecraft.resources.Identifier;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;


public class SkinCosmetic extends Cosmetic {
    public static final String OFF = "Выключен";
    public static final String NICK = "По нику";
    public static final String LINK = "По ссылке";
    public static final String FILE = "Из файла";

    public static SkinCosmetic INSTANCE;

    public final ModeSetting mode;
    public final TextSetting value;
    public final TextSetting saved;

    private volatile Identifier texture;
    private volatile String loadKey = "";
    private final Map<String, Identifier> presetTextures = new ConcurrentHashMap<>();
    private final Set<String> presetLoading = ConcurrentHashMap.newKeySet();

    public SkinCosmetic() {
        super("Скин", "Кастомный скин своего игрока");
        INSTANCE = this;
        this.mode = mode("Источник", OFF, OFF, NICK, LINK, FILE);
        this.value = text("Значение", "");
        this.saved = text("Пресеты", "");
        this.saved.visible(() -> false);
    }

    public List<String> presetEntries() {
        List<String> out = new ArrayList<>();
        String raw = this.saved.getValue();
        if (raw == null || raw.isBlank()) return out;
        for (String line : raw.split("\n")) {
            String entry = line.trim();
            if (!entry.isEmpty() && !out.contains(entry)) {
                out.add(entry);
            }
        }
        return out;
    }

    public String currentEntry() {
        String m = this.mode.getValue();
        String v = this.value.getValue();
        if (v == null || v.isBlank()) return "";
        if (NICK.equalsIgnoreCase(m)) return "nick:" + v;
        if (LINK.equalsIgnoreCase(m)) return "link:" + v;
        if (FILE.equalsIgnoreCase(m)) return "file:" + v;
        return "";
    }

    public boolean isPresetSelected(String entry) {
        return entry != null && entry.equals(currentEntry());
    }

    public void savePreset() {
        String entry = currentEntry();
        if (entry.isEmpty()) return;
        List<String> list = presetEntries();
        list.remove(entry);
        list.add(entry);
        this.saved.setValue(String.join("\n", list));
    }

    public void removePreset(String entry) {
        if (entry == null) return;
        List<String> list = presetEntries();
        if (list.remove(entry)) {
            this.saved.setValue(String.join("\n", list));
        }
    }

    public void applyPreset(String entry) {
        if (entry == null) return;
        int sep = entry.indexOf(':');
        if (sep <= 0) return;
        String type = entry.substring(0, sep);
        String preset = entry.substring(sep + 1);
        if (preset.isBlank()) return;
        switch (type) {
            case "nick" -> applyNick(preset);
            case "link" -> applyLink(preset);
            case "file" -> applyFile(new File(preset));
            default -> { }
        }
    }

    public static String presetName(String entry) {
        if (entry == null) return "";
        int sep = entry.indexOf(':');
        String type = sep > 0 ? entry.substring(0, sep) : entry;
        String preset = sep > 0 ? entry.substring(sep + 1) : "";
        return switch (type) {
            case "nick" -> preset;
            case "link" -> "Ссылка";
            case "file" -> ImageFiles.label(preset);
            default -> preset;
        };
    }

    public Identifier presetTexture(String entry) {
        if (entry == null) return null;
        if (entry.startsWith("nick:")) {
            return Skins.getSkin(entry.substring(5));
        }
        Identifier cached = this.presetTextures.get(entry);
        if (cached != null) return cached;
        if (this.presetLoading.add(entry)) {
            int sep = entry.indexOf(':');
            String preset = sep > 0 ? entry.substring(sep + 1) : "";
            Consumer<Identifier> ready = id -> {
                this.presetLoading.remove(entry);
                if (id != null) this.presetTextures.put(entry, id);
            };
            if (entry.startsWith("file:")) {
                ImageFiles.loadSkin(new File(preset), ready);
            } else if (entry.startsWith("link:")) {
                ImageFiles.downloadSkin(preset, ready);
            } else {
                this.presetLoading.remove(entry);
            }
        }
        return null;
    }

    public boolean isActive() {
        return isEnabled() && !OFF.equalsIgnoreCase(this.mode.getValue());
    }

    public String displayName() {
        String m = this.mode.getValue();
        if (NICK.equalsIgnoreCase(m)) {
            return this.value.getValue();
        }
        if (LINK.equalsIgnoreCase(m)) {
            return "Ссылка";
        }
        if (FILE.equalsIgnoreCase(m)) {
            return ImageFiles.label(this.value.getValue());
        }
        return "Обычный";
    }

    public String currentInput() {
        String m = this.mode.getValue();
        if (NICK.equalsIgnoreCase(m) || LINK.equalsIgnoreCase(m)) {
            return this.value.getValue();
        }
        return "";
    }

    public void applyInput(String input) {
        String text = input == null ? "" : input.trim();
        if (text.isEmpty()) {
            if (!FILE.equalsIgnoreCase(this.mode.getValue())) {
                clear();
            }
            return;
        }
        boolean link = text.startsWith("http://") || text.startsWith("https://");
        this.mode.setValue(link ? LINK : NICK);
        this.value.setValue(text);
        setEnabled(true);
        this.texture = null;
        this.loadKey = "";
    }

    public void applyNick(String nick) {
        if (nick == null || nick.isBlank()) return;
        this.mode.setValue(NICK);
        this.value.setValue(nick.trim());
        setEnabled(true);
        this.texture = null;
        this.loadKey = "";
    }

    public void applyLink(String url) {
        if (url == null || url.isBlank()) return;
        this.mode.setValue(LINK);
        this.value.setValue(url.trim());
        setEnabled(true);
        this.texture = null;
        this.loadKey = "";
    }

    public void applyFile(File file) {
        if (file == null) return;
        this.mode.setValue(FILE);
        this.value.setValue(file.getAbsolutePath());
        setEnabled(true);
        this.texture = null;
        this.loadKey = "";
        load();
    }

    public void clear() {
        setEnabled(false);
        this.mode.setValue(OFF);
        this.texture = null;
        this.loadKey = "";
    }

    public Identifier texture() {
        if (!isActive()) return null;
        String m = this.mode.getValue();
        if (NICK.equalsIgnoreCase(m)) {
            String nick = this.value.getValue();
            return nick == null || nick.isBlank() ? null : Skins.getSkin(nick);
        }
        if (!LINK.equalsIgnoreCase(m) && !FILE.equalsIgnoreCase(m)) {
            return null;
        }
        String key = m + "|" + this.value.getValue();
        if (!key.equals(this.loadKey)) {
            this.loadKey = key;
            load();
        }
        return this.texture;
    }

    private void load() {
        String m = this.mode.getValue();
        String source = this.value.getValue();
        if (source == null || source.isBlank()) return;
        if (FILE.equalsIgnoreCase(m)) {
            ImageFiles.loadSkin(new File(source), id -> this.texture = id);
        } else if (LINK.equalsIgnoreCase(m)) {
            ImageFiles.downloadSkin(source, id -> this.texture = id);
        }
    }
}
