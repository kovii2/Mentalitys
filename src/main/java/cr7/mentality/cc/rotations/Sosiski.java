package cr7.mentality.cc.rotations;

import cr7.mentality.cc.Angle;
import cr7.mentality.cc.AuraRotation;
import cr7.mentality.cc.RotationHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

public final class Sosiski implements AuraRotation {
    private Vec3 currentOffset = new Vec3(0.0, -0.25, 0.0);
    private int lastTargetId = -1;
    private boolean lastAttackState = false;
    private float yawVelocity = 0.0f;
    private float pitchVelocity = 0.0f;

    @Override
    public String getName() {return "Sosiski";}

    @Override
    public void progress(LocalPlayer player, LivingEntity target, Vec3 targetEyePos, boolean attackLikely) {
        if (target == null) {
            lastTargetId = -1;
            yawVelocity = 0.0f;
            pitchVelocity = 0.0f;
            return;}
        if (target.getId() != lastTargetId) {
            lastTargetId = target.getId();
            currentOffset = new Vec3(0.0, -0.25, 0.0);}
        if (attackLikely && !lastAttackState) {
            double offsetX = ThreadLocalRandom.current().nextDouble(-0.30, 0.30);
            double offsetY = ThreadLocalRandom.current().nextDouble(-0.65, 0.10);
            double offsetZ = ThreadLocalRandom.current().nextDouble(-0.30, 0.30);
            currentOffset = new Vec3(offsetX, offsetY, offsetZ);}
        lastAttackState = attackLikely;
        Vec3 aimPos = targetEyePos.add(currentOffset);
        Vec3 delta = aimPos.subtract(player.getEyePosition());
        float rawYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
        float rawPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));
        float currentYaw = RotationHandler.isActive() ? RotationHandler.getServerYaw() : player.getYRot();
        float currentPitch = RotationHandler.isActive() ? RotationHandler.getServerPitch() : player.getXRot();
        float deltaYaw = Mth.wrapDegrees(rawYaw - currentYaw);
        float deltaPitch = rawPitch - currentPitch;
        float angleDistance = (float) Math.hypot(deltaYaw, deltaPitch);
        float distanceFactor = Mth.clamp(angleDistance / 35.0f, 0.0f, 1.0f);
        float targetYawSpeed = deltaYaw * 0.65f;
        float targetPitchSpeed = deltaPitch * 0.65f;
        float maxAccelYaw = Mth.lerp(distanceFactor, 1.8f, 16.0f);
        float maxAccelPitch = Mth.lerp(distanceFactor, 1.4f, 12.0f);
        yawVelocity += Mth.clamp(targetYawSpeed - yawVelocity, -maxAccelYaw, maxAccelYaw);
        pitchVelocity += Mth.clamp(targetPitchSpeed - pitchVelocity, -maxAccelPitch, maxAccelPitch);
        float maxAllowedSpeed = Mth.lerp(distanceFactor, 16.0f, 75.0f);
        yawVelocity = Mth.clamp(yawVelocity, -maxAllowedSpeed, maxAllowedSpeed);
        pitchVelocity = Mth.clamp(pitchVelocity, -maxAllowedSpeed, maxAllowedSpeed);
        float shakeMultiplier = attackLikely ? 1.4f : 1.0f;
        float noiseYaw = (float) ThreadLocalRandom.current().nextDouble(-1.45, 1.45) * shakeMultiplier;
        float noisePitch = (float) ThreadLocalRandom.current().nextDouble(-1.05, 1.05) * shakeMultiplier;
        float microJitterYaw = (ThreadLocalRandom.current().nextBoolean() ? 0.35f : -0.35f);
        float microJitterPitch = (ThreadLocalRandom.current().nextBoolean() ? 0.25f : -0.25f);
        float stepYaw = yawVelocity + noiseYaw + microJitterYaw;
        float stepPitch = pitchVelocity + noisePitch + microJitterPitch;
        yawVelocity *= 0.82f;
        pitchVelocity *= 0.82f;
        float finalYaw = currentYaw + stepYaw;
        float finalPitch = Mth.clamp(currentPitch + stepPitch, -90.0F, 90.0F);
        RotationHandler.setRotation(new Angle(finalYaw, finalPitch), RotationHandler.OWNER_AURA);
    }
}