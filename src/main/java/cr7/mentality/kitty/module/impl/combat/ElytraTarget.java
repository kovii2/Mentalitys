package cr7.mentality.kitty.module.impl.combat;

import cr7.mentality.cc.Angle;
import cr7.mentality.cc.utils.PredictUtils;
import cr7.mentality.cc.utils.UBoxPoints;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import lombok.Getter;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

@Getter
public class ElytraTarget extends Module {
    public static ElytraTarget INSTANCE;

    private static final double CLOSE_DISTANCE = 2.0D;
    private static final int SUCTION_HORIZON = 4;

    private static final float[] SUCTION_YAW_OFFSETS = new float[]{
            -180.0F, -120.0F, -90.0F, -70.0F, -55.0F, -40.0F, -28.0F, -18.0F, -10.0F, -5.0F,
            0.0F, 5.0F, 10.0F, 18.0F, 28.0F, 40.0F, 55.0F, 70.0F, 90.0F, 120.0F
    };
    private static final float[] SUCTION_PITCH_OFFSETS = new float[]{
            -60.0F, -45.0F, -32.0F, -22.0F, -14.0F, -8.0F, -4.0F, 0.0F, 4.0F, 8.0F, 14.0F, 22.0F, 32.0F, 45.0F, 60.0F
    };

    public ElytraTarget() {
        super("ElytraTarget", "Предикт на эликах виу виу пиу пиу", Category.MOVEMENT);
        INSTANCE = this;sub("Basic");
    }

    public boolean isCloseHit(LivingEntity target) {
        if (!isEnabled() || target == null || player() == null) return false;
        if (!player().isFallFlying() || !target.isFallFlying()) return false;
        return player().getEyePosition().distanceTo(PredictUtils.predict(target)) <= CLOSE_DISTANCE;
    }


    public Vec3 aimPoint(LivingEntity target) {
        if (target == null || player() == null) return Vec3.ZERO;

        Vec3 predicted = PredictUtils.predict(target);
        if (!isCloseHit(target)) return predicted;

        Vec3 eye = player().getEyePosition();
        Angle direct = Angle.fromVec(eye, predicted);
        Angle suction = suctionAngle(target, direct);
        double distance = Math.max(1.0D, eye.distanceTo(predicted));
        return eye.add(suction.toVector().scale(distance));
    }

    public Angle suctionAngle(LivingEntity target, Angle direct) {
        if (target == null || player() == null || direct == null) return direct;

        Vec3 initialVelocity = player().getDeltaMovement();
        double gravity = player().getGravity();
        boolean slowFalling = player().hasEffect(MobEffects.SLOW_FALLING);
        double eyeHeight = player().getEyeHeight(player().getPose());
        Vec3 initialPosition = player().position();
        Vec3 predicted = PredictUtils.predict(target);
        AABB predictedBox = target.getBoundingBox().move(predicted.subtract(target.position()));
        Vec3 targetVelocity = target.getDeltaMovement();

        float currentYaw = player().getYRot();
        float currentPitch = player().getXRot();

        Angle best = null;
        double bestScore = Double.MAX_VALUE;

        for (float yawOffset : SUCTION_YAW_OFFSETS) {
            float yaw = direct.getYaw() + yawOffset;

            for (float pitchOffset : SUCTION_PITCH_OFFSETS) {
                float pitch = Mth.clamp(direct.getPitch() + pitchOffset, -80.0F, 80.0F);
                Vec3 look = player().calculateViewVector(pitch, yaw);
                Vec3 velocity = initialVelocity;
                Vec3 position = initialPosition;

                for (int tick = 0; tick < SUCTION_HORIZON; tick++) {
                    velocity = PredictUtils.predictElytra(velocity, look, pitch, gravity, slowFalling);
                    position = position.add(velocity);
                }

                Vec3 predictedEye = position.add(0.0D, eyeHeight, 0.0D);
                double boxDistanceSqr = UBoxPoints.distanceToBoxSqr(predictedEye, predictedBox);
                double velocityDifferenceSqr = velocity.subtract(targetVelocity).lengthSqr();
                double velocityWeight = boxDistanceSqr <= 4.0D ? 0.65D : 0.08D;
                double turnCost = (Math.abs(Mth.wrapDegrees(yaw - currentYaw)) / 180.0D
                        + Math.abs(pitch - currentPitch) / 90.0D) * 1.0E-4D;
                double score = boxDistanceSqr + velocityDifferenceSqr * velocityWeight + turnCost;

                if (score < bestScore) {
                    bestScore = score;
                    best = new Angle(yaw, pitch);
                }
            }
        }

        return best != null ? best : direct;
    }



}
