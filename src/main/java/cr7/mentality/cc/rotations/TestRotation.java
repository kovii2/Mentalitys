package cr7.mentality.cc.rotations;

import cr7.mentality.cc.Angle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.cc.AuraRotation;
import cr7.mentality.cc.RotationHandler;

import java.util.concurrent.ThreadLocalRandom;


public final class TestRotation implements AuraRotation {

    private Vec3 currentOffset = Vec3.ZERO;
    private Vec3 targetOffset = Vec3.ZERO;
    private long lastPointSwitch = 0;
    private long nextPointInterval = 500;
    private float microPitchDrift = 0.0f;
    private long lastPitchChange = 0;

    @Override
    public String getName() {
        return "Test";
    }

    @Override
    public void progress(LocalPlayer player, LivingEntity target, Vec3 targetEyePos, boolean attackLikely) {
        if (target == null) return ;

        Vec3 playerEyePos = player.getEyePosition();
        double distance = playerEyePos.distanceTo(targetEyePos);
        long currentTime = System.currentTimeMillis();

        if (currentTime - lastPointSwitch >= nextPointInterval) {
            lastPointSwitch = currentTime;
            nextPointInterval = ThreadLocalRandom.current().nextLong(400, 1100);
            double rx = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.32;
            double ry = (ThreadLocalRandom.current().nextDouble() - 0.6) * 0.35;
            double rz = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.32;
            targetOffset = new Vec3(rx, ry, rz);
        }

        currentOffset = currentOffset.lerp(targetOffset, 0.08);
        Vec3 aimPos = targetEyePos.add(currentOffset);

        float jitterYaw = 0.0f;
        float jitterPitch = 0.0f;

        if (distance > 1.8) {
            float distFactor = (float) Math.min((distance - 1.8) / 3.0, 1.0);
            float time = (float) (currentTime % 100000) * 0.008f;

            float waveY = (float) Math.sin(time * 2.3f) * 0.55f + (float) Math.cos(time * 4.1f) * 0.25f;
            float waveP = (float) Math.cos(time * 1.9f) * 0.35f;
            float noiseY = (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.2f;

            jitterYaw = (waveY + noiseY) * distFactor;
            jitterPitch = waveP * distFactor;
        }

        Vec3 delta = aimPos.subtract(playerEyePos);
        float rawYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F + jitterYaw;
        float rawPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))) + jitterPitch;

        float currentYaw = RotationHandler.isActive() ? RotationHandler.getServerYaw() : player.getYRot();
        float currentPitch = RotationHandler.isActive() ? RotationHandler.getServerPitch() : player.getXRot();

        double distXZ = Math.max(0.001, Math.hypot(target.getX() - playerEyePos.x, target.getZ() - playerEyePos.z));
        float pitchHead = (float) -Math.toDegrees(Math.atan2((target.getY() + target.getBbHeight() * 0.85) - playerEyePos.y, distXZ));
        float pitchFeet = (float) -Math.toDegrees(Math.atan2((target.getY() + target.getBbHeight() * 0.15) - playerEyePos.y, distXZ));

        float minPitch = Math.min(pitchHead, pitchFeet);
        float maxPitch = Math.max(pitchHead, pitchFeet);

        boolean pitchOnTarget = (currentPitch >= minPitch && currentPitch <= maxPitch);

        float targetPitch;
        if (pitchOnTarget) {
            if (currentTime - lastPitchChange > 1400) {
                lastPitchChange = currentTime;
                microPitchDrift = (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.8f;
            }
            targetPitch = currentPitch + (microPitchDrift * 0.015f);
        } else {
            targetPitch = rawPitch;
        }

        float pitchDistMultiplier;
        if (distance <= 0.6) {
            pitchDistMultiplier = 0.015f;
        } else if (distance < 2.5) {
            pitchDistMultiplier = (float) (0.015 + 0.985 * Math.pow((distance - 0.6) / 1.9, 2.0));
        } else {
            pitchDistMultiplier = 1.0f;
        }

        float deltaYaw = Mth.wrapDegrees(rawYaw - currentYaw);
        float absDeltaYaw = Math.abs(deltaYaw);

        float normYaw = Mth.clamp(absDeltaYaw / 100.0f, 0.0f, 1.0f);
        float yawEase = easeOutQuart(normYaw);

        float maxYawSpeed = 75.0f;
        float minYawSpeed = 3.5f;
        float allowedYawSpeed = minYawSpeed + (maxYawSpeed - minYawSpeed) * yawEase;

        float stepYaw = Mth.clamp(deltaYaw * 0.60f, -allowedYawSpeed, allowedYawSpeed);

        float deltaPitch = targetPitch - currentPitch;
        float maxPitchSpeed = 16.0f * pitchDistMultiplier;
        float stepPitch = Mth.clamp(deltaPitch * 0.12f * pitchDistMultiplier, -maxPitchSpeed, maxPitchSpeed);

        RotationHandler.setRotation(new Angle(currentYaw + stepYaw, currentPitch + stepPitch), RotationHandler.Priority.NORMAL, RotationHandler.OWNER_AURA);
    }


    private float easeOutQuart(float x) {
        return (float) (1.0 - Math.pow(1.0 - x, 4));
    }
}