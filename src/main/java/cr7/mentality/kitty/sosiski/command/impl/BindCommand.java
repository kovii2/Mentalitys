package cr7.mentality.kitty.sosiski.command.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.sosiski.command.Command;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class BindCommand extends Command {

    public BindCommand() {
        super("bind", "Управление биндами модулей");
    }

    @Override
    public List<String> aliases() {
        return List.of("binds");
    }

    private String getPrefix() {
        if (Client.INSTANCE != null && Client.INSTANCE.commandManager != null) {
            return Client.INSTANCE.commandManager.getPrefix();
        }
        return ".";
    }

    private List<Module> modules() {
        if (Client.INSTANCE == null || Client.INSTANCE.moduleManager == null) return List.of();
        List<Module> modules = new ArrayList<>(Client.INSTANCE.moduleManager.getModules());
        modules.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
        return modules;
    }

    private Module findModule(String name) {
        if (name == null) return null;
        String normalized = normalize(name);
        for (Module module : modules()) {
            if (module.getName().equalsIgnoreCase(name.trim()) || normalize(module.getName()).equals(normalized)) {
                return module;
            }
        }
        return null;
    }

    private String normalize(String value) {
        return value.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    private static int parseKey(String input) {
        if (input == null) return BindSetting.UNBOUND;
        String wanted = input.trim().toUpperCase();
        if (wanted.isEmpty()) return BindSetting.UNBOUND;

        if (wanted.matches("M[1-8]")) {
            return KeyUtil.fromMouseButton(Integer.parseInt(wanted.substring(1)) - 1);
        }

        for (int code = GLFW.GLFW_KEY_SPACE; code <= GLFW.GLFW_KEY_LAST; code++) {
            String name = KeyUtil.getKeyName(code);
            if (name == null) continue;
            if (name.equalsIgnoreCase(wanted) || name.replace(" ", "").equalsIgnoreCase(wanted)) {
                return code;
            }
        }

        if (wanted.length() == 1) {
            char c = wanted.charAt(0);
            if (c >= 'A' && c <= 'Z') return GLFW.GLFW_KEY_A + (c - 'A');
            if (c >= '0' && c <= '9') return GLFW.GLFW_KEY_0 + (c - '0');
        }

        return BindSetting.UNBOUND;
    }

    @Override
    public void build(LiteralArgumentBuilder<ClientSuggestionProvider> builder) {
        SuggestionProvider<ClientSuggestionProvider> moduleSuggestions = (context, suggestionsBuilder) -> {
            String remaining = suggestionsBuilder.getRemaining().toLowerCase();
            for (Module module : modules()) {
                if (module.getName().toLowerCase().startsWith(remaining)) {
                    suggestionsBuilder.suggest(module.getName());
                }
            }
            return suggestionsBuilder.buildFuture();
        };

        builder.executes(context -> {
            String prefix = getPrefix();
            ChatUtil.info("Управление биндами:");
            ChatUtil.entry(prefix + "bind list", "Список забинженных модулей");
            ChatUtil.entry(prefix + "bind add <модуль> <клавиша>", "Забиндить модуль (например R, F1, SPACE, M3)");
            ChatUtil.entry(prefix + "bind remove <модуль>", "Убрать бинд модуля");
            ChatUtil.entry(prefix + "bind clear", "Убрать все бинды модулей");
            return 1;
        });

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("list")
                .executes(context -> {
                    List<Module> bound = new ArrayList<>();
                    for (Module module : modules()) {
                        if (module.getBind() != null && module.getBind().isBound()) {
                            bound.add(module);
                        }
                    }

                    if (bound.isEmpty()) {
                        ChatUtil.info("Забинженных модулей нет.");
                        return 1;
                    }

                    ChatUtil.info("Список биндов (" + bound.size() + "):");
                    for (Module module : bound) {
                        List<String> keys = new ArrayList<>();
                        for (int i = 0; i < module.getBind().size(); i++) {
                            if (!module.getBind().isVisibleAt(i)) continue;
                            keys.add(KeyUtil.getKeyName(module.getBind().get(i)));
                        }
                        ChatUtil.entry(module.getName(), String.join(" / ", keys));
                    }
                    return 1;
                })
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("add")
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("module", StringArgumentType.string())
                        .suggests(moduleSuggestions)
                        .then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("key", StringArgumentType.string())
                                .executes(context -> {
                                    String moduleName = StringArgumentType.getString(context, "module");
                                    String keyName = StringArgumentType.getString(context, "key");

                                    Module module = findModule(moduleName);
                                    if (module == null) {
                                        ChatUtil.error("Модуль '" + moduleName + "' не найден.");
                                        return 0;
                                    }

                                    int code = parseKey(keyName);
                                    if (code == BindSetting.UNBOUND) {
                                        ChatUtil.error("Клавиша '" + keyName + "' не найдена.");
                                        return 0;
                                    }

                                    module.getBind().setSingle(code);
                                    ChatUtil.success(module.getName() + " забинжен на " + KeyUtil.getKeyName(code));
                                    return 1;
                                })))
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("remove")
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("module", StringArgumentType.string())
                        .suggests(moduleSuggestions)
                        .executes(context -> {
                            String moduleName = StringArgumentType.getString(context, "module");

                            Module module = findModule(moduleName);
                            if (module == null) {
                                ChatUtil.error("Модуль '" + moduleName + "' не найден.");
                                return 0;
                            }

                            if (!module.getBind().isBound()) {
                                ChatUtil.info("У модуля " + module.getName() + " нет бинда.");
                                return 1;
                            }

                            module.getBind().clear();
                            ChatUtil.success("Бинд снят с " + module.getName());
                            return 1;
                        }))
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("clear")
                .executes(context -> {
                    int cleared = 0;
                    for (Module module : modules()) {
                        if (module.getBind() != null && module.getBind().isBound()) {
                            module.getBind().clear();
                            cleared++;
                        }
                    }
                    ChatUtil.success("Бинды сняты с модулей: " + cleared);
                    return 1;
                })
        );
    }
}
