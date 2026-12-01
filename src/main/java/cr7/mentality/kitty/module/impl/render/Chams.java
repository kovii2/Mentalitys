package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.kitty.module.settings.impl.*;
import lombok.Getter;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.world.module.ChamsRenderer;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.*;


public final class Chams extends Module {

    public static final String MODE_PLASMA = "Plasma";
    public static final String MODE_NEBULA = "Nebula";

    public static Chams INSTANCE;

    public final ModeSetting mode = mode("Shader", MODE_PLASMA, MODE_PLASMA, MODE_NEBULA);

    public final CheckBox throughWalls = checkbox("Through Walls", true);

    public final HeaderSetting cubesHeader = header("Pixel Cubes");
    public final CheckBox cubes = checkbox("Pixel Cubes", true);
    public final SliderSetting cubeSize = slider("Cube Size", 4.0f, 2.0f, 8.0f, 1.0f).visible(cubes::getValue);
    public final SliderSetting cubeGap = slider("Cube Gap", 1.0f, 0.5f, 2.0f, 0.5f).visible(cubes::getValue);

    public final HeaderSetting armorHeader = header("Armor");
    public final CheckBox showArmor = checkbox("Show Armor", true);
    public final SliderSetting armorAlpha = slider("Armor Alpha", 0.7f, 0.1f, 1.0f, 0.05f).visible(showArmor::getValue);
    public final HeaderSetting visualHeader = header("Visuals");
    public final CheckBox themeColor = checkbox("Color From Theme", true);
    public final ColorSetting color1 = color("Color", ColorUtil.rgba(0, 200, 255, 255)).visible(() -> !themeColor.getValue());

    public final SliderSetting speed = slider("Speed", 1.2f, 0.1f, 5.0f, 0.1f);
    public final SliderSetting intensity = slider("Intensity", 1.5f, 0.2f, 4.0f, 0.1f);
    public final SliderSetting alpha = slider("Alpha", 0.85f, 0.1f, 1.0f, 0.05f);
    public final MultiModeSetting targetin = multiMode("Targets","Players","Self","Monsters");

    @Getter
    private final ChamsRenderer renderer = new ChamsRenderer();

    public Chams() {
        super("Chams", "Чипсики", Category.RENDER);sub("Esp");
        INSTANCE = this;
    }

    public int getColor() {
        return this.themeColor.getValue() ? Theme.getAccentColor() : this.color1.getValue();
    }

    public boolean isValidTarget(Entity entity) {
        if (!isState() || entity == null) return false;
        if (entity instanceof LocalPlayer) return targetin.isEnabled("Self");
        if (entity instanceof Player) return targetin.isEnabled("Players");
        if (entity instanceof Monster) return targetin.isEnabled("Monsters");
        return false;
    }
}