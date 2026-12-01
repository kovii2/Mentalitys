package cr7.mentality.kitty.discord;

import hh.ru.Info;
import cr7.mentality.kitty.discord.jni.DiscordEventHandlers;
import cr7.mentality.kitty.discord.jni.DiscordRPC;
import cr7.mentality.kitty.discord.jni.DiscordRichPresence;

import java.util.Objects;

public class DiscordRPCManager {
    static {
        System.setProperty("jna.encoding", "UTF-8");
    }
    public static final DiscordRPCManager INSTANCE = new DiscordRPCManager();
    private static final String CLIENT_ID = "1558741790734028824";
    private static final long RETRY_INTERVAL_MS = 15_000L;

    private final DiscordRPC rpc = DiscordRPC.INSTANCE;
    private volatile boolean started = false;
    private volatile boolean discordReady = false;
    private volatile boolean shutdownRequested = false;
    private Thread thread;
    private final DiscordRichPresence presence = new DiscordRichPresence();
    private long startTimestamp;

    private String lastDetails = "";
    private String lastState = "";

    public void start() {
        if (thread != null && thread.isAlive()) return;

        shutdownRequested = false;
        startTimestamp = System.currentTimeMillis() / 1000L;

        DiscordEventHandlers handlers = new DiscordEventHandlers();
        handlers.ready = (user) -> {
            System.out.println("Discord RPC успешно подключен для: " + user.username + "#" + user.discriminator);
            discordReady = true;
        };

        handlers.errored = (errorCode, message) -> {
            System.err.println("Discord RPC Error (" + errorCode + "): " + message);
        };

        handlers.disconnected = (errorCode, message) -> {
            System.out.println("Discord RPC Disconnected (" + errorCode + "): " + message);
            discordReady = false;
        };

        thread = new Thread(() -> {
            while (!shutdownRequested) {
                try {
                    rpc.Discord_Initialize(CLIENT_ID, handlers, true, "");
                    started = true;

                    presence.startTimestamp = startTimestamp;
                    presence.largeImageKey = "logo";
                    presence.largeImageText = Info.NAME;
                    updatePresenceFields();

                    rpc.Discord_UpdatePresence(presence);

                    while (!shutdownRequested) {
                        rpc.Discord_RunCallbacks();
                        Thread.sleep(2000L);
                    }
                    break;
                } catch (InterruptedException e) {
                    break;
                } catch (Throwable t) {
                    started = false;
                    discordReady = false;
                    try { rpc.Discord_Shutdown(); } catch (Throwable ignored) {}
                    try { Thread.sleep(RETRY_INTERVAL_MS); } catch (InterruptedException ie) { break; }
                }
            }
        }, "Discord-RPC-Callback");

        thread.setDaemon(true);
        thread.start();
    }

    public void updatePresence(String details, String state) {
        updateStatus(details, state);
    }

    public synchronized void updateStatus(String details, String state) {
        if (!started || shutdownRequested) return;

        if (Objects.equals(lastDetails, details) && Objects.equals(lastState, state)) {
            return;
        }

        try {
            this.lastDetails = details;
            this.lastState = state;

            presence.details = details;
            presence.state = state;
            updatePresenceFields();
            rpc.Discord_UpdatePresence(presence);
        } catch (Throwable ignored) {}
    }

    private void updatePresenceFields() {
        if (presence.details == null || presence.details.isEmpty()) {
            presence.details = Info.NAME + " " + Info.Version;
        }
        if (presence.state == null || presence.state.isEmpty()) {
            presence.state =  Info.getIP();
        }
        if (presence.largeImageKey == null) presence.largeImageKey = "logo";
        if (presence.largeImageText == null) presence.largeImageText = Info.NAME;

        presence.button_label_1 = "yt developer";
        presence.button_url_1 = "https://www.youtube.com/@qu4ick";
        presence.button_label_2 = "Tg developer";
        presence.button_url_2 = "https://t.me/Yn0Gasai";
    }

    public boolean isInitialized() {
        return started && discordReady;
    }

    public void stop() {
        shutdownRequested = true;
        started = false;
        discordReady = false;
        if (thread != null && thread.isAlive()) {
            thread.interrupt();
        }
        try {
            rpc.Discord_Shutdown();
        } catch (Throwable ignored) {}
    }
}