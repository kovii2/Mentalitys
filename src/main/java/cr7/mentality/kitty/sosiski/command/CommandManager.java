package cr7.mentality.kitty.sosiski.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import cr7.mentality.kitty.sosiski.command.impl.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.kitty.sosiski.command.impl.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static cr7.mentality.IMinecraft.mc;


public class CommandManager {
    private final String prefix = ".";
    private final List<Command> commands = new ArrayList<>();
    private final CommandDispatcher<ClientSuggestionProvider> dispatcher = new CommandDispatcher<>();

    public CommandManager() {
        register(new HelpCommand());
        register(new ConfigCommand());
        register(new GpsCommand());
        register(new BuilderCommand());
        register(new FriendCommand());
        register(new WaypointCommand());
        register(new SellCommand());
        register(new BindCommand());
    }

    public void register(Command command) {
        commands.add(command);

        LiteralArgumentBuilder<ClientSuggestionProvider> builder = LiteralArgumentBuilder.literal(command.name());
        command.build(builder);
        LiteralCommandNode<ClientSuggestionProvider> node = dispatcher.register(builder);

        for (String alias : command.aliases()) {
            dispatcher.register(LiteralArgumentBuilder.<ClientSuggestionProvider>literal(alias).redirect(node));
        }
    }

    public boolean execute(String message) {
        if (!message.startsWith(prefix)) {
            return false;
        }

        String commandLine = message.substring(prefix.length()).trim();
        if (commandLine.isEmpty()) {
            ChatUtil.error("Вы не ввели команду! Используйте " + prefix + "help");
            return true;
        }

        try {
            ClientSuggestionProvider source = mc.player != null && mc.player.connection != null
                    ? mc.player.connection.getSuggestionsProvider()
                    : null;

            if (source != null) {
                dispatcher.execute(commandLine, source);
            }
        } catch (CommandSyntaxException e) {
            ChatUtil.error("Ошибка синтаксиса: " + e.getMessage());
        } catch (Exception e) {
            ChatUtil.error("Неизвестная ошибка при выполнении: " + e.getMessage());
            e.printStackTrace();
        }

        return true;
    }

    public CommandDispatcher<ClientSuggestionProvider> getDispatcher() {
        return dispatcher;
    }

    public Command find(String name) {
        for (Command cmd : commands) {
            if (cmd.name().equalsIgnoreCase(name) ||
                    cmd.aliases().stream().anyMatch(a -> a.equalsIgnoreCase(name))) {
                return cmd;
            }
        }
        return null;
    }

    public List<Command> getCommands() {
        return Collections.unmodifiableList(commands);
    }

    public String getPrefix() {
        return prefix;
    }
}