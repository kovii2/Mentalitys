package cr7.mentality.kitty.display.hud.descrimention;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import cr7.mentality.Client;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;


public final class HudConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File FOLDER = Client.dir.resolve( "configs/drag").toFile();
    private static final File FILE = new File(FOLDER, "hud.json");

    private static JsonObject cachedJson = null;
    private static boolean loaded = false;

    public static void init() {
        if (!FOLDER.exists()) {
            FOLDER.mkdirs();
        }

        if (FILE.exists()) {
            try (Reader reader = new InputStreamReader(new FileInputStream(FILE), StandardCharsets.UTF_8)) {
                cachedJson = JsonParser.parseReader(reader).getAsJsonObject();
            } catch (Exception e) {
                System.err.println("XdCfg кфг не считал");
                e.printStackTrace();
            }
        }

        Runtime.getRuntime().addShutdownHook(new Thread(HudConfig::writeNow, "HudConfig-Shutdown"));
    }

    public static void applyPositionsIfReady(float screenW, float screenH) {
        if (loaded || cachedJson == null || screenW <= 0 || screenH <= 0) return;

        try {
            for (HudElement element : HudManager.getInstance().getElements()) {
                if (element == null) continue;
                String key = element.getClass().getSimpleName();

                if (cachedJson.has(key)) {
                    JsonObject elData = cachedJson.getAsJsonObject(key);
                    if (elData.has("enabled")) {
                        element.setEnabled(elData.get("enabled").getAsBoolean());
                    }
                    element.readConfig(elData);
                }
            }
            loaded = true;
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static final java.util.concurrent.ExecutorService SAVER =
            java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "HudConfig-Save");
                thread.setDaemon(true);
                return thread;
            });

    private static volatile boolean saveQueued;

    public static void save() {
        if (saveQueued) return;
        saveQueued = true;
        SAVER.execute(() -> {
            try {
                writeNow();
            } finally {
                saveQueued = false;
            }
        });
    }

    private static synchronized void writeNow() {
        if (!FOLDER.exists()) {
            FOLDER.mkdirs();
        }

        File tempFile = new File(FOLDER, "hud.json.tmp");
        try {
            JsonObject root = new JsonObject();

            for (HudElement element : HudManager.getInstance().getElements()) {
                if (element == null) continue;
                JsonObject elData = element.writeConfig();
                elData.addProperty("enabled", element.isEnabled());
                root.add(element.getClass().getSimpleName(), elData);
            }

            try (Writer writer = new OutputStreamWriter(new FileOutputStream(tempFile), StandardCharsets.UTF_8)) {
                GSON.toJson(root, writer);
                writer.flush();
            }

            Files.move(tempFile.toPath(), FILE.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) {
            if (tempFile.exists()) tempFile.delete();
            System.err.println("[HudConfig] Ошибка записи hud.json:");
            e.printStackTrace();
        }
    }
}