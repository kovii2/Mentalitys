package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.world.module.GlowRenderer;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.*;
import cr7.mentality.kitty.sosiski.friend.FriendManager;
import lombok.Getter;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;

public final class GlowESP extends Module {

    public static final String STYLE_DEFAULT = "Default";
    public static final String STYLE_ENERGY = "Energy";

    public static GlowESP INSTANCE;

    public final HeaderSetting visualHeader = header("Visuals");
    public final CheckBox themeColor = checkbox("Color From Theme", false);
    public final ColorSetting color = color("Color", ColorUtil.rgba(255, 60, 110, 255)).visible(() -> !themeColor.getValue());

    public final ColorSetting friendColor = color("Friend Color", ColorUtil.rgba(85, 255, 85, 255));

    public final ModeSetting style = mode("Свечение", STYLE_DEFAULT, STYLE_DEFAULT, STYLE_ENERGY);

    public final CheckBox hideBodyUnderArmor = checkbox("No Body Under Armor", true);

    public final SliderSetting radius = slider("Width", 9.0f, 1.0f, 26.0f, 0.5f);
    public final SliderSetting intensity = slider("Intensity", 1.8f, 0.5f, 5.0f, 0.1f);
    public final SliderSetting alpha = slider("Alpha", 0.95f, 0.1f, 1.0f, 0.05f);
    public final SliderSetting softness = slider("Мягкость", 0.8f, 0.1f, 1.5f, 0.05f);
    public final SliderSetting fill = slider("Заливка", 0.10f, 0.0f, 1.0f, 0.05f);
    public final CheckBox softGlow = checkbox("Мягкое свечение", true);

    public final MultiModeSetting targetin = multiMode("Targets", "Players", "Self", "Monsters", "Items");

    @Getter
    private final GlowRenderer renderer = new GlowRenderer();

    private transient int outlineCount;

    public void noteOutline() {
        this.outlineCount++;
    }

    public boolean hasOutlines() {
        return this.outlineCount > 0;
    }

    public void clearOutlines() {
        this.outlineCount = 0;
    }

    public GlowESP() {
        super("GlowESP", "Шейдерное неоновое свечение вокруг сущностей", Category.RENDER);
        sub("Esp");
        INSTANCE = this;
    }

    public boolean isEnergy() {
        return this.style.is(STYLE_ENERGY);
    }

    public int getColor() {
        return this.themeColor.getValue() ? Theme.getAccentColor() : this.color.getValue();
    }


    public int getColor(Entity entity) {
        if (isFriend(entity)) {
            return this.friendColor.getValue();
        }
        return getColor();
    }

    public boolean isFriend(Entity entity) {
        return entity instanceof Player player && FriendManager.getInstance().isFriend(player);
    }

    public boolean isValidTarget(Entity entity) {
        if (!isState() || entity == null) return false;
        if (entity instanceof LocalPlayer) return targetin.isEnabled("Self");
        if (entity instanceof Player) return targetin.isEnabled("Players");
        if (entity instanceof ItemEntity) return targetin.isEnabled("Items");
        if (entity instanceof Monster) return targetin.isEnabled("Monsters");
        return false;
    }
}
