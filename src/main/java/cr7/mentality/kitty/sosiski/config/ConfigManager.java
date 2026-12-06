
package cr7.mentality.kitty.sosiski.config;

import com.google.gson.*;
        import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.player.SwapManager;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.display.mainmenu.panels.DropdownRenderer;
import cr7.mentality.kitty.display.kidscry2day.CustomTitleScreen;
import cr7.mentality.kitty.display.mainmenu.tabs.SettingsTab;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.cosmetic.Cosmetic;
import cr7.mentality.kitty.module.cosmetic.Cosmetics;
import cr7.mentality.kitty.module.impl.render.ClickGui;
import cr7.mentality.kitty.module.impl.utility.Assist;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingBindUtil;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.sosiski.command.Command;
import lombok.Getter;
import lombok.Setter;

import java.awt.Desktop;
import java.io.*;
        import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Getter
public class ConfigManager {
    @Getter
    private final File configFolder;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final ScheduledExecutorService autoSaveExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "Config-AutoSave-Thread");
        thread.setDaemon(true);
        return thread;
    });

    private final List<Configurable> customConfigurables = new CopyOnWriteArrayList<>();

    @Setter
    private String currentConfig = "default";

    public ConfigManager() {
        this.configFolder = Client.dir.resolve("configs").toFile();
        if (!configFolder.exists()) {
            configFolder.mkdirs();
        }

        autoSaveExecutor.scheduleAtFixedRate(() -> {
            try {
                saveConfig(this.currentConfig, false);
            } catch (Throwable t) {
                System.err.println("[ConfigManager] Ошибка при фоновом автосохранении:");
                t.printStackTrace();
            }
        }, 2, 2, TimeUnit.MINUTES);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                saveConfig(this.currentConfig, false);
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }, "Config-Shutdown-Save"));
    }

    public void register(Configurable configurable) {
        if (configurable != null && !customConfigurables.contains(configurable)) {
            customConfigurables.add(configurable);
        }
    }

    public void resetConfig() {
        if (Client.INSTANCE.moduleManager != null) {
            Client.INSTANCE.moduleManager.getModules().forEach(module -> {
                if (module.isEnabled()) {
                    module.setEnabled(false);
                }
                if (module.getSettings() != null) {
                    module.getSettings().forEach(Setting::resetSetting);
                }
            });
        }

        for (Cosmetic cosmetic : Cosmetics.all()) {
            if (cosmetic == null) continue;
            if (cosmetic.isEnabled()) {
                cosmetic.setEnabled(false);
            }
            cosmetic.getSettings().forEach(Setting::resetSetting);
        }
    }

    private List<Configurable> getAllConfigurables() {
        List<Configurable> list = new ArrayList<>(customConfigurables);

        if (Client.INSTANCE != null && Client.INSTANCE.commandManager != null) {
            try {
                for (Command cmd : Client.INSTANCE.commandManager.getCommands()) {
                    if (cmd instanceof Configurable configurable && !list.contains(configurable)) {
                        list.add(configurable);
                    }
                }
            } catch (Throwable ignored) {}
        }
        return list;
    }

    public synchronized boolean saveConfig(String name, boolean notify) {
        if (name == null || name.trim().isEmpty()) {
            name = "default";
        }

        if (!name.endsWith(".ww")) {
            name += ".ww";
        }

        if (!configFolder.exists()) {
            configFolder.mkdirs();
        }

        File targetFile = new File(configFolder, name);
        File tempFile = new File(configFolder, name + ".tmp");

        try {
            JsonObject root = new JsonObject();
            JsonObject themeJson = new JsonObject();
            themeJson.addProperty("csGuiMode", Theme.getModePanel());
            themeJson.addProperty("colorMode", Theme.getColorMode());
            themeJson.addProperty("themePreset", Theme.getThemePreset());
            themeJson.addProperty("gradientSpeed", Theme.getGradientSpeed());
            themeJson.addProperty("customColor1", Theme.getCustomColor1());
            themeJson.addProperty("customColor2", Theme.getCustomColor2());
            themeJson.addProperty("backgroundMode", Theme.getBackgroundMode());
            themeJson.addProperty("guiStyle", Theme.getGuiStyle());
            themeJson.addProperty("bgColor1", Theme.getBgColor1());
            themeJson.addProperty("bgColor2", Theme.getBgColor2());
            themeJson.addProperty("panelAlpha", Theme.getPanelAlpha());
            themeJson.addProperty("menuBackgroundStyle", CustomTitleScreen.backgroundStyle);
            root.add("theme", themeJson);

            JsonObject swapJson = new JsonObject();
            swapJson.addProperty("mode", SwapManager.INSTANCE.isGroundMode() ? "Ground" : "Grim");
            root.add("swap", swapJson);

            JsonObject modulesJson = new JsonObject();
            if (Client.INSTANCE != null && Client.INSTANCE.moduleManager != null) {
                for (Module module : Client.INSTANCE.moduleManager.getModules()) {
                    if (module == null) continue;

                    JsonObject moduleData = new JsonObject();
                    moduleData.addProperty("enabled", module.isEnabled());

                    if (module.getBind() != null) {
                        module.getBind().save(moduleData);
                    }

                    if (module instanceof Assist sh) {
                        moduleData.add("serverHelperData", sh.saveConfigData());
                    }

                    if (module instanceof ClickGui cg) {
                        moduleData.add("pictureData", cg.savePictureData());
                    }

                    JsonObject settingsJson = new JsonObject();
                    for (Setting<?> setting : module.getSettings()) {
                        if (setting != null && !(setting instanceof HeaderSetting)) {
                            setting.save(settingsJson);
                        }
                    }

                    JsonObject settingBindsJson = SettingBindUtil.write(module.getSettings());
                    if (!settingBindsJson.isEmpty()) {
                        settingsJson.add("__binds", settingBindsJson);
                    }

                    moduleData.add("settings", settingsJson);
                    modulesJson.add(module.getName(), moduleData);
                }
            }
            root.add("modules", modulesJson);

            JsonObject cosmeticsJson = new JsonObject();
            for (Cosmetic cosmetic : Cosmetics.all()) {
                if (cosmetic == null) continue;

                JsonObject cosmeticData = new JsonObject();
                cosmeticData.addProperty("enabled", cosmetic.isEnabled());

                JsonObject settingsJson = new JsonObject();
                for (Setting<?> setting : cosmetic.getSettings()) {
                    if (setting != null && !(setting instanceof HeaderSetting)) {
                        setting.save(settingsJson);
                    }
                }

                cosmeticData.add("settings", settingsJson);
                cosmeticsJson.add(cosmetic.getName(), cosmeticData);
            }
            root.add("cosmetics", cosmeticsJson);

            JsonObject hudJson = new JsonObject();
            if (HudManager.getInstance() != null && HudManager.getInstance().getElements() != null) {
                for (HudElement element : HudManager.getInstance().getElements()) {
                    if (element == null) continue;

                    JsonObject elementData = new JsonObject();
                    elementData.addProperty("enabled", element.isEnabled());
                    elementData.addProperty("x", element.getX());
                    elementData.addProperty("y", element.getY());

                    JsonObject settingsJson = new JsonObject();
                    for (Setting<?> setting : element.getSettings()) {
                        if (setting != null && !(setting instanceof HeaderSetting)) {
                            setting.save(settingsJson);
                        }
                    }
                    elementData.add("settings", settingsJson);
                    elementData.add("custom", element.writeConfig());

                    hudJson.add(element.getClass().getSimpleName(), elementData);
                }
            }
            root.add("hud", hudJson);

            root.add("dropdown_layout", DropdownRenderer.saveLayout());

            JsonObject customDataJson = new JsonObject();
            for (Configurable configurable : getAllConfigurables()) {
                if (configurable == null) continue;
                try {
                    JsonObject data = configurable.saveConfig();
                    if (data != null && configurable.getConfigKey() != null) {
                        customDataJson.add(configurable.getConfigKey(), data);
                    }
                } catch (Exception e) {
                    System.err.println("[ConfigManager] Ошибка сохранения данных для " + configurable.getConfigKey());
                    e.printStackTrace();
                }
            }
            root.add("custom_data", customDataJson);

            try (Writer writer = new OutputStreamWriter(new FileOutputStream(tempFile), StandardCharsets.UTF_8)) {
                gson.toJson(root, writer);
                writer.flush();
            }

            try {
                Files.move(tempFile.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            this.currentConfig = name.replace(".ww", "");

            if (notify) {
                ChatUtil.success("Конфигурация '" + name + "' успешно сохранена!");
            }
            return true;
        } catch (Exception e) {
            if (tempFile.exists()) {
                tempFile.delete();
            }
            if (notify) {
                ChatUtil.error("Не удалось сохранить конфигурацию: " + e.getMessage());
            }
            e.printStackTrace();
            return false;
        }
    }

    public synchronized boolean loadConfig(String name, boolean notify) {
        if (name == null || name.trim().isEmpty()) {
            name = "default";
        }

        if (!name.endsWith(".ww")) {
            name += ".ww";
        }

        File file = new File(configFolder, name);
        if (!file.exists()) {
            if (notify) {
                ChatUtil.error("Конфигурация '" + name + "' не найдена!");
            }
            return false;
        }

        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root.has("theme") && root.get("theme").isJsonObject()) {
                JsonObject themeJson = root.getAsJsonObject("theme");
                if (themeJson.has("csGuiMode")) Theme.setCsGuiMode(themeJson.get("csGuiMode").getAsString());
                if (themeJson.has("colorMode")) Theme.setColorMode(themeJson.get("colorMode").getAsString());
                if (themeJson.has("themePreset")) Theme.setThemePreset(themeJson.get("themePreset").getAsString());
                if (themeJson.has("gradientSpeed")) Theme.setGradientSpeed(themeJson.get("gradientSpeed").getAsFloat());
                if (themeJson.has("customColor1")) Theme.setCustomColor1(themeJson.get("customColor1").getAsInt());
                else if (themeJson.has("accentColor")) Theme.setCustomColor1(themeJson.get("accentColor").getAsInt());
                if (themeJson.has("customColor2")) Theme.setCustomColor2(themeJson.get("customColor2").getAsInt());
                if (themeJson.has("bgColor1")) Theme.setBgColor1(themeJson.get("bgColor1").getAsInt());
                if (themeJson.has("bgColor2")) Theme.setBgColor2(themeJson.get("bgColor2").getAsInt());
                if (themeJson.has("panelAlpha")) Theme.setPanelAlpha(themeJson.get("panelAlpha").getAsFloat());
                if (themeJson.has("menuBackgroundStyle")) {
                    CustomTitleScreen.backgroundStyle = themeJson.get("menuBackgroundStyle").getAsInt();
                }

                SettingsTab.syncFromTheme();
            }
            if (root.has("swap") && root.get("swap").isJsonObject()) {
                JsonObject swapJson = root.getAsJsonObject("swap");
                if (swapJson.has("mode")) {
                    SwapManager.INSTANCE.setMode(swapJson.get("mode").getAsString());
                }
            }

            if (root.has("modules") && Client.INSTANCE != null && Client.INSTANCE.moduleManager != null) {
                JsonObject modulesJson = root.getAsJsonObject("modules");
                for (Module module : Client.INSTANCE.moduleManager.getModules()) {
                    if (module != null && modulesJson.has(module.getName())) {
                        JsonObject moduleData = modulesJson.getAsJsonObject(module.getName());

                        if (moduleData.has("enabled")) {
                            boolean enabled = moduleData.get("enabled").getAsBoolean();
                            if (module.isEnabled() != enabled) {
                                module.setEnabled(enabled);
                            }
                        }

                        if (module.getBind() != null) {
                            module.getBind().load(moduleData);
                        }

                        if (module instanceof Assist sh && moduleData.has("serverHelperData")) {
                            sh.loadConfigData(moduleData.getAsJsonObject("serverHelperData"));
                        }

                        if (module instanceof ClickGui cg && moduleData.has("pictureData")) {
                            cg.loadPictureData(moduleData.getAsJsonObject("pictureData"));
                        }

                        if (moduleData.has("settings")) {
                            JsonObject settingsJson = moduleData.getAsJsonObject("settings");
                            for (Setting<?> setting : module.getSettings()) {
                                if (setting != null) {
                                    setting.load(settingsJson);
                                }
                            }
                            SettingBindUtil.read(module.getSettings(),
                                    settingsJson.has("__binds") ? settingsJson.getAsJsonObject("__binds") : null);
                        }
                    }
                }
            }

            if (root.has("cosmetics") || root.has("modules")) {
                JsonObject cosmeticsJson = root.has("cosmetics")
                        ? root.getAsJsonObject("cosmetics")
                        : root.getAsJsonObject("modules");
                for (Cosmetic cosmetic : Cosmetics.all()) {
                    if (cosmetic == null || !cosmeticsJson.has(cosmetic.getName())) continue;
                    JsonObject cosmeticData = cosmeticsJson.getAsJsonObject(cosmetic.getName());

                    if (cosmeticData.has("settings")) {
                        JsonObject settingsJson = cosmeticData.getAsJsonObject("settings");
                        for (Setting<?> setting : cosmetic.getSettings()) {
                            if (setting != null) {
                                setting.load(settingsJson);
                            }
                        }
                    }

                    if (cosmeticData.has("enabled")) {
                        cosmetic.setEnabled(cosmeticData.get("enabled").getAsBoolean());
                    }
                }
            }

            if (root.has("hud") && HudManager.getInstance() != null) {
                JsonObject hudJson = root.getAsJsonObject("hud");
                for (HudElement element : HudManager.getInstance().getElements()) {
                    if (element == null) continue;
                    String key = element.getClass().getSimpleName();
                    if (hudJson.has(key)) {
                        JsonObject elementData = hudJson.getAsJsonObject(key);
                        if (elementData.has("enabled")) element.setEnabled(elementData.get("enabled").getAsBoolean());
                        if (elementData.has("x")) element.setX(elementData.get("x").getAsFloat());
                        if (elementData.has("y")) element.setY(elementData.get("y").getAsFloat());

                        if (elementData.has("settings")) {
                            JsonObject settingsJson = elementData.getAsJsonObject("settings");
                            for (Setting<?> setting : element.getSettings()) {
                                if (setting != null) {
                                    setting.load(settingsJson);
                                }
                            }
                        }

                        if (elementData.has("custom")) element.readConfig(elementData.getAsJsonObject("custom"));
                    }
                }
            }

            if (root.has("dropdown_layout") && root.get("dropdown_layout").isJsonObject()) {
                DropdownRenderer.loadLayout(root.getAsJsonObject("dropdown_layout"));
            }

            JsonObject customDataJson = root.has("custom_data") ? root.getAsJsonObject("custom_data") : null;
            for (Configurable configurable : getAllConfigurables()) {
                if (configurable == null || configurable.getConfigKey() == null) continue;
                try {
                    if (customDataJson != null && customDataJson.has(configurable.getConfigKey())) {
                        configurable.loadConfig(customDataJson.getAsJsonObject(configurable.getConfigKey()));
                    } else {
                        configurable.loadConfig(new JsonObject());
                    }
                } catch (Exception e) {
                    System.err.println("[ConfigManager] Ошибка загрузки данных для " + configurable.getConfigKey());
                    e.printStackTrace();
                }
            }

            this.currentConfig = name.replace(".ww", "");

            if (notify) {
                ChatUtil.success("Конфигурация '" + name + "' успешно загружена!");
            }
            return true;
        } catch (Exception e) {
            if (notify) {
                ChatUtil.error("Ошибка при чтении конфигурации: " + e.getMessage());
            }
            e.printStackTrace();
            return false;
        }
    }

    public List<String> getAvailableConfigs() {
        List<String> list = new ArrayList<>();
        File[] files = configFolder.listFiles((dir, name) -> name.endsWith(".ww"));
        if (files != null) {
            for (File file : files) {
                list.add(file.getName().replace(".ww", ""));
            }
        }
        return list;
    }

    public void openFolder(File file) {
        if (!file.exists()) {
            file.mkdirs();
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(file);
            } else {
                String os = System.getProperty("os.name").toLowerCase();
                if (os.contains("win")) {
                    Runtime.getRuntime().exec(new String[]{"explorer.exe", file.getAbsolutePath()});
                } else if (os.contains("mac")) {
                    Runtime.getRuntime().exec(new String[]{"open", file.getAbsolutePath()});
                } else {
                    Runtime.getRuntime().exec(new String[]{"xdg-open", file.getAbsolutePath()});
                }
            }
        } catch (Exception e) {
            ChatUtil.error("Не удалось открыть папку: " + e.getMessage());
        }
    }
}