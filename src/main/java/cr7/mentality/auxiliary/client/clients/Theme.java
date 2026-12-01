package cr7.mentality.auxiliary.client.clients;

import lombok.Getter;
import lombok.Setter;

public final class Theme {
    @Getter @Setter
    private static int customColor1 = ColorUtil.rgba(0, 160, 255, 255);

    @Getter @Setter
    private static int customColor2 = ColorUtil.rgba(140, 0, 255, 255);

    @Getter @Setter
    private static float gradientSpeed = 1.0F;

    @Getter
    private static String modePanel = "Mode 1";

    public static void setCsGuiMode(String mode) {
        if (mode != null && !mode.isEmpty()) {
            modePanel = mode;
        }
    }

    public static String getGuiStyle() {
        return "CsGui";
    }

    public static String getBackgroundMode() {
        return "Blur";
    }

    @Getter @Setter
    private static String colorMode = "1 Color";

    @Getter @Setter
    private static String themePreset = "Custom";

    public static final String[] PRESETS = {"Custom", "Lavender", "Dark Night", "Blood Moon", "Autumn", "Green", "Sakura", "Ocean"};

    public static void applyPreset(String preset) {
        themePreset = preset;
    }

    public static int getPresetColor1(String preset) {
        return switch (preset) {
            case "Lavender" -> ColorUtil.rgba(185, 150, 240, 255);
            case "Dark Night" -> ColorUtil.rgba(45, 95, 160, 255);
            case "Blood Moon" -> ColorUtil.rgba(195, 40, 50, 255);
            case "Autumn" -> ColorUtil.rgba(245, 140, 45, 255);
            case "Green" -> ColorUtil.rgba(45, 215, 150, 255);
            case "Sakura" -> ColorUtil.rgba(255, 145, 185, 255);
            case "Ocean" -> ColorUtil.rgba(0, 195, 255, 255);
            default -> customColor1;
        };
    }

    public static int getPresetColor2(String preset) {
        return switch (preset) {
            case "Lavender" -> ColorUtil.rgba(110, 70, 175, 255);
            case "Dark Night" -> ColorUtil.rgba(15, 22, 38, 255);
            case "Blood Moon" -> ColorUtil.rgba(65, 12, 18, 255);
            case "Autumn" -> ColorUtil.rgba(165, 50, 25, 255);
            case "Green" -> ColorUtil.rgba(15, 100, 70, 255);
            case "Sakura" -> ColorUtil.rgba(175, 60, 130, 255);
            case "Ocean" -> ColorUtil.rgba(0, 55, 135, 255);
            default -> customColor2;
        };
    }

    public static int getActiveColor1() {
        return getPresetColor1(themePreset);
    }

    public static int getActiveColor2() {
        return getPresetColor2(themePreset);
    }

    public static int getAccentColor() {
        if ("2 Colors".equalsIgnoreCase(colorMode)) {
            return getAccentColor(0);
        }
        return getActiveColor1();
    }

    public static int getAccentColor(int offset) {
        if (!"2 Colors".equalsIgnoreCase(colorMode)) {
            return getActiveColor1();
        }
        double time = ((System.currentTimeMillis() + offset) / 1000.0) * gradientSpeed;
        float factor = (float) ((Math.sin(time * 2.2) + 1.0) / 2.0);
        return ColorUtil.lerp(getActiveColor1(), getActiveColor2(), factor);
    }

    public static int getAccentWithAlpha(int alpha) {
        return ColorUtil.withAlpha(getAccentColor(), alpha);
    }

    public static int getAccentWithAlpha(int alpha, int offset) {
        return ColorUtil.withAlpha(getAccentColor(offset), alpha);
    }

    @Getter @Setter
    private static int bgColor1 = ColorUtil.rgba(18, 18, 24, 255);

    @Getter @Setter
    private static int bgColor2 = ColorUtil.rgba(12, 12, 16, 255);

    @Getter @Setter
    private static float panelAlpha = 0.90F;

    public static final int SHADOW = ColorUtil.rgba(13, 13, 16, 255);
    public static final int BG_CARD = ColorUtil.rgba(20, 20, 26, 255);
    public static final int BG_CARD_ACTIVE = ColorUtil.rgba(24, 26, 34, 255);
    public static final int BG_ELEMENT = ColorUtil.rgba(26, 26, 33, 255);
    public static final int DIVIDER_COLOR = ColorUtil.rgba(255, 255, 255, 25);
    public static final int BG_COLOR = ColorUtil.rgba(16, 16, 20, 195);
    public static final int TEXT_MAIN = ColorUtil.rgba(245, 245, 250, 255);
    public static final int TEXT_MUTED = ColorUtil.rgba(130, 130, 140, 255);
    public static final int VAS = ColorUtil.rgba(14,14,14,20);
}