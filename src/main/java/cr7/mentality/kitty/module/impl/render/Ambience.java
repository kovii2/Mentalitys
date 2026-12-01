package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.world.module.cw.ShaderSky;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

public class Ambience extends Module {
    public static Ambience INSTANCE;

    public static final String[] SKY_MODES = new String[]{
            "Starry Sky", "Nebula", "Plasma", "Caustic"
    };

    private final HeaderSetting fogHeader = header("Custom Fog");
    private final CheckBox customFog = checkbox("Fog", true);
    private final SliderSetting fogStart = slider("Distance start", 5.0f, 0.0f, 100.0f, 1.0f).visible(customFog::getValue);
    private final SliderSetting fogEnd = slider("Distance end", 40.0f, 5.0f, 256.0f, 1.0f).visible(customFog::getValue);
    private final CheckBox themeColor = checkbox("Color Fog from Theme", false).visible(customFog::getValue);
    private final ColorSetting fogColor = color("Color Fog", 0xFF8A55FF).visible(() -> customFog.getValue() && !themeColor.getValue());

    private final HeaderSetting volFogHeader = header("Volume Fog");
    public final CheckBox useVolumetricFog = checkbox("Volume Fog", false);
    public final CheckBox volFogTheme = checkbox("Color Volume from Theme", true).visible(useVolumetricFog::getValue);
    public final ColorSetting volFogColor = color("Color Fog", ColorUtil.rgba(255, 100, 180, 255)).visible(() -> useVolumetricFog.getValue() && !volFogTheme.getValue());
    public final SliderSetting volFogDensity = slider("Density", 0.8f, 0.1f, 1.0f, 0.05f).visible(useVolumetricFog::getValue);
    public final SliderSetting volFogThickness = slider("Thickness", 0.6f, 0.0f, 1.0f, 0.05f).visible(useVolumetricFog::getValue);
    public final SliderSetting volFogHeight = slider("Height", 15.0f, 2.0f, 60.0f, 1.0f).visible(useVolumetricFog::getValue);

    private final HeaderSetting lightningHeader = header("Lightning");
    public final CheckBox lightning = checkbox("Lightning", true);
    public final CheckBox lightningTheme = checkbox("Color Lightning from Theme", false).visible(lightning::getValue);
    public final ColorSetting lightningColor = color("Color", ColorUtil.rgba(210, 235, 255, 255)).visible(() -> lightning.getValue() && !lightningTheme.getValue());
    public final SliderSetting lightningFrequency = slider("Frequency", 7.0f, 1.5f, 30.0f, 0.5f).visible(lightning::getValue);
    public final SliderSetting lightningIntensity = slider("Intensity Lightning", 1.8f, 0.2f, 4.0f, 0.1f).visible(lightning::getValue);

    private final HeaderSetting shadrsk = header("Shader Sky");
    public final CheckBox skys = checkbox("Shader Sky", false);
    public final ModeSetting custsky = mode("Sky mode", "Starry Sky", SKY_MODES).visible(skys::getValue);
    public final CheckBox thusm = checkbox("Color Sky from Theme", false).visible(skys::getValue);

    public final ColorSetting skyColor = color("Sky Color", ColorUtil.rgba(70, 140, 255, 255)).visible(() -> skys.getValue() && !thusm.getValue());
    public final ColorSetting skySecondaryColor = color("Sky Secondary Color", ColorUtil.rgba(145, 65, 255, 255)).visible(() -> skys.getValue() && !thusm.getValue());

    public final SliderSetting skyScale = slider("Sky Scale", 1.0f, 0.25f, 4.0f, 0.05f).visible(skys::getValue);
    public final SliderSetting skySpeed = slider("Sky Speed", 0.85f, 0.1f, 4.0f, 0.05f).visible(skys::getValue);
    public final ModeSetting skyQuality = mode("Quality", "Mid", "Low", "Mid", "Powerful").visible(skys::getValue);

    private final HeaderSetting saturatin = header("Extract");
    public final CheckBox sta = checkbox("Saturation", false);
    public final SliderSetting sts = slider("Intensity satur", 1, -1, 2, 0.05f).visible(sta::getValue);
    public final CheckBox extr = checkbox("LightMapExtract", false).visible(() -> !skys.get());
    public final CheckBox themse = checkbox("Color Light for Theme", false).visible(extr::get);
    public final ColorSetting exts1 = color("Custom 1 color", ColorUtil.WHITE).visible(() -> !themse.get() && extr.get());
    public final ColorSetting exts2 = color("Custom 2 color", ColorUtil.BLUE).visible(() -> !themse.get() && extr.get());

    private final HeaderSetting pidl = header("Puddles");
    public final CheckBox puddles = checkbox("Puddles", true);
    public final SliderSetting puddleCoverage = slider("Puddle Coverage", 0.65F, 0.1F, 1.0F, 0.05F).visible(puddles::getValue);
    public final SliderSetting puddleWaveSpeed = slider("Wave Speed", 1.2F, 0.1F, 3.0F, 0.1F).visible(puddles::getValue);
    public final SliderSetting puddleWaveStrength = slider("Wave Ripples", 0.6F, 0.0F, 2.0F, 0.05F).visible(puddles::getValue);
    public final SliderSetting puddleReflect = slider("Reflectivity", 0.9F, 0.1F, 1.0F, 0.05F).visible(puddles::getValue);
    public final SliderSetting puddleScale = slider("Puddle Scale", 0.25F, 0.05F, 0.8F, 0.05F).visible(puddles::getValue);
    public final ModeSetting puddleQuality = mode("Quality", "Mid", "Low", "Mid", "Powerful").visible(puddles::getValue);

    private final HeaderSetting timeHeader = header("Time Change");
    private final CheckBox customTime = checkbox("Time Change", true);
    private final ModeSetting timeMode = mode("Time", "Day", "Dawn", "Day", "Evening", "Night", "Custom").visible(customTime::getValue);
    private final SliderSetting timeSlider = slider("Custom Time", 6000.0f, 0.0f, 24000.0f, 500.0f)
            .visible(() -> customTime.getValue() && timeMode.getValue().equalsIgnoreCase("Custom"));

    public Ambience() {
        super("Ambience", "Так же Прекрассно как и песни animegirl88/sekairotten/отравленный", Category.RENDER);
        sub("World");
        INSTANCE = this;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        ShaderSky.reset();
    }

    public boolean isCustomFogEnabled() {
        return isState() && customFog.getValue();
    }

    public float getFogStart() {
        return fogStart.getValue();
    }

    public float getFogEnd() {
        return fogEnd.getValue();
    }

    public int getFogColorRGB() {
        if (themeColor.getValue()) {
            return Theme.getAccentColor();
        }
        return fogColor.getValue();
    }

    public boolean usesVolumetricFog() {
        return isState() && this.useVolumetricFog.getValue();
    }

    public int getVolumetricFogColor() {
        if (this.volFogTheme.getValue()) {
            return Theme.getAccentColor();
        }
        return this.volFogColor.getValue();
    }

    public boolean usesLightning() {
        return isState() && this.lightning.getValue();
    }

    public int getLightningColorRGB() {
        if (this.lightningTheme.getValue()) {
            return Theme.getAccentColor();
        }
        return this.lightningColor.getValue();
    }

    public boolean usesSaturation() {
        return isState() && this.sta.getValue() && Math.abs(this.sts.getValue()) > 1.0E-4D;
    }

    public boolean usesPuddles() {
        return isState() && this.puddles.getValue();
    }

    public boolean isCustomTimeEnabled() {
        return isState() && customTime.getValue();
    }

    public long getCustomDayTime() {
        return switch (timeMode.getValue().toLowerCase()) {
            case "dawn" -> 23000L;
            case "day" -> 6000L;
            case "evening" -> 13000L;
            case "night" -> 18000L;
            case "custom" -> timeSlider.getValue().longValue();
            default -> 6000L;
        };
    }

    public static boolean skyShaderActive() {
        return INSTANCE != null && INSTANCE.isState() && INSTANCE.skys.getValue();
    }

    public static boolean skyEnvironmentActive() {
        return skyShaderActive() && mc.level != null && mc.level.dimensionType().hasSkyLight();
    }


    public static boolean isLightmapActive() {
        if (INSTANCE == null || !INSTANCE.isState() || mc.level == null || !mc.level.dimensionType().hasSkyLight()) {
            return false;
        }
        return INSTANCE.skys.getValue() || INSTANCE.extr.getValue();
    }

    public int skyModeIndex() {
        String current = this.custsky.getValue();
        for (int i = 0; i < SKY_MODES.length; i++) {
            if (SKY_MODES[i].equalsIgnoreCase(current)) {
                return i;
            }
        }
        return 0;
    }

    public int skyEnvironmentColor() {
        if (this.thusm.getValue()) {
            return Theme.getAccentColor();
        }
        return this.skyColor.getValue();
    }


    public int getTargetLightmapColor() {
        if (this.skys.getValue()) {
            return skyEnvironmentColor();
        }

        if (this.themse.getValue()) {
            return Theme.getAccentColor();
        }

        int c1 = this.exts1.getValue();
        int c2 = this.exts2.getValue();
        if (c1 == c2) {
            return c1;
        }

        float progress = (float) ((Math.sin(System.currentTimeMillis() / 800.0) + 1.0) * 0.5);
        return interpolateColor(c1, c2, progress);
    }

    private static int interpolateColor(int color1, int color2, float factor) {
        int a1 = (color1 >> 24) & 0xFF, r1 = (color1 >> 16) & 0xFF, g1 = (color1 >> 8) & 0xFF, b1 = color1 & 0xFF;
        int a2 = (color2 >> 24) & 0xFF, r2 = (color2 >> 16) & 0xFF, g2 = (color2 >> 8) & 0xFF, b2 = color2 & 0xFF;
        int a = (int) (a1 + (a2 - a1) * factor);
        int r = (int) (r1 + (r2 - r1) * factor);
        int g = (int) (g1 + (g2 - g1) * factor);
        int b = (int) (b1 + (b2 - b1) * factor);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public int skyQualityLevel() {
        return qualityLevel(this.skyQuality.getValue());
    }

    public int puddleQualityLevel() {
        return qualityLevel(this.puddleQuality.getValue());
    }

    private static int qualityLevel(String value) {
        if ("Low".equalsIgnoreCase(value)) {
            return 0;
        }
        if ("Powerful".equalsIgnoreCase(value)) {
            return 2;
        }
        return 1;
    }

    public void renderSkyShader() {
        int color1 = this.thusm.getValue() ? Theme.getAccentColor() : this.skyColor.getValue();
        int color2 = this.thusm.getValue() ? Theme.getAccentColor() : this.skySecondaryColor.getValue();

        ShaderSky.render(
                this.skyModeIndex(),
                this.skyScale.getValue(),
                this.skySpeed.getValue(),
                color1,
                color2,
                this.skyQualityLevel()
        );
    }
}