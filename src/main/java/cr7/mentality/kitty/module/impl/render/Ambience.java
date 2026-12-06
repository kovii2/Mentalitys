package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.impl.module.ShaderSky;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

public class Ambience extends Module {
    public static Ambience INSTANCE;

    public static final String[] SKY_MODES = new String[]{
            "Starry Sky", "Nebula", "Plasma", "Caustic", "Aurora"
    };

    private final MultiSetting customFog = multi("Fog", true);
    private final SliderSetting fogStart = customFog.slider("Distance start", 5.0f, 0.0f, 100.0f, 1.0f);
    private final SliderSetting fogEnd = customFog.slider("Distance end", 40.0f, 5.0f, 256.0f, 1.0f);
    private final CheckBox themeColor = customFog.checkbox("Color Fog from Theme", false);
    private final ColorSetting fogColor = customFog.color("Color Fog", 0xFF8A55FF).visible(() -> !themeColor.getValue());

    public final MultiSetting useVolumetricFog = multi("Volume Fog", false);
    public final CheckBox volFogTheme = useVolumetricFog.checkbox("Color Volume from Theme", true);
    public final ColorSetting volFogColor = useVolumetricFog.color("Color Fog", ColorUtil.rgba(255, 100, 180, 255)).visible(() -> !volFogTheme.getValue());
    public final SliderSetting volFogDensity = useVolumetricFog.slider("Density", 0.8f, 0.1f, 1.0f, 0.05f);
    public final SliderSetting volFogThickness = useVolumetricFog.slider("Thickness", 0.6f, 0.0f, 1.0f, 0.05f);
    public final SliderSetting volFogHeight = useVolumetricFog.slider("Height", 15.0f, 2.0f, 60.0f, 1.0f);

    public final MultiSetting lightning = multi("Lightning", true);
    public final CheckBox lightningTheme = lightning.checkbox("Color Lightning from Theme", false);
    public final ColorSetting lightningColor = lightning.color("Color", ColorUtil.rgba(210, 235, 255, 255)).visible(() -> !lightningTheme.getValue());
    public final SliderSetting lightningFrequency = lightning.slider("Frequency", 7.0f, 1.5f, 30.0f, 0.5f);
    public final SliderSetting lightningIntensity = lightning.slider("Intensity Lightning", 1.8f, 0.2f, 4.0f, 0.1f);

    public final MultiSetting skys = multi("Shader Sky", false);
    public final ModeSetting custsky = skys.mode("Sky mode", "Starry Sky", SKY_MODES);
    public final CheckBox thusm = skys.checkbox("Color Sky from Theme", false);

    public final ColorSetting skyColor = skys.color("Sky Color", ColorUtil.rgba(70, 140, 255, 255)).visible(() -> !thusm.getValue());
    public final ColorSetting skySecondaryColor = skys.color("Sky Secondary Color", ColorUtil.rgba(145, 65, 255, 255)).visible(() -> !thusm.getValue());

    public final SliderSetting skyScale = skys.slider("Sky Scale", 1.0f, 0.25f, 4.0f, 0.05f);
    public final SliderSetting skySpeed = skys.slider("Sky Speed", 0.85f, 0.1f, 4.0f, 0.05f);
    public final ModeSetting skyQuality = skys.mode("Quality", "Mid", "Low", "Mid", "Powerful");

    public final MultiSetting sta = multi("Saturation", false);
    public final SliderSetting sts = sta.slider("Intensity satur", 1, -1, 2, 0.05f);
    public final MultiSetting extr = multi("LightMapExtract", false).visible(() -> !skys.get());
    public final CheckBox themse = extr.checkbox("Color Light for Theme", false);
    public final ColorSetting exts1 = extr.color("Custom 1 color", ColorUtil.WHITE).visible(() -> !themse.get());
    public final ColorSetting exts2 = extr.color("Custom 2 color", ColorUtil.BLUE).visible(() -> !themse.get());

    public final MultiSetting puddles = multi("Puddles", true);
    public final SliderSetting puddleCoverage = puddles.slider("Puddle Coverage", 0.65F, 0.1F, 1.0F, 0.05F);
    public final SliderSetting puddleWaveSpeed = puddles.slider("Wave Speed", 1.2F, 0.1F, 3.0F, 0.1F);
    public final SliderSetting puddleWaveStrength = puddles.slider("Wave Ripples", 0.6F, 0.0F, 2.0F, 0.05F);
    public final SliderSetting puddleReflect = puddles.slider("Reflectivity", 0.9F, 0.1F, 1.0F, 0.05F);
    public final SliderSetting puddleScale = puddles.slider("Puddle Scale", 0.25F, 0.05F, 0.8F, 0.05F);
    public final ModeSetting puddleQuality = puddles.mode("Quality", "Mid", "Low", "Mid", "Powerful");

    public final MultiSetting winterSnow = multi("Snow", false);
    public final ModeSetting winterQuality = winterSnow.mode("Quality", "Mid", "Low", "Mid", "Powerful");
    public final SliderSetting winterHeight = winterSnow.slider("Height", 0.14F, 0.04F, 0.26F, 0.01F);
    public final SliderSetting winterStrength = winterSnow.slider("Strength", 0.7F, 0.1F, 2.0F, 0.05F);
    public final SliderSetting winterSpeed = winterSnow.slider("Speed", 1.0F, 0.2F, 3.0F, 0.1F);
    public final CheckBox winterFootprints = winterSnow.checkbox("Footprints", true);
    public final ModeSetting winterWeather = winterSnow.mode("Weather", "Snowfall", "Clear", "Snowfall", "Blizzard");

    private final MultiSetting customTime = multi("Time Change", true);
    private final ModeSetting timeMode = customTime.mode("Time", "Day", "Dawn", "Day", "Evening", "Night", "Custom");
    private final SliderSetting timeSlider = customTime.slider("Custom Time", 6000.0f, 0.0f, 24000.0f, 500.0f)
            .visible(() -> timeMode.getValue().equalsIgnoreCase("Custom"));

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

    public boolean usesWinter() {
        return isState() && this.winterSnow.getValue();
    }

    public float getWinterHeight() {
        return this.winterHeight.getValue();
    }

    public float getWinterStrength() {
        return this.winterStrength.getValue();
    }

    public float getWinterSpeed() {
        return this.winterSpeed.getValue();
    }

    public boolean usesWinterFootprints() {
        return this.winterFootprints.getValue();
    }

    public int winterQualityLevel() {
        return qualityLevel(this.winterQuality.getValue());
    }

    public int winterWeatherIndex() {
        return switch (this.winterWeather.getValue().toLowerCase()) {
            case "snowfall" -> 1;
            case "blizzard" -> 2;
            default -> 0;
        };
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