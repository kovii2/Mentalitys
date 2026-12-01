package cr7.mentality.auxiliary.builder;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.cc.utils.RayTraceUtils;
import cr7.mentality.cc.utils.UBoxPoints.TargetPoint;


public final class BuilderPoints {

    public static TargetPoint getBestPoint(Player player, LivingEntity target) {
        if (player == null || target == null) return null;

        var profile = RotationBuilderManager.INSTANCE.getActiveProfile();
        Vec3 eye = player.getEyePosition();
        AABB box = target.getBoundingBox();

        boolean inAir = !player.onGround() && !player.isInWater();

        double targetRelY = inAir ? profile.critRelY : profile.groundRelY;
        targetRelY = Mth.clamp((float) targetRelY, 0.35F, 0.80F);

        long time = System.currentTimeMillis();
        double driftX = Math.sin(time * 0.0018) * profile.driftRadius;
        double driftZ = Math.cos(time * 0.0018) * profile.driftRadius;

        Vec3 vel = target.getDeltaMovement();
        double relX = Mth.clamp((float) (profile.relX + (vel.x * profile.leadWeight) + driftX), 0.20F, 0.80F);
        double relZ = Mth.clamp((float) (profile.relZ + (vel.z * profile.leadWeight) + driftZ), 0.20F, 0.80F);

        Vec3 primaryPoint = getAbsolutePoint(box, relX, targetRelY, relZ);

        if (RayTraceUtils.canSeePoint(eye, primaryPoint)) {
            return new TargetPoint(primaryPoint, true);
        }

        if (profile.learnedClusters != null && !profile.learnedClusters.isEmpty()) {
            for (double[] pt : profile.learnedClusters) {
                Vec3 clPoint = getAbsolutePoint(box, pt[0], pt[1], pt[2]);
                if (RayTraceUtils.canSeePoint(eye, clPoint)) {
                    return new TargetPoint(clPoint, true);
                }
            }
        }

        Vec3 centerPoint = box.getCenter();
        return new TargetPoint(centerPoint, RayTraceUtils.canSeePoint(eye, centerPoint));
    }

    private static Vec3 getAbsolutePoint(AABB box, double rx, double ry, double rz) {
        return new Vec3(
                box.minX + (box.maxX - box.minX) * rx,
                box.minY + (box.maxY - box.minY) * ry,
                box.minZ + (box.maxZ - box.minZ) * rz
        );
    }
}