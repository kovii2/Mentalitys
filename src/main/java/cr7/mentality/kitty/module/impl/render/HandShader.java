package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.kitty.module.settings.impl.*;
import lombok.Getter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.ItemColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.renders.hands.men.HandShaderRenderer;

import java.util.List;


public final class HandShader extends Module {

    public static final String FILL = "Fill";
    public static final String OUTLINE = "OutLine";
    public static final String GLOW = "Glow";

    public static final String PLASMA = "Transfusion";
    public static final String GLASS = "Glass";
    public static final String SOLID = "Solid";
    public static final String NOISE = "Noise";
    public static final String HOLOGRAM = "HoloGram";

    public static final String FLAME_CALM = "Calm";
    public static final String FLAME_UP = "Up";
    public static final String FLAME_DOWN = "Down";

    private final HeaderSetting asda = header("Main");
    public final MultiModeSetting modes = multiMode(
            "Эффекты",
            List.of(FILL, GLOW),
            FILL, OUTLINE, GLOW
    );

    public final ModeSetting fillType = mode("Type Fill", PLASMA,
            PLASMA, GLASS, SOLID, NOISE, HOLOGRAM
    ).visible(() -> modes.isEnabled(FILL));

    public final CheckBox themeColor = checkbox("Color from Theme", true);
    public final ColorSetting color = color("Color", ColorUtil.rgba(255, 120, 20, 255)).visible(() -> !themeColor.getValue());
    public final SliderSetting speeds = slider("Speed Fill", 1.4f, 0.1f, 5.0f, 0.1f).visible(() -> modes.isEnabled(FILL));

    private final HeaderSetting ass = header("Fire").visible(()->modes.isEnabled(GLOW));
    public final CheckBox itemColor = checkbox("Color fire from item", true).visible(() -> modes.isEnabled(GLOW));
    public final CheckBox fireTrail = checkbox("Fire trail", true).visible(() -> modes.isEnabled(GLOW));
    public final ModeSetting flameDirection = mode("Behavior fire", FLAME_CALM, FLAME_CALM, FLAME_UP, FLAME_DOWN).visible(() -> modes.isEnabled(GLOW) && fireTrail.getValue());
    public final SliderSetting flameSpeed = slider("Speed fire", 1.4f, 0.1f, 5.0f, 0.1f).visible(() -> modes.isEnabled(GLOW)&& fireTrail.get());
    public final SliderSetting flameTrail = slider("Length fire", 0.91f, 0.50f, 0.98f, 0.01f).visible(() -> modes.isEnabled(GLOW) &&fireTrail.get());
    public final SliderSetting glowRadius = slider("Radius ", 20.0f, 2.0f, 50.0f, 1.0f).visible(() -> modes.isEnabled(GLOW));
    public final SliderSetting glowStrength = slider("Brightness ", 1.2f, 0.1f, 3.0f, 0.05f).visible(() -> modes.isEnabled(GLOW));
    public final SliderSetting blurPasses = slider("Quality blur", 2.0f, 1.0f, 4.0f, 1.0f).visible(() -> modes.isEnabled(GLOW));
    private final HeaderSetting trailHeader = header("Шлейф").visible(() -> modes.isEnabled(GLOW));
    public final ModeSetting trailMode = mode("Шлейф", "Нет", "Нет", "Энергия", "Ленты").visible(() -> modes.isEnabled(GLOW));
    public final SliderSetting energyLifetime = slider("Длина энергии", 1.0f, 0.4f, 2.0f, 0.05f).visible(this::isEnergyTrail);
    public final SliderSetting energyThickness = slider("Яркость энергии", 1.35f, 0.5f, 2.5f, 0.05f).visible(this::isEnergyTrail);
    public final SliderSetting energyTurbulence = slider("Движение энергии", 1.3f, 0.0f, 2.0f, 0.05f).visible(this::isEnergyTrail);
    public final SliderSetting energySmoothness = slider("Пульсация энергии", 1.0f, 0.0f, 2.0f, 0.05f).visible(this::isEnergyTrail);
    public final SliderSetting energyInertia = slider("Шлейф за камерой", 0.05f, 0.0f, 2.0f, 0.05f).visible(this::isEnergyTrail);
    public final SliderSetting ribbonLifetime = slider("Длина лент", 0.3f, 0.15f, 3.0f, 0.05f).visible(this::isRibbonTrail);
    public final SliderSetting ribbonWidth = slider("Ширина лент", 0.55f, 0.25f, 1.5f, 0.05f).visible(this::isRibbonTrail);
    public final SliderSetting ribbonIntensity = slider("Яркость лент", 1.0f, 0.0f, 2.5f, 0.05f).visible(this::isRibbonTrail);
    public final SliderSetting ribbonInertia = slider("Сила лент за камерой", 0.1f, 0.0f, 2.0f, 0.05f).visible(this::isRibbonTrail);
    public final SliderSetting ribbonRise = slider("Подъём лент", 0.32f, 0.0f, 1.0f, 0.01f).visible(this::isRibbonTrail);
    public final SliderSetting ribbonWobble = slider("Изгиб лент", 2.0f, 0.0f, 2.0f, 0.05f).visible(this::isRibbonTrail);
    public final SliderSetting ribbonSpeed = slider("Скорость волн", 1.5f, 0.0f, 3.0f, 0.05f).visible(this::isRibbonTrail);
    public final CheckBox ribbonSwingResponse = checkbox("Ленты при ударе", true).visible(this::isRibbonTrail);
    public final CheckBox ribbonEatingResponse = checkbox("Ленты при еде", true).visible(this::isRibbonTrail);
    public final SliderSetting ribbonPower = slider("Сила", 0.7f, 0.0f, 2.5f, 0.05f).visible(this::isRibbonResponse);
    public final SliderSetting ribbonResponseLifetime = slider("Длина", 0.65f, 0.15f, 3.0f, 0.05f).visible(this::isRibbonResponse);
    private final HeaderSetting asd = header("Other").visible(() -> modes.isEnabled(FILL) || modes.isEnabled(OUTLINE)  );;
    public final SliderSetting fillOpacity = slider("Transparency", 0.40f, 0.0f, 1.0f, 0.02f).visible(() -> modes.isEnabled(FILL));;
    public final SliderSetting outlineThickness = slider("Thickness outline", 1.5f, 0.5f, 5.0f, 0.1f).visible(() -> modes.isEnabled(OUTLINE));
    public final CheckBox bothHands = checkbox("Both Hand", true).visible(() -> modes.isEnabled(FILL));

    @Getter
    private final HandShaderRenderer renderer = new HandShaderRenderer();

    public HandShader() {
        super("HandShader", "Пупу ww завоз", Category.RENDER);sub("Cosmetic");
    }

    public int getBaseColor() {
        if (this.themeColor.getValue()) {
            return Theme.getAccentColor();
        }
        return this.color.getValue();
    }

    public int getLeftGlowColor() {
        int fallback = getBaseColor();
        if (!this.itemColor.getValue()) return fallback;

        if (mc.player == null) return fallback;

        boolean isMainRight = mc.player.getMainArm() == HumanoidArm.RIGHT;
        ItemStack leftStack = isMainRight ? mc.player.getItemInHand(InteractionHand.OFF_HAND) : mc.player.getItemInHand(InteractionHand.MAIN_HAND);
        return ItemColorUtil.getItemColor(leftStack, fallback);
    }

    public int getRightGlowColor() {
        int fallback = getBaseColor();
        if (!this.itemColor.getValue()) return fallback;

        if (mc.player == null) return fallback;

        boolean isMainRight = mc.player.getMainArm() == HumanoidArm.RIGHT;
        ItemStack rightStack = isMainRight ? mc.player.getItemInHand(InteractionHand.MAIN_HAND) : mc.player.getItemInHand(InteractionHand.OFF_HAND);
        return ItemColorUtil.getItemColor(rightStack, fallback);
    }

    public boolean hasFill() {
        return this.modes.isEnabled(FILL);
    }

    public boolean hasOutline() {
        return this.modes.isEnabled(OUTLINE);
    }

    public boolean hasGlow() {
        return this.modes.isEnabled(GLOW);
    }

    public boolean hasFlame() {
        return hasGlow() && this.fireTrail.getValue();
    }

    public boolean isEnergyTrail() {
        return hasGlow() && this.trailMode.is("Энергия");
    }

    public boolean isRibbonTrail() {
        return hasGlow() && this.trailMode.is("Ленты");
    }

    public boolean isRibbonResponse() {
        return isRibbonTrail() && (this.ribbonEatingResponse.getValue() || this.ribbonSwingResponse.getValue());
    }

    public boolean hasTrail() {
        return isEnergyTrail() || isRibbonTrail();
    }
    public boolean hasAnyEffect() {
        return hasFill() || hasOutline() || hasGlow();
    }

    public int getTrailMode() {
        return isRibbonTrail() ? 2 : (isEnergyTrail() ? 1 : 0);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.renderer.clearHistory();
    }
}