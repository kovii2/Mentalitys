package cr7.mentality.kitty.display.hud.impl;

import cr7.mentality.kitty.display.hud.descrimention.AnimatedTextTracker;
import cr7.mentality.kitty.module.impl.utility.InfoSpoof;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import cr7.mentality.kitty.module.settings.impl.MultiEnumSetting;
import hh.ru.Info;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Map;

public final class WatermarkHud extends HudElement implements IMinecraft {

    public enum Part implements EnumChoice {
        NAME("Name", null),
        FPS("FPS", IconUse.FPS),
        TIME("Time", IconUse.CLOCK),
        PING("Ping", IconUse.PING),
        NICK("Nick", IconUse.PERSONS);

        final String title;
        final IconUse icon;

        Part(String title, IconUse icon) {
            this.title = title;
            this.icon = icon;
        }

        @Override
        public String getRenderName() {
            return title;
        }
    }

    public enum ShadowMode implements EnumChoice {
        OFF("Off"),
        SOFT("Soft"),
        DARK("Dark"),
        GLOW("Glow");

        final String title;

        ShadowMode(String title) {
            this.title = title;
        }

        @Override
        public String getRenderName() {
            return title;
        }
    }

    private static final float HEIGHT = 16.0F;
    private static final float PADDING_X = 6.0F;
    private static final float GAP = 5.0F;

    private final EnumSetting<ShadowMode> shadow = enumSetting("Shadow", ShadowMode.DARK);
    private final MultiEnumSetting<Part> mode = multiEnum("Elements", Part.NAME, Part.FPS, Part.PING, Part.TIME);

    private final Map<Part, AnimatedTextTracker> textAnimators = new EnumMap<>(Part.class);
    public WatermarkHud() {
        super("watermark", "Watermark", 10.0F, 10.0F, 240.0F, HEIGHT);
        for (Part p : Part.values()) {
            textAnimators.put(p, new AnimatedTextTracker());
        }
    }

    private int getShadowColor(float alphaMult) {
        return switch (shadow.get()) {
            case SOFT -> ColorUtil.multiplyAlpha(Theme.SHADOW,(90 * alphaMult));
            case DARK -> ColorUtil.rgba(0, 0, 0, (int) (165 * alphaMult));
            case GLOW -> ColorUtil.withAlpha(Theme.getAccentColor(), (int) (110 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (shadow.get()) {
            case SOFT -> 5.0F;
            case DARK -> 7.5F;
            case GLOW -> 10.0F;
            default -> 0.0F;
        };
    }

    @Override
    public void draw(Render2DEvent event) {
        if (!enabled) return;

        updateDimensions();

        float x = getX();
        float y = getY();
        float w = getWidth();

        if (w <= PADDING_X * 2.0F) return;

        if (shadow.get() != ShadowMode.OFF) {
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
        String text = getPartValue(part);
        AnimatedTextTracker tracker = textAnimators.get(part);
        tracker.update(text);

        float waveOffset = (px * 0.035F) - (System.currentTimeMillis() / 420.0F);
        float wave = (float) (Math.sin(waveOffset) * 0.5D + 0.5D);

        int accent = Theme.getAccentColor();
        int baseColor;

        if (part == Part.NAME) {
            int lightAccent = ColorUtil.interpolateColor(accent, ColorUtil.WHITE, 0.45F);
            baseColor = ColorUtil.lerp(accent, lightAccent, wave);
        } else {
            int softAccent = ColorUtil.interpolateColor(Theme.TEXT_MAIN, accent, 0.1F);
            baseColor = ColorUtil.lerp(Theme.TEXT_MAIN, softAccent, wave);
        }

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
        return iconW + Fonts.SF_MEDIUM.getWidth(getPartValue(p), 8.5F) + 2.0F;
    }

    private String getPlayerName() {
        if (mc.player == null) return "Player";
        String name = mc.player.getGameProfile().name();
        return InfoSpoof.filter(name);
    }

    private String getPartValue(Part part) {
        return switch (part) {
            case NAME -> Info.NAME;
            case FPS -> mc.getFps() + " fps";
            case TIME -> LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
            case NICK -> getPlayerName();
            case PING -> getPing() + "ms";
        };
    }

    private int getPing() {
        if (mc.getConnection() == null || mc.player == null) return 0;
        var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info != null ? info.getLatency() : 0;
    }
}