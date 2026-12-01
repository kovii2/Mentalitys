package cr7.mentality.kitty.module.impl.render;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;


public final class EntityTransparency extends Module {

    public static EntityTransparency INSTANCE;

    public final HeaderSetting distHeader = header("Distance");
    public final SliderSetting distance = slider("Fade Distance", 4.0f, 1.0f, 10.0f, 0.5f);
    public final SliderSetting minAlpha = slider("Min Alpha", 0.0f, 0.0f, 0.8f, 0.05f);
    public final HeaderSetting targetsHeader = header("Targets");
    public final MultiModeSetting targetsa = multiMode("Target","Players","Self","Monsters","Animals");
    public EntityTransparency() {
        super("EntityTransparency", "прозрачность близко", Category.RENDER);sub("Esp");
        INSTANCE = this;
    }

    public boolean isValidTarget(Entity entity) {
        if (!isState() || entity == null) return false;
        if (entity instanceof LocalPlayer) return targetsa.isEnabled("Self");
        if (entity instanceof Player) return targetsa.isEnabled("Players");
        if (entity instanceof Monster) return targetsa.isEnabled("Monsters");
        if (entity instanceof Animal) return targetsa.isEnabled("Animals");
        return false;
    }

    public float calculateAlpha(Entity entity) {
        if (mc.gameRenderer == null || mc.gameRenderer.mainCamera() == null) return 1.0F;

        Vec3 cameraPos = mc.gameRenderer.mainCamera().position();
        AABB box = entity.getBoundingBox();

        double dx = Math.max(box.minX - cameraPos.x, Math.max(0.0, cameraPos.x - box.maxX));
        double dy = Math.max(box.minY - cameraPos.y, Math.max(0.0, cameraPos.y - box.maxY));
        double dz = Math.max(box.minZ - cameraPos.z, Math.max(0.0, cameraPos.z - box.maxZ));
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        float maxDist = this.distance.getValue();
        float min = this.minAlpha.getValue();

        if (dist <= 0.05) {
            return min;
        }

        if (dist >= maxDist) {
            return 1.0F;
        }

        float factor = (float) (dist / maxDist);
        return min + factor * (1.0F - min);
    }
}