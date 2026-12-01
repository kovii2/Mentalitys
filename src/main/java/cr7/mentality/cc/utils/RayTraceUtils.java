package cr7.mentality.cc.utils;

import com.mojang.datafixers.util.Pair;
import cr7.mentality.cc.Angle;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.kitty.module.impl.combat.crystalaura.RotationData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static cr7.mentality.IMinecraft.mc;


public final class RayTraceUtils {

    private RayTraceUtils() {}


    public static Vec3 getLookVec(float yaw, float pitch) {
        float f = pitch * ((float) Math.PI / 180F);
        float f1 = -yaw * ((float) Math.PI / 180F);
        float cosYaw = Mth.cos(f1);
        float sinYaw = Mth.sin(f1);
        float cosPitch = Mth.cos(f);
        float sinPitch = Mth.sin(f);
        return new Vec3(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
    }
    public static boolean isLookingAtBlock(BlockPos pos, double maxRange, float yaw, float pitch) {
        if (mc.player == null || mc.level == null || pos == null) return false;

        Vec3 eyes = mc.player.getEyePosition();
        Vec3 look = getLookVec(yaw, pitch);
        Vec3 reachVec = eyes.add(look.scale(maxRange));

        BlockHitResult hit = mc.level.clip(new ClipContext(
                eyes, reachVec,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                mc.player
        ));

        if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
            return true;
        }

        AABB box = new AABB(pos);
        return box.clip(eyes, reachVec).isPresent();
    }
    public static Entity getTargetEntity(double distance) {
        if (mc.player == null || mc.level == null) return null;

        if (mc.crosshairPickEntity instanceof Player) {
            if (mc.player.distanceTo(mc.crosshairPickEntity) <= distance) {
                return mc.crosshairPickEntity;
            }
        }

        Vec3 eyePos = mc.player.getEyePosition(1.0f);
        Vec3 lookVec = mc.player.getViewVector(1.0f);
        Vec3 endPos = eyePos.add(lookVec.scale(distance));
        AABB box = mc.player.getBoundingBox().expandTowards(lookVec.scale(distance)).inflate(1.0);

        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                mc.player, eyePos, endPos, box,
                e -> e instanceof Player && !e.isSpectator() && e.isAlive() && e != mc.player,
                distance * distance
        );

        return hit != null ? hit.getEntity() : null;
    }
    public static boolean isLookingAt(Entity target, double maxRange, float yaw, float pitch) {
        if (mc.player == null || target == null) return false;

        Vec3 eyes = mc.player.getEyePosition();
        Vec3 look = getLookVec(yaw, pitch);
        Vec3 reachVec = eyes.add(look.scale(maxRange));
        BlockHitResult blockHit = mc.level.clip(new ClipContext(
                eyes, reachVec,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                mc.player
        ));

        double maxEntityDistSq = maxRange * maxRange;
        if (blockHit.getType() != HitResult.Type.MISS) {
            maxEntityDistSq = eyes.distanceToSqr(blockHit.getLocation());
        }

        AABB box = target.getBoundingBox().inflate(target.getPickRadius() + 0.05);
        Optional<Vec3> hit = box.clip(eyes, reachVec);

        if (hit.isPresent()) {
            return eyes.distanceToSqr(hit.get()) <= maxEntityDistSq;
        }

        return false;
    }
    public static Pair<RotationData, Direction> getBestVisibleFace(BlockPos pos, Player player, boolean walls) {
        Vec3 eyes = player.getEyePosition();
        for (Direction dir : Direction.values()) {
            Vec3 hitVec = getHitVec(pos, dir);
            if (walls || RayTraceUtils.canSeePoint(eyes, hitVec)) {
                return Pair.of(new RotationData(hitVec, eyes), dir);
            }
        }
        return Pair.of(new RotationData(Vec3.atCenterOf(pos), eyes), Direction.UP);
    }
    public static Vec3 getHitVec(BlockPos pos, Direction face) {
        return Vec3.atCenterOf(pos).add(
                face.getStepX() * 0.49,
                face.getStepY() * 0.49,
                face.getStepZ() * 0.49
        );
    }

    public static boolean isEntityBlocking(AABB box) {
        if (mc.level == null) return false;
        List<Entity> entities = mc.level.getEntities((Entity) null, box, e -> e.isAlive() && !e.isSpectator() && !(e instanceof ItemEntity));
        return !entities.isEmpty();
    }
    public static boolean canSeePoint(Vec3 from, Vec3 to) {
        if (mc.level == null) return false;
        HitResult hit = mc.level.clip(new ClipContext(
                from, to,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                mc.player
        ));
        return hit.getType() == HitResult.Type.MISS;
    }
}