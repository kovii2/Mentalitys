package cr7.mentality.kitty.module.impl.utility;

import lombok.Getter;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;


@Getter
public final class Optimizer extends Module {
    public static Optimizer INSTANCE;

    private final HeaderSetting tilesHeader = header("Block Entities");
    private final CheckBox blockEntityCull = checkbox("Cull Block Entities", true);
    private final SliderSetting blockEntityDist = slider("Tile Distance", 32.0f, 12.0f, 64.0f, 2.0f)
            .visible(blockEntityCull::getValue);

    private final HeaderSetting entityHeader = header("Entities & Armor");
    private final CheckBox entityCull = checkbox("Distance Entity Cull", true);
    private final SliderSetting entityDistance = slider("Entity Distance", 48.0f, 16.0f, 96.0f, 4.0f)
            .visible(entityCull::getValue);

    private final CheckBox armorLod = checkbox("Hide Far Armor", true);
    private final SliderSetting armorLodDist = slider("Armor Distance", 32.0f, 12.0f, 64.0f, 2.0f)
            .visible(armorLod::getValue);

    private final HeaderSetting miscHeader = header("Particles");
    private final CheckBox particleCull = checkbox("Cull Far Particles", true);
    private final SliderSetting particleDist = slider("Particle Distance", 24.0f, 8.0f, 64.0f, 2.0f)
            .visible(particleCull::getValue);

    public Optimizer() {
        super("Optimizer", "Залупа", Category.UTILITY);sub("Misc");
        INSTANCE = this;
    }

    public static boolean isBlockEntityCullActive() {
        return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.blockEntityCull.getValue();
    }


    public static boolean isArmorLodActive() {
        return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.armorLod.getValue();
    }

    public static boolean isParticleCullActive() {
        return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.particleCull.getValue();
    }
}