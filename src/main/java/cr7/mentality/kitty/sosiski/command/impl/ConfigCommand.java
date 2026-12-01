package cr7.mentality.kitty.sosiski.command.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import cr7.mentality.kitty.sosiski.config.ConfigManager;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.kitty.sosiski.command.Command;

import java.util.List;

public class ConfigCommand extends Command {

    public ConfigCommand() {
        super("cfg", "Управление конфигурациями");
    }

    @Override
    public List<String> aliases() {
        return List.of("config", "configs");
    }

    private String getPrefix() {
        if (Client.INSTANCE != null && Client.INSTANCE.commandManager != null) {
            return Client.INSTANCE.commandManager.getPrefix();
        }
        return ".";
    }

    @Override
    public void build(LiteralArgumentBuilder<ClientSuggestionProvider> builder) {
        SuggestionProvider<ClientSuggestionProvider> configSuggestions = (context, suggestionsBuilder) -> {
            if (Client.INSTANCE != null && Client.INSTANCE.configManager != null) {
                for (String cfg : Client.INSTANCE.configManager.getAvailableConfigs()) {
                    if (cfg.toLowerCase().startsWith(suggestionsBuilder.getRemaining().toLowerCase())) {
                        suggestionsBuilder.suggest(cfg);
                    }
                }
            }
            return suggestionsBuilder.buildFuture();
        };

        builder.executes(context -> {
            String prefix = getPrefix();
            ChatUtil.info("Управление конфигурацией:");
            ChatUtil.entry(prefix + "cfg save <название>", "Сохранить текущую конфигурацию");
            ChatUtil.entry(prefix + "cfg load <название>", "Загрузить конфигурацию");
            ChatUtil.entry(prefix + "cfg list", "Список всех сохраненных конфигураций");
            ChatUtil.entry(prefix + "cfg reset", "Сбросить настройки и выключить все модули");
            ChatUtil.entry(prefix + "cfg dir", "Открыть папку с конфигурациями");
            return 1;
        });

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("save")
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("name", StringArgumentType.word())
                        .executes(context -> {
                            if (Client.INSTANCE.configManager == null) {
                                ChatUtil.error("ConfigManager не инициализирован!");
                                return 0;
                            }
                            String name = StringArgumentType.getString(context, "name");
                            Client.INSTANCE.configManager.saveConfig(name, true);
                            return 1;
                        }))
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("load")
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("name", StringArgumentType.word())
                        .suggests(configSuggestions)
                        .executes(context -> {
                            if (Client.INSTANCE.configManager == null) {
                                ChatUtil.error("ConfigManager не инициализирован!");
                                return 0;
                            }
                            String name = StringArgumentType.getString(context, "name");
                            Client.INSTANCE.configManager.loadConfig(name, true);
                            return 1;
                        }))
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("list")
                .executes(context -> {
                    if (Client.INSTANCE.configManager == null) {
                        ChatUtil.error("ConfigManager не инициализирован!");
                        return 0;
                    }
                    List<String> configs = Client.INSTANCE.configManager.getAvailableConfigs();
                    if (configs.isEmpty()) {
                        ChatUtil.info("Сохраненных конфигураций не найдено.");
                    } else {
                        ChatUtil.info("Список конфигураций (" + configs.size() + "):");
                        for (String cfg : configs) {
                            ChatUtil.entry(cfg, "");
                        }
                    }
                    return 1;
                })
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("reset")
                .executes(context -> {
                    if (Client.INSTANCE.configManager == null) {
                        ChatUtil.error("ConfigManager не инициализирован!");
                        return 0;
                    }

                    Client.INSTANCE.configManager.resetConfig();
                    ChatUtil.info("Конфигурация сброшена: все настройки возвращены по умолчанию, модули отключены.");
                    return 1;
                })
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("dir")
                .executes(context -> {
                    if (Client.INSTANCE.configManager == null) {
                        ChatUtil.error("ConfigManager не инициализирован!");
                        return 0;
                    }
                    Client.INSTANCE.configManager.openFolder(Client.INSTANCE.configManager.getConfigFolder());
                    ChatUtil.info("Папка с конфигурациями открыта.");
                    return 1;
                })
        );
    }
}