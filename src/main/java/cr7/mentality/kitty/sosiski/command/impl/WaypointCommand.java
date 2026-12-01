package cr7.mentality.kitty.sosiski.command.impl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.sosiski.config.Configurable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import cr7.mentality.Client;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.sosiski.command.Command;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.MsdfFont;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class WaypointCommand extends Command implements Configurable {

    private static final Identifier POINTSMARK_TEXTURE = Identifier.fromNamespaceAndPath("mentality", "images/world/pointsmark.png");
    private static final Map<String, Waypoint> waypoints = new ConcurrentHashMap<>();

    public WaypointCommand() {
        super("waypoint", "Установка 3D меток (вейпоинтов) в мире");
        EventManager.register(this);
    }

    @Override
    public String getConfigKey() {
        return "waypoints";
    }

    @Override
    public JsonObject saveConfig() {
        JsonObject object = new JsonObject();
        JsonArray array = new JsonArray();

        for (Waypoint wp : waypoints.values()) {
            JsonObject wpJson = new JsonObject();
            wpJson.addProperty("name", wp.name());
            wpJson.addProperty("x", wp.pos().x);
            wpJson.addProperty("y", wp.pos().y);
            wpJson.addProperty("z", wp.pos().z);
            array.add(wpJson);
        }

        object.add("list", array);
        return object;
    }

    @Override
    public void loadConfig(JsonObject json) {
        waypoints.clear();
        if (json == null || !json.has("list")) {
            return;
        }

        JsonArray array = json.getAsJsonArray("list");
        for (JsonElement el : array) {
            if (!el.isJsonObject()) continue;
            JsonObject wpJson = el.getAsJsonObject();

            String name = wpJson.get("name").getAsString();
            double x = wpJson.get("x").getAsDouble();
            double y = wpJson.get("y").getAsDouble();
            double z = wpJson.get("z").getAsDouble();

            waypoints.put(name.toLowerCase(), new Waypoint(name, new Vec3(x, y, z)));
        }
    }

    @Override
    public List<String> aliases() {
        return List.of("wp", "point", "waypoints", "mark");
    }

    private String getPrefix() {
        if (Client.INSTANCE != null && Client.INSTANCE.commandManager != null) {
            return Client.INSTANCE.commandManager.getPrefix();
        }
        return ".";
    }

    @Override
    public void build(LiteralArgumentBuilder<ClientSuggestionProvider> builder) {
        builder.executes(context -> {
            String prefix = getPrefix();
            ChatUtil.info("Инфа Waypoint");
            ChatUtil.entry(prefix + "waypoint <name> <x> <y> <z>", "Создать именованную точку с Y");
            ChatUtil.entry(prefix + "waypoint del/remove <name>", "Удалить точку по имени");
            ChatUtil.entry(prefix + "waypoint list", "Список всех активных точек");
            ChatUtil.entry(prefix + "waypoint clear / off", "Очистить все точки");
            return 1;
        });

        LiteralArgumentBuilder<ClientSuggestionProvider> clearArg = LiteralArgumentBuilder.literal("clear");
        clearArg.executes(context -> clearAllWaypoints());
        builder.then(clearArg);

        LiteralArgumentBuilder<ClientSuggestionProvider> offArg = LiteralArgumentBuilder.literal("off");
        offArg.executes(context -> clearAllWaypoints());
        builder.then(offArg);

        LiteralArgumentBuilder<ClientSuggestionProvider> stopArg = LiteralArgumentBuilder.literal("stop");
        stopArg.executes(context -> clearAllWaypoints());
        builder.then(stopArg);

        LiteralArgumentBuilder<ClientSuggestionProvider> listArg = LiteralArgumentBuilder.literal("list");
        listArg.executes(context -> listWaypoints());
        builder.then(listArg);

        LiteralArgumentBuilder<ClientSuggestionProvider> delArg = LiteralArgumentBuilder.literal("del");
        delArg.then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("name", StringArgumentType.word()).executes(context -> removeWaypoint(StringArgumentType.getString(context, "name"))));
        builder.then(delArg);

        LiteralArgumentBuilder<ClientSuggestionProvider> removeArg = LiteralArgumentBuilder.literal("remove");
        removeArg.then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("name", StringArgumentType.word()).executes(context -> removeWaypoint(StringArgumentType.getString(context, "name"))));
        builder.then(removeArg);

        builder.then(RequiredArgumentBuilder.<ClientSuggestionProvider, Double>argument("x", DoubleArgumentType.doubleArg())
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, Double>argument("z", DoubleArgumentType.doubleArg())
                        .executes(context -> {
                            double x = DoubleArgumentType.getDouble(context, "x");
                            double z = DoubleArgumentType.getDouble(context, "z");
                            return addWaypoint("Waypoint", x, null, z);
                        }))
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, Double>argument("y", DoubleArgumentType.doubleArg())
                        .then(RequiredArgumentBuilder.<ClientSuggestionProvider, Double>argument("z", DoubleArgumentType.doubleArg())
                                .executes(context -> {
                                    double x = DoubleArgumentType.getDouble(context, "x");
                                    double y = DoubleArgumentType.getDouble(context, "y");
                                    double z = DoubleArgumentType.getDouble(context, "z");
                                    return addWaypoint("Waypoint", x, y, z);
                                })))
        );

        builder.then(RequiredArgumentBuilder.<ClientSuggestionProvider, String>argument("name", StringArgumentType.word())
                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, Double>argument("x", DoubleArgumentType.doubleArg())
                        .then(RequiredArgumentBuilder.<ClientSuggestionProvider, Double>argument("z", DoubleArgumentType.doubleArg())
                                .executes(context -> {
                                    String name = StringArgumentType.getString(context, "name");
                                    double x = DoubleArgumentType.getDouble(context, "x");
                                    double z = DoubleArgumentType.getDouble(context, "z");
                                    return addWaypoint(name, x, null, z);
                                }))
                        .then(RequiredArgumentBuilder.<ClientSuggestionProvider, Double>argument("y", DoubleArgumentType.doubleArg())
                                .then(RequiredArgumentBuilder.<ClientSuggestionProvider, Double>argument("z", DoubleArgumentType.doubleArg())
                                        .executes(context -> {
                                            String name = StringArgumentType.getString(context, "name");
                                            double x = DoubleArgumentType.getDouble(context, "x");
                                            double y = DoubleArgumentType.getDouble(context, "y");
                                            double z = DoubleArgumentType.getDouble(context, "z");
                                            return addWaypoint(name, x, y, z);
                                        }))))
        );
    }

    private static int addWaypoint(String name, double x, Double y, double z) {
        double actualY = (y != null) ? y : (mc.player != null ? mc.player.getY() + 1.0 : 64.0);

        Vec3 pos = new Vec3(x, actualY, z);
        waypoints.put(name.toLowerCase(), new Waypoint(name, pos));

        ChatUtil.info("Метка §a" + name + " §7создана на §f(X: " + (int) x + ", Y: " + (int) actualY + ", Z: " + (int) z + ")");
        return 1;
    }

    private static int removeWaypoint(String name) {
        if (waypoints.remove(name.toLowerCase()) != null) {
            ChatUtil.info("Метка §c" + name + " §7успешно удалена.");
        } else {
            ChatUtil.error("Метка с именем §e" + name + " §cне найдена!");
        }
        return 1;
    }

    private static int clearAllWaypoints() {
        if (waypoints.isEmpty()) {
            ChatUtil.info("Список меток уже пуст.");
            return 1;
        }
        waypoints.clear();
        ChatUtil.info("Все метки в мире §cудалены§7.");
        return 1;
    }

    private static int listWaypoints() {
        if (waypoints.isEmpty()) {
            ChatUtil.info("У вас нет активных меток.");
            return 1;
        }
        ChatUtil.info("Список меток (§a-" + waypoints.size() + "§7):");
        for (Waypoint wp : waypoints.values()) {
            Vec3 p = wp.pos();
            ChatUtil.entry(wp.name(), "X: " + (int) p.x + ", Y: " + (int) p.y + ", Z: " + (int) p.z);
        }
        return 1;
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        if (waypoints.isEmpty()) {
            return;
        }

        Minecraft mc = event.getClient();
        if (mc == null || mc.level == null || mc.player == null) {
            return;
        }

        var extractor = event.getGuiGraphicsExtractor();
        if (extractor == null) {
            return;
        }

        Matrix3x2fStack pose = extractor.pose();
        Vec3 cameraEye = mc.gameRenderer.mainCamera().position();
        MsdfFont font = Fonts.SF_MEDIUM;

        for (Waypoint wp : waypoints.values()) {
            Vec3 pos = wp.pos();

            Render3DUtil.ScreenPoint screenPos = Render3DUtil.projectToScreen(mc, pos);
            if (screenPos == null) {
                continue;
            }

            double dist = cameraEye.distanceTo(pos);
            if (dist <= 0.2) {
                continue;
            }
            float markerSize = 12;

            pose.pushMatrix();
            pose.translate(screenPos.x(), screenPos.y());
            Render2D.drawTexture(POINTSMARK_TEXTURE, -markerSize, -markerSize, markerSize / 1.4f, markerSize, 0.0F, Theme.getAccentColor());
            pose.popMatrix();

            String distText = (int) Math.round(dist) + "m";
            String fullLabel = wp.name() + " " + distText;

            float fontSize = Math.min(12.0F, Math.max(8.5F, 8.0F + markerSize * 0.08F));
            float textWidth = font.getWidth(fullLabel, fontSize);

            Fonts.drawString(font, fullLabel, screenPos.x() - textWidth / 1.6F, screenPos.y() - markerSize - fontSize - 2.0F, fontSize, ColorUtil.rgba(255, 255, 255, 255));
        }
    }

    private record Waypoint(String name, Vec3 pos) {}
}