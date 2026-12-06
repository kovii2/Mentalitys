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
    public static boolean canSeeHitVec(Vec3 hitVec, BlockPos pos) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 dir = eye.subtract(hitVec).normalize().scale(0.01);
        Vec3 testVec = hitVec.add(dir);
        BlockHitResult ray = mc.level.clip(new ClipContext(eye, testVec, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return ray.getType() == BlockHitResult.Type.MISS || ray.getBlockPos().equals(pos);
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

    public static Vec3 getHitVec(BlockPos pos, Direction face) {
        return Vec3.atCenterOf(pos).add(
                face.getStepX() * 0.49,
                face.getStepY() * 0.49,
                face.getStepZ() * 0.49
        );
    }
    public static boolean isLookingAt(Entity target, double maxRange, float yaw, float pitch) {
        if (mc.player == null || mc.level == null || target == null) return false;
        Vec3 eyes = mc.player.getEyePosition();
        AABB box = target.getBoundingBox();
        if (box.contains(eyes)) return true;
        Vec3 look = getLookVec(yaw, pitch);
        Vec3 reachVec = eyes.add(look.scale(maxRange + 2.0D));
        AABB pickBox = box.inflate(target.getPickRadius() + 0.03D);
        Optional<Vec3> hit = pickBox.clip(eyes, reachVec);
        if (hit.isEmpty()) return false;
        Vec3 hitVec = hit.get();
        BlockHitResult blockHit = mc.level.clip(new ClipContext(eyes, hitVec, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        if (blockHit.getType() == HitResult.Type.MISS) return true;
        return blockHit.getLocation().distanceToSqr(eyes) >= eyes.distanceToSqr(hitVec) - 0.01D;
    }

    public static boolean isEntityBlocking(AABB box) {
        if (mc.level == null) return false;
        List<Entity> entities = mc.level.getEntities((Entity) null, box, e -> e.isAlive() && !e.isSpectator() && !(e instanceof ItemEntity));
        return !entities.isEmpty();
    }
    public static boolean canSeePoint(Vec3 from, Vec3 to) {
        if (mc.level == null) return false;
        HitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS;
    }
}