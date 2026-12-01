package cr7.mentality.kitty.sosiski.command.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import cr7.mentality.kitty.sosiski.config.ConfigManager;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.builder.RotationBuilderManager;
import cr7.mentality.kitty.sosiski.command.Command;

import java.util.List;


public class BuilderCommand extends Command {

    public BuilderCommand() {
        super("builder", "Обучение и запись кастомных ротаций");
    }

    @Override
    public List<String> aliases() {
        return List.of("rotbuild", "aimbuild");
    }

    private String getPrefix() {
        if (Client.INSTANCE != null && Client.INSTANCE.commandManager != null) {
            return Client.INSTANCE.commandManager.getPrefix();
        }
        return ".";
    }

    @Override
    public void build(LiteralArgumentBuilder<ClientSuggestionProvider> builder) {
        SuggestionProvider<ClientSuggestionProvider> rawSessionSuggestions = (context, suggestionsBuilder) -> {
            suggestionsBuilder.suggest("all");
            for (String session : RotationBuilderManager.INSTANCE.getAvailableRawSessions()) {
                if (session.toLowerCase().startsWith(suggestionsBuilder.getRemaining().toLowerCase())) {
                    suggestionsBuilder.suggest(session);
                }
            }
            return suggestionsBuilder.buildFuture();
        };

        SuggestionProvider<ClientSuggestionProvider> modelSuggestions = (context, suggestionsBuilder) -> {
            for (String model : RotationBuilderManager.INSTANCE.getAvailableProfiles()) {
                if (model.toLowerCase().startsWith(suggestionsBuilder.getRemaining().toLowerCase())) {
                    suggestionsBuilder.suggest(model);
                }
            }
            return suggestionsBuilder.buildFuture();
        };

        builder.executes(context -> {
            String p = getPrefix();
            ChatUtil.info("Управление нейро-ротацией Builder:");
            ChatUtil.entry(p + "builder start [название]", "Начать/продолжить запись сессии");
            ChatUtil.entry(p + "builder stop", "Остановить запись и сохранить данные");
            ChatUtil.entry(p + "builder train", "Обучить по всем сессиям (Авто-подбор эпох)");
            ChatUtil.entry(p + "builder train <сессия>", "Обучить сессию (Авто-подбор эпох)");
            ChatUtil.entry(p + "builder train <сессия> <эпохи>", "Обучить модель с указанием кол-ва эпох");
            ChatUtil.entry(p + "builder load <профиль>", "Загрузить обученный профиль");
            ChatUtil.entry(p + "builder dir", "Открыть папку с файлами");
            return 1;
        });

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("start")
                .executes(context -> {
                    RotationBuilderManager.INSTANCE.start("default");
                    return 1;
                })
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("name", StringArgumentType.word())
                        .suggests(rawSessionSuggestions)
                        .executes(context -> {
                            String name = StringArgumentType.getString(context, "name");
                            RotationBuilderManager.INSTANCE.start(name);
                            return 1;
                        }))
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("stop")
                .executes(context -> {
                    RotationBuilderManager.INSTANCE.stop();
                    return 1;
                })
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("train")
                .executes(context -> {
                    RotationBuilderManager.INSTANCE.train("all", 0);
                    return 1;
                })
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("name", StringArgumentType.word())
                        .suggests(rawSessionSuggestions)
                        .executes(context -> {
                            String name = StringArgumentType.getString(context, "name");
                            RotationBuilderManager.INSTANCE.train(name, 0);
                            return 1;
                        })
                        .then(RequiredArgumentBuilder.<ClientSuggestionProvider, Integer>argument("epochs", IntegerArgumentType.integer(10, 20000))
                                .executes(context -> {
                                    String name = StringArgumentType.getString(context, "name");
                                    int epochs = IntegerArgumentType.getInteger(context, "epochs");
                                    RotationBuilderManager.INSTANCE.train(name, epochs);
                                    return 1;
                                }))
                )
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("load")
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("name", StringArgumentType.word())
                        .suggests(modelSuggestions)
                        .executes(context -> {
                            String name = StringArgumentType.getString(context, "name");
                            RotationBuilderManager.INSTANCE.load(name);
                            return 1;
                        }))
        );

        builder.then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("dir")
                .executes(context -> {
                    Client.INSTANCE.configManager.openFolder(RotationBuilderManager.INSTANCE.getBuilderFolder());
                    ChatUtil.info("Папка с датасетами открыта.");
                    return 1;
                })
        );
    }
}