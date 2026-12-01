package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;

public final class BlockHighlight extends Module {
    public static final String VARIANT_DEFAULT = "Default";
    public static final String VARIANT_DEEP_SPACE = "Deep Space";
    public static final String VARIANT_CORNERS = "Neon Corners";

    public final ModeSetting modes = mode("Mode", VARIANT_DEFAULT, VARIANT_DEEP_SPACE, VARIANT_CORNERS, VARIANT_DEFAULT);
    public final ModeSetting cornerStyle = mode("Corner Style", "Soft Glow", "Stripes", "Corner Lines", "Soft Glow").visible(() -> modes.is(VARIANT_CORNERS));
    public final CheckBox themeColor = checkbox("Color from Theme", true);
    public final ColorSetting customColor = color("Color", ColorUtil.rgba(140, 170, 255, 255)).visible(() -> !themeColor.get());
    public final CheckBox ignoreDepth = checkbox("Ignore Wall", false);
    public final SliderSetting animationSpeed = slider("Speed Animation", 12.0F, 1.0F, 30.0F, 0.5F);
    public final SliderSetting fillAlpha = slider("Fill Alpha", 0.18F, 0.0F, 1.0F, 0.02F).visible(() -> modes.is(VARIANT_DEFAULT));
    public final SliderSetting glowIntensity = slider("Glow Intensity", 1.0F, 0.2F, 2.5F, 0.05F).visible(() -> modes.is(VARIANT_DEFAULT));
    public final CheckBox edgeGlow = checkbox("Edge Glow", true).visible(() -> modes.is(VARIANT_DEFAULT));
    public final SliderSetting shaderSpeed = slider("Speed shader", 1.0F, 0.1F, 3.0F, 0.05F).visible(() -> !modes.is(VARIANT_DEFAULT));
    public final SliderSetting shaderIntensity = slider("Intensity", 1.4F, 0.1F, 3.0F, 0.05F).visible(() -> !modes.is(VARIANT_DEFAULT));

    public BlockHighlight() {
        super("BlockHighLight", "Свечение выделенного блока", Category.RENDER);
        sub("World");
    }

    public boolean enables() {
        return this.isState();
    }

    public int getColors() {
        return this.themeColor.getValue() ? Theme.getAccentColor() : this.customColor.getValue();
    }
}