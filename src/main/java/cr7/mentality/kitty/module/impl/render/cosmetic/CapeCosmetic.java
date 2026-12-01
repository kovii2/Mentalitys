package cr7.mentality.kitty.module.impl.render.cosmetic;

import cr7.mentality.kitty.module.cosmetic.Cosmetic;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import cr7.mentality.kitty.module.settings.impl.TextSetting;
import net.minecraft.resources.Identifier;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;


public class CapeCosmetic extends Cosmetic {

    public enum CapeMode implements EnumChoice {
        DEFAULT("Нет"),
        FBG("Fbg"),
        BK("Bk"),
        CUSTOM("Свой");

        private final String title;

        CapeMode(String title) {
            this.title = title;
        }

        @Override
        public String getRenderName() {
            return title;
        }
    }

    public static CapeCosmetic INSTANCE;

    public final EnumSetting<CapeMode> mode;
    public final TextSetting saved;
    public final TextSetting selected;

    private volatile Identifier texture;
    private volatile String loadKey = "";
    private final Map<String, Identifier> previews = new ConcurrentHashMap<>();
    private final Set<String> loading = ConcurrentHashMap.newKeySet();

    public CapeCosmetic() {
        super("Свои плащи", "Плащи из собственных картинок");
        INSTANCE = this;
        this.mode = enumSetting("Режим", CapeMode.DEFAULT);
        this.saved = text("Список", "");
        this.selected = text("Выбранный", "");
    }

    public CapeMode mode() {
        CapeMode value = this.mode.getValue();
        return value == null ? CapeMode.DEFAULT : value;
    }

    public void setMode(CapeMode value) {
        if (value != null) {
            this.mode.setValue(value);
        }
    }

    public List<String> paths() {
        List<String> out = new ArrayList<>();
        String raw = this.saved.getValue();
        if (raw == null || raw.isBlank()) return out;
        for (String line : raw.split("\n")) {
            String path = line.trim();
            if (!path.isEmpty() && !out.contains(path)) {
                out.add(path);
            }
        }
        return out;
    }

    public String selectedPath() {
        return this.selected.getValue() == null ? "" : this.selected.getValue();
    }

    public void add(File file) {
        if (file == null) return;
        String path = file.getAbsolutePath();
        List<String> list = paths();
        if (!list.contains(path)) {
            list.add(path);
            this.saved.setValue(String.join("\n", list));
        }
        select(path);
    }

    public void select(String path) {
        if (path == null || path.isEmpty()) return;
        this.selected.setValue(path);
        this.texture = null;
        this.loadKey = "";
    }

    public Identifier texture() {
        String path = selectedPath();
        if (path.isEmpty()) return null;
        if (!path.equals(this.loadKey)) {
            this.loadKey = path;
            ImageFiles.loadCape(new File(path), id -> this.texture = id);
        }
        return this.texture;
    }

    public Identifier textureFor(String path) {
        if (path == null || path.isEmpty()) return null;
        Identifier cached = this.previews.get(path);
        if (cached != null) return cached;
        if (this.loading.add(path)) {
            ImageFiles.loadCape(new File(path), id -> {
                this.loading.remove(path);
                if (id != null) this.previews.put(path, id);
            });
        }
        return null;
    }
}
