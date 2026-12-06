package cr7.mentality.cc.rotations;

import cr7.mentality.auxiliary.math.anim.Easings;
import cr7.mentality.cc.Angle;
import cr7.mentality.cc.AuraRotation;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.cc.utils.RayTraceUtils;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

public final class FuntimeRotation implements AuraRotation {

    private enum RotationMode {t1, t2, t3, t4}

    private RotationMode currentMode = RotationMode.t1;
    private float phase = 0.0f;
    private int modeSwitchTicks = 0;

    private float basePitchOffset = 0.0f;
    private float targetPitchOffset = 0.0f;
    private int pitchChangeTimer = 0;

    @Override
    public String getName() {
        return "Funtime";
    }

    @Override
    public void progress(LocalPlayer player, LivingEntity target, Vec3 targetEyePos, boolean attackLikely) {
        if (target == null) return ;

        if (--modeSwitchTicks <= 0) {
            switchRandomMode();
            modeSwitchTicks = ThreadLocalRandom.current().nextInt(15, 35);
        }

        updateDynamicPitchOffset();
        Vec3 baseAimPos = targetEyePos.subtract(0.0, 0.28 + basePitchOffset, 0.0);

        Vec3 delta = baseAimPos.subtract(player.getEyePosition());
        float rawYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
        float rawPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));

        OffsetResult offset = calculateModeOffset(attackLikely);
        rawYaw += offset.yawOffset;
        rawPitch += offset.pitchOffset;

        rawPitch = clampPitchToHitbox(player, target, rawYaw, rawPitch);

        float currentYaw = RotationHandler.isActive() ? RotationHandler.getServerYaw() : player.getYRot();
        float currentPitch = RotationHandler.isActive() ? RotationHandler.getServerPitch() : player.getXRot();

        float deltaYaw = Mth.wrapDegrees(rawYaw - currentYaw);
        float deltaPitch = rawPitch - currentPitch;

        float baseTurnSpeed = (float) ThreadLocalRandom.current().nextDouble(offset.minSpeed, offset.maxSpeed);

        float absDeltaYaw = Math.abs(deltaYaw);
        float normalizedYawDelta = Mth.clamp(absDeltaYaw / 110.0f, 0.0f, 1.0f);

        float backInOutFactor = Easings.BACK_IN_OUT.easef(normalizedYawDelta);

        float yawSpeedMult = Mth.clamp(0.65f + Math.abs(backInOutFactor) * 0.45f, 0.45f, 1.35f);
        float turnSpeedYaw = baseTurnSpeed * yawSpeedMult;

        float yawStepFactor = Mth.clamp(0.75f + (backInOutFactor * 0.14f), 0.60f, 0.96f);

        float stepYaw = Mth.clamp(deltaYaw * yawStepFactor, -turnSpeedYaw, turnSpeedYaw);
        float stepPitch = Mth.clamp(deltaPitch * 0.85f, -baseTurnSpeed, baseTurnSpeed);

        float finalYaw = currentYaw + stepYaw;
        float finalPitch = Mth.clamp(currentPitch + stepPitch, -89.5F, 89.5F);

        RotationHandler.setRotation(new Angle(finalYaw, finalPitch), RotationHandler.OWNER_AURA);
    }

    private void switchRandomMode() {
        RotationMode[] modes = RotationMode.values();
        RotationMode next;
        do {
            next = modes[ThreadLocalRandom.current().nextInt(modes.length)];
        } while (next == currentMode && modes.length > 1);
        this.currentMode = next;
    }

    private OffsetResult calculateModeOffset(boolean attackLikely) {
        float yawOffset = 0.0f;
        float pitchOffset = 0.0f;
        float minSpeed;
        float maxSpeed;

        switch (currentMode) {
            case t1 -> {
                phase += ThreadLocalRandom.current().nextFloat(0.08f, 0.12f);
                if (phase > 1.0f) phase -= 1.0f;

                float eased = Easings.BACK_IN_OUT.easef(phase) * (float) (Math.PI * 2.0);
                float yawScale = (float) ThreadLocalRandom.current().nextDouble(7.0, 10.0);
                float pitchScale = (float) ThreadLocalRandom.current().nextDouble(3.8, 5.2);

                yawOffset = (float) (Math.sin(eased) * yawScale);
                pitchOffset = (float) (Math.sin(eased * 2.0f) * pitchScale);

                minSpeed = 75.0f;
                maxSpeed = 105.0f;
            }
            case t2 -> {
                phase += ThreadLocalRandom.current().nextFloat(0.12f, 0.18f);
                if (phase > 1.0f) phase -= 1.0f;

                float eased = Easings.CIRC_OUT.easef(phase) * (float) (Math.PI * 2.0);
                float radiusYaw = (float) ThreadLocalRandom.current().nextDouble(8.5, 12.0);
                float radiusPitch = (float) ThreadLocalRandom.current().nextDouble(4.5, 6.5);

                yawOffset = (float) (Math.cos(eased) * radiusYaw);
                pitchOffset = (float) (Math.sin(eased) * radiusPitch);

                minSpeed = 95.0f;
                maxSpeed = 130.0f;
            }
            case t3 -> {
                phase += ThreadLocalRandom.current().nextFloat(0.18f, 0.28f);
                if (phase > 1.0f) phase -= 1.0f;

                float snapProgress = Easings.BACK_OUT.easef(phase);
                float snapYawAmp = (float) ThreadLocalRandom.current().nextDouble(5.0, 8.5);
                float snapPitchAmp = (float) ThreadLocalRandom.current().nextDouble(2.8, 4.5);

                float jitterYaw = (float) ThreadLocalRandom.current().nextDouble(-1.0, 1.0);
                float jitterPitch = (float) ThreadLocalRandom.current().nextDouble(-0.7, 0.7);

                yawOffset = (float) (Math.sin(snapProgress * Math.PI) * snapYawAmp) + jitterYaw;
                pitchOffset = (float) (Math.cos(snapProgress * Math.PI * 2.0) * snapPitchAmp) + jitterPitch;

                minSpeed = attackLikely ? 140.0f : 120.0f;
                maxSpeed = attackLikely ? 185.0f : 165.0f;
            }
            case t4 -> {
                phase += ThreadLocalRandom.current().nextFloat(0.05f, 0.08f);
                if (phase > 1.0f) phase -= 1.0f;

                float eased = Easings.QUAD_IN_OUT.easef(phase) * (float) (Math.PI * 2.0);
                float waveYawScale = (float) ThreadLocalRandom.current().nextDouble(9.0, 13.0);
                float wavePitchScale = (float) ThreadLocalRandom.current().nextDouble(2.5, 4.0);

                yawOffset = (float) (Math.sin(eased) * waveYawScale);
                pitchOffset = (float) (Math.cos(eased * 1.5f) * wavePitchScale);

                minSpeed = 50.0f;
                maxSpeed = 80.0f;
            }
            default -> {
                minSpeed = 70.0f;
                maxSpeed = 100.0f;
            }
        }

        return new OffsetResult(yawOffset, pitchOffset, minSpeed, maxSpeed);
    }

    private float clampPitchToHitbox(LocalPlayer player, LivingEntity target, float yaw, float pitch) {
        AABB box = target.getBoundingBox().inflate(0.05);
        Vec3 eyes = player.getEyePosition();

        double distXZ = Math.hypot(target.getX() - eyes.x, target.getZ() - eyes.z);
        if (distXZ < 0.001) distXZ = 0.001;

        float headPitch = (float) -Math.toDegrees(Math.atan2(box.maxY - eyes.y, distXZ));
        float feetPitch = (float) -Math.toDegrees(Math.atan2(box.minY - eyes.y, distXZ));

        float margin = 1.4f;

        if (pitch < headPitch + margin) {
            pitch = headPitch + margin + (float) ThreadLocalRandom.current().nextDouble(0.4, 1.5);
        } else if (pitch > feetPitch - margin) {
            pitch = feetPitch - margin - (float) ThreadLocalRandom.current().nextDouble(0.4, 1.5);
        }

        if (!RayTraceUtils.isLookingAt(target, 4.5, yaw, pitch)) {
            float centerPitch = (headPitch + feetPitch) * 0.5f;
            pitch += (centerPitch - pitch) * 0.45f;
        }

        return pitch;
    }

    private void updateDynamicPitchOffset() {
        if (--pitchChangeTimer <= 0) {
            pitchChangeTimer = ThreadLocalRandom.current().nextInt(10, 25);
            targetPitchOffset = (float) ThreadLocalRandom.current().nextDouble(-0.30, 0.22);
        }
        basePitchOffset += (targetPitchOffset - basePitchOffset) * 0.12f;
    }

    private static class OffsetResult {
        final float yawOffset;
        final float pitchOffset;
        final float minSpeed;
        final float maxSpeed;

        OffsetResult(float yawOffset, float pitchOffset, float minSpeed, float maxSpeed) {
            this.yawOffset = yawOffset;
            this.pitchOffset = pitchOffset;
            this.minSpeed = minSpeed;
            this.maxSpeed = maxSpeed;
        }
    }
}