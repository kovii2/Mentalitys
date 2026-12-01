package cr7.mentality.cc.utils;

import cr7.mentality.kitty.module.impl.combat.AuraModule;
import cr7.mentality.kitty.module.impl.combat.ElytraTarget;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;

import static cr7.mentality.IMinecraft.mc;

public class PredictUtils {

    public static boolean isElytraActive(LivingEntity target) {
        AuraModule aura = AuraModule.INSTANCE;
        return aura != null
                && aura.isEnabled()
                && ElytraTarget.INSTANCE != null
                && ElytraTarget.INSTANCE.isEnabled()
                && mc.player != null
                && mc.level != null
                && target instanceof Player
                && target != mc.player
                && target.level() == mc.level
                && target.isAlive()
                && !target.isRemoved()
                && mc.player.isFallFlying()
                && target.isFallFlying();
    }

    public static Vec3 predict(LivingEntity target) {
        if (target == null || mc.player == null || mc.level == null) {
            return Vec3.ZERO;
        }

        if (!(target instanceof Player)) {
            return target.position();
        }

        Vec3 oldPos = new Vec3(target.xOld, target.yOld, target.zOld);
        Vec3 curPos = target.position();

        if (curPos.subtract(oldPos).scale(20.0).length() < 15.0) {
            return target.position();
        }

        Vec3 movement = curPos.subtract(oldPos);
        Vec3 lookAngle = target.calculateViewVector(target.getXRot(), target.getYRot());

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof FireworkRocketEntity rocket) {
                boolean ownerMatch = rocket.getOwner() != null && rocket.getOwner().getScoreboardName().equals(target.getScoreboardName());
                boolean attachedMatch = rocket.attachedToEntity != null && rocket.attachedToEntity.getScoreboardName().equals(target.getScoreboardName());

                if (ownerMatch || attachedMatch) {
                    float mult = 1.5F;
                    if (Math.abs(movement.x) > mult) mult = Math.abs((float) movement.x);
                    if (Math.abs(movement.y) > mult) mult = Math.abs((float) movement.y);
                    if (Math.abs(movement.z) > mult) mult = Math.abs((float) movement.z);

                    return curPos.add(
                            lookAngle.x * 0.1 + lookAngle.x * 0.85F * 0.5,
                            lookAngle.y * 0.1 + lookAngle.y * 0.85F * 0.5,
                            lookAngle.z * 0.1 + lookAngle.z * 0.85F * 0.5
                    );
                }
            }
        }

        float leanAngle = target.getXRot() * (float) (Math.PI / 180.0);
        double lookHorLength = Math.sqrt(lookAngle.x * lookAngle.x + lookAngle.z * lookAngle.z);
        double moveHorLength = movement.horizontalDistance();
        double gravity = 0.08;
        double liftForce = Mth.square(Math.cos(leanAngle));

        movement = movement.add(0.0, gravity * (-1.0 + liftForce * 0.75), 0.0);

        if (movement.y < 0.0 && lookHorLength > 0.0) {
            double convert = movement.y * -0.1 * liftForce;
            movement = movement.add(lookAngle.x * convert / lookHorLength, convert, lookAngle.z * convert / lookHorLength);
        }

        if (leanAngle < 0.0F && lookHorLength > 0.0) {
            double convert = moveHorLength * -Mth.sin(leanAngle) * 0.04;
            movement = movement.add(-lookAngle.x * convert / lookHorLength, convert * 3.2, -lookAngle.z * convert / lookHorLength);
        }

        if (lookHorLength > 0.0) {
            movement = movement.add(
                    (lookAngle.x / lookHorLength * moveHorLength - movement.x) * 0.1,
                    0.0,
                    (lookAngle.z / lookHorLength * moveHorLength - movement.z) * 0.1
            );
        }

        return curPos.add(movement.multiply(0.99F, 0.98F, 0.99F));
    }
    public static Vec3 realPredict(LivingEntity entity) {
        if (mc.player == null) return entity.position();
        Vec3 predict = predictElytra(entity, 0);
        float minusTicks = Mth.clamp((float) mc.player.getEyePosition().distanceTo(predict) / 100.0F, 0.0F, 12.0F);
        return predictElytra(entity, minusTicks);
    }
    public static Vec3 predictElytra(LivingEntity entity, float minusTicks) {
        if (!(entity instanceof Player player) || mc.player == null) return entity.position();

        Vec3 basePos = new Vec3(
                Mth.lerp(1.0F, player.xo, player.getX()),
                Mth.lerp(1.0F, player.yo, player.getY()),
                Mth.lerp(1.0F, player.zo, player.getZ())
        );

        Vec3 velocity = new Vec3(
                player.getX() - player.xo,
                player.getY() - player.yo,
                player.getZ() - player.zo
        );

        float ticks = (float) (mc.player.getEyePosition().distanceTo(entity.getBoundingBox().getCenter()) * minusTicks) + 3.0F;


        float deltaYaw = Mth.wrapDegrees(player.getYRot() - player.yRotO);
        float deltaPitch = Mth.wrapDegrees(player.getXRot() - player.xRotO);

        Vec3 predictedPos = basePos;
        int intTicks = (int) ticks;
        float frac = ticks - intTicks;

        for (int i = 0; i < intTicks; i++) {
            double speed = velocity.length();
            if (speed > 0.001) {
                double velYaw = Math.atan2(-velocity.x, velocity.z);
                double velPitch = -Math.atan2(velocity.y, Math.hypot(velocity.x, velocity.z));

                velYaw += Math.toRadians(deltaYaw);
                velPitch += Math.toRadians(deltaPitch);

                velPitch = Mth.clamp(velPitch, -Math.PI / 2.0, Math.PI / 2.0);

                velocity = new Vec3(
                        -Math.sin(velYaw) * Math.cos(velPitch) * speed,
                        -Math.sin(velPitch) * speed,
                        Math.cos(velYaw) * Math.cos(velPitch) * speed
                );
            }
            predictedPos = predictedPos.add(velocity);
        }

        if (frac > 0) {
            double speed = velocity.length();
            if (speed > 0.001) {
                double velYaw = Math.atan2(-velocity.x, velocity.z);
                double velPitch = -Math.atan2(velocity.y, Math.hypot(velocity.x, velocity.z));

                velYaw += Math.toRadians(deltaYaw * frac);
                velPitch += Math.toRadians(deltaPitch * frac);

                velPitch = Mth.clamp(velPitch, -Math.PI / 2.0, Math.PI / 2.0);

                velocity = new Vec3(
                        -Math.sin(velYaw) * Math.cos(velPitch) * speed,
                        -Math.sin(velPitch) * speed,
                        Math.cos(velYaw) * Math.cos(velPitch) * speed
                );
            }
            predictedPos = predictedPos.add(velocity.scale(frac));
        }

        return predictedPos;
    }

}