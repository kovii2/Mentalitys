package cr7.mentality;

import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import lombok.Getter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import cr7.mentality.auxiliary.client.sounds.MySoundEvents;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventListener;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.list.GameTickEvent;
import cr7.mentality.auxiliary.builder.RotationBuilderManager;
import cr7.mentality.kitty.discord.DiscordRPCManager;
import cr7.mentality.kitty.sosiski.account.AccountManager;
import cr7.mentality.kitty.sosiski.command.CommandManager;
import cr7.mentality.kitty.sosiski.config.ConfigManager;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.display.hud.descrimention.HudConfig;
import cr7.mentality.kitty.display.mainmenu.PanelKeyBoardHandler;
import cr7.mentality.kitty.display.mainmenu.PanelLapRenderHandler;
import cr7.mentality.kitty.sosiski.friend.FriendManager;
import cr7.mentality.kitty.module.Modules;
import cr7.mentality.kitty.module.impl.render.CustomKnife;
import cr7.mentality.kitty.module.impl.render.cosmetic.BackpackCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.CapeCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.HeadwearCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.PetsCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.PlayerModelCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.SkinCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.WingsCosmetic;
import cr7.mentality.auxiliary.client.persiki.Tps;
import hh.ru.Info;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.minecraft.util.Util;

import java.awt.*;
import java.io.File;
import java.nio.file.Path;

public class Client implements ModInitializer {
    public static Client INSTANCE;

    @Getter
    public final EventManager eventManager = new EventManager();
    public CommandManager commandManager;
    public ConfigManager configManager;
    public FriendManager friendManager;
    public final Modules moduleManager = new Modules();
    public static float Timer = 1.0f;
    public static final Path dir = getClientDir();

    private static Path getClientDir() {
        return switch (Util.getPlatform()) {
            case WINDOWS -> Path.of(System.getProperty("user.home"), "femboy");
            default -> Path.of(System.getProperty("user.home"), "femboy");
        };
    }

    @Override
    public void onInitialize() {
        INSTANCE = this;
        MySoundEvents.init();

        ClientTickEvents.START_CLIENT_TICK.register(client -> {EventManager.call(new GameTickEvent());});
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {saveAll();});
        init();
    }

    public void init() {
        DiscordRPCManager.INSTANCE.start();
        this.friendManager = FriendManager.getInstance();
        this.friendManager.load();
        AccountManager.getInstance().load();
        this.commandManager = new CommandManager();
        this.configManager = new ConfigManager();
        this.moduleManager.init();
        new PlayerModelCosmetic();
        new SkinCosmetic();
        new CapeCosmetic();
        new WingsCosmetic();
        new BackpackCosmetic();
        new HeadwearCosmetic();
        new PetsCosmetic();
        new CustomKnife();
        HudConfig.init();
        EventManager.register(HudManager.getInstance());
        EventManager.register(RotationBuilderManager.INSTANCE);
        EventManager.register(Tps.INSTANCE);
        EventManager.register(new PanelKeyBoardHandler());
        EventManager.register(new PanelLapRenderHandler());

        this.configManager.loadConfig("default", false);

        EventListener<Event> onEvent = event -> {
            if (event instanceof GameTickEvent) {
                if (DiscordRPCManager.INSTANCE != null) {
                    DiscordRPCManager.INSTANCE.updatePresence(Info.NAME,  Info.getIP());
                }
            }
        };
        EventManager.register(onEvent);
    }

    public static void saveAll() {
        if (INSTANCE != null && INSTANCE.configManager != null) {
            INSTANCE.configManager.saveConfig("default",false);
        }
    }
    public static Client getInstance() {
        return INSTANCE;
    }
}