package cr7.mentality.kitty.display.hud.impl;

import com.google.gson.JsonObject;
import cr7.mentality.kitty.display.hud.descrimention.AnimatedTextTracker;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import cr7.mentality.kitty.module.settings.impl.MultiEnumSetting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.persiki.Tps;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;

import java.util.*;

public final class InfoHud extends HudElement implements IMinecraft {
    public MultiEnumSetting<Part> mode = multiEnum("Mode",Part.IP);
    public enum Part implements EnumChoice {
        TPS("Tps", IconUse.TPS),
        COORDS("Coords", IconUse.CORD),
        BPS("BPS", IconUse.BPS),
        IP("IP", IconUse.WORLD);

        final String title;
        final IconUse icon;

        Part(String title, IconUse icon) {
            this.title = title;
            this.icon = icon;
        }
        @Override public String getRenderName(){return title;}
    }

    public enum ShadowMode implements EnumChoice{
        OFF("Off"),
        SOFT("Soft"),
        DARK("Dark"),
        GLOW("Glow");

        final String title;

        ShadowMode(String title) {
            this.title = title;
        }
        @Override public String getRenderName(){return title;}
    }

    private static final float HEIGHT = 16;
    private static final float PADDING_X = 6;
    private static final float GAP = 5;
    private EnumSetting<ShadowMode> s = enumSetting("Shadow",ShadowMode.OFF);
    private final Map<Part, AnimatedTextTracker> textAnimators = new EnumMap<>(Part.class);

    private final String[] partValues = new String[Part.values().length];
    private long valuesRefreshedAt = 0L;


    public InfoHud() {
        super("info", "Info", 10.0F, 30.0F, 180.0F, HEIGHT);
        for (Part p : Part.values()) {
            textAnimators.put(p, new AnimatedTextTracker());
        }
    }


    private int getShadowColor(float alphaMult) {
        return switch (s.get()) {
            case SOFT -> ColorUtil.rgba(0, 0, 0, (int) (90 * alphaMult));
            case DARK -> ColorUtil.rgba(0, 0, 0, (int) (165 * alphaMult));
            case GLOW -> ColorUtil.withAlpha(Theme.getAccentColor(), (int) (110 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (s.get()) {
            case SOFT -> 5;
            case DARK -> 7.5F;
            case GLOW -> 10.0F;
            default -> 0.0F;
        };
    }


    @Override
    public void draw(Render2DEvent event) {
        if (!enabled) return;

        refreshValues();
        updateDimensions();

        float x = getX();
        float y = getY();
        float w = getWidth();

        if (w <= PADDING_X * 2.0F) return;

        if (s.get() != ShadowMode.OFF) {
            Render2D.drawShadow(x, y, w, HEIGHT, 6.0F, getShadowRadius(), getShadowColor(1.0F));
        }

        Render2D.drawBlur(x, y, w, HEIGHT, 6.0F, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), 1.0F);

        Render2D.drawGradientRound(x, y, w, HEIGHT, 6.0F, getThemeBgTop(), getThemeBgTop(), getThemeBgBottom(), getThemeBgBottom());

        float cursorX = x + PADDING_X;
        for (Part part : Part.values()) {
            if (!mode.isEnabled(part)) continue;
            renderPart(part, cursorX, y);
            cursorX += getPartWidth(part) + GAP;
        }
    }

    private void renderPart(Part part, float px, float py) {
        String text = partValue(part);
        AnimatedTextTracker tracker = textAnimators.get(part);
        tracker.update(text);

        float waveOffset = (px * 0.035F) - (System.currentTimeMillis() / 420.0F);
        float wave = (float) (Math.sin(waveOffset) * 0.5D + 0.5D);

        int accent = Theme.getAccentColor();
        int softAccent = ColorUtil.interpolateColor(Theme.TEXT_MAIN, accent, 0.1F);
        int baseColor = ColorUtil.lerp(Theme.TEXT_MAIN, softAccent, wave);

        float textY = py + 3.5F;

        if (part.icon != null) {
            int iconCol = ColorUtil.withAlpha(accent, 255);
            Fonts.drawIcon(part.icon, px + 1.0F, py + 4.5F, 8.0F, iconCol);
            tracker.render(px + 11.0F, textY, 8.5F, baseColor);
        } else {
            tracker.render(px + 1.5F, textY, 8.5F, baseColor);
        }
    }

    private void updateDimensions() {
        if (mc.getWindow() == null) return;

        float calcW = PADDING_X * 2.0F;
        int count = 0;
        for (Part p : Part.values()) {
            if (mode.isEnabled(p)) {
                calcW += getPartWidth(p) + GAP;
                count++;
            }
        }
        if (count > 0) calcW -= GAP;

        float targetW = count == 0 ? 0.0F : Math.max(16.0F, calcW);

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();
        this.draggable.setSize(targetW, HEIGHT, screenW, screenH);
    }

    private float getPartWidth(Part p) {
        float iconW = (p.icon != null) ? 11.0F : 3.0F;
        return iconW + Fonts.SF_MEDIUM.getWidth(partValue(p), 8.5F) + 2.0F;
    }

    private void refreshValues() {
        long now = System.currentTimeMillis();
        if (now - valuesRefreshedAt < 100L) return;
        valuesRefreshedAt = now;
        for (Part part : Part.values()) {
            partValues[part.ordinal()] = computePartValue(part);
        }
    }

    private String partValue(Part part) {
        String value = partValues[part.ordinal()];
        return value != null ? value : computePartValue(part);
    }

    private String computePartValue(Part p) {
        return switch (p) {
            case TPS -> String.format(Locale.US, "%.1f tps", Mth.clamp(Tps.INSTANCE.effectiveTps(), 1.0F, 20.0F));
            case COORDS -> String.format("%.0f, %.0f, %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
            case IP -> getServerAddress();
            case BPS -> {
                double dx = mc.player.getX() - mc.player.xo;
                double dz = mc.player.getZ() - mc.player.zo;
                double speed = Math.hypot(dx, dz) * 20.0D;
                yield String.format(Locale.US, "%.1f bps", speed);
            }
        };
    }

    private String getServerAddress() {
        ServerData data = mc.getCurrentServer();
        if (data == null) return "Singleplayer";
        return data.ip;
    }


}