package cr7.mentality.cc.utils;

import cr7.mentality.cc.RotationHandler;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static cr7.mentality.IMinecraft.mc;


public final class UBoxPoints {

    public record TargetPoint(Vec3 point, boolean isVisible) {}

    public static TargetPoint getBestPoint(Entity target) {
        if (mc.player == null || target == null) return null;

        Vec3 eyes = mc.player.getEyePosition();
        AABB box = target.getBoundingBox();

        double centerX = box.minX + (box.maxX - box.minX) * 0.5;
        double centerZ = box.minZ + (box.maxZ - box.minZ) * 0.5;
        double height = box.maxY - box.minY;

        Vec3 stableChest = new Vec3(centerX, box.minY + height * 0.65, centerZ);
        if (RayTraceUtils.canSeePoint(eyes, stableChest)) {
            return new TargetPoint(stableChest, true);
        }

        List<Vec3> points = calculatePoints(box);
        float currentYaw = RotationHandler.isActive() ? RotationHandler.getServerYaw() : mc.player.getYRot();
        float currentPitch = RotationHandler.isActive() ? RotationHandler.getServerPitch() : mc.player.getXRot();

        Vec3 bestVisiblePoint = null;
        double minAngleDiff = Double.MAX_VALUE;

        for (Vec3 point : points) {
            if (RayTraceUtils.canSeePoint(eyes, point)) {
                double diff = getAngleDifference(eyes, point, currentYaw, currentPitch);
                if (diff < minAngleDiff) {
                    minAngleDiff = diff;
                    bestVisiblePoint = point;
                }
            }
        }

        if (bestVisiblePoint != null) {
            return new TargetPoint(bestVisiblePoint, true);
        }

        Vec3 wallPoint = closestPoint(box,eyes);
        return new TargetPoint(wallPoint, false);
    }

    public static List<Vec3> calculatePoints(AABB box) {
        List<Vec3> points = new ArrayList<>(20);

        double centerX = box.minX + (box.maxX - box.minX) * 0.5;
        double centerZ = box.minZ + (box.maxZ - box.minZ) * 0.5;
        double height = box.maxY - box.minY;
        double inset = 0.08;

        points.add(new Vec3(centerX, box.maxY - 0.15, centerZ));
        points.add(new Vec3(centerX, box.minY + height * 0.75, centerZ));
        points.add(new Vec3(centerX, box.minY + height * 0.50, centerZ));
        points.add(new Vec3(centerX, box.minY + height * 0.25, centerZ));
        points.add(new Vec3(centerX, box.minY + 0.10, centerZ));

        double footY = box.minY + 0.12;
        double legY = box.minY + 0.25;

        points.add(new Vec3(box.minX + inset, footY, box.minZ + inset));
        points.add(new Vec3(box.maxX - inset, footY, box.minZ + inset));
        points.add(new Vec3(box.minX + inset, footY, box.maxZ - inset));
        points.add(new Vec3(box.maxX - inset, footY, box.maxZ - inset));

        points.add(new Vec3(box.minX + inset, legY, centerZ));
        points.add(new Vec3(box.maxX - inset, legY, centerZ));
        points.add(new Vec3(centerX, legY, box.minZ + inset));
        points.add(new Vec3(centerX, legY, box.maxZ - inset));

        double midY = box.minY + height * 0.55;
        points.add(new Vec3(box.minX + inset, midY, box.minZ + inset));
        points.add(new Vec3(box.maxX - inset, midY, box.minZ + inset));
        points.add(new Vec3(box.minX + inset, midY, box.maxZ - inset));
        points.add(new Vec3(box.maxX - inset, midY, box.maxZ - inset));

        return points;
    }


    public static Vec3 closestPoint(AABB box, Vec3 point) {
        return new Vec3(
                Mth.clamp(point.x, box.minX, box.maxX),
                Mth.clamp(point.y, box.minY, box.maxY),
                Mth.clamp(point.z, box.minZ, box.maxZ)
        );
    }

    public static double distanceToBoxSqr(Vec3 point, AABB box) {
        return point.distanceToSqr(closestPoint(box, point));
    }
    private static double getAngleDifference(Vec3 from, Vec3 to, float yaw, float pitch) {
        double diffX = to.x - from.x;
        double diffY = to.y - from.y;
        double diffZ = to.z - from.z;
        double dist = Math.sqrt(diffX * diffX + diffZ * diffZ);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(diffZ, diffX)) - 90.0F);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(diffY, dist));

        float deltaYaw = Math.abs(Mth.wrapDegrees(targetYaw - yaw));
        float deltaPitch = Math.abs(targetPitch - pitch);

        return Math.hypot(deltaYaw, deltaPitch);
    }
}