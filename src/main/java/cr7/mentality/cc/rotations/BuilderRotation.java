package cr7.mentality.cc.rotations;

import cr7.mentality.cc.Angle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.cc.AuraRotation;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.auxiliary.builder.RotationBuilderManager;

import java.util.concurrent.ThreadLocalRandom;

import static cr7.mentality.IMinecraft.mc;


public final class BuilderRotation implements AuraRotation {

    private float currentYawVel = 0.0F;
    private float currentPitchVel = 0.0F;

    private float handTremorYaw = 0.0F;
    private float handTremorPitch = 0.0F;

    @Override
    public String getName() {
        return "Builder";
    }

    @Override
    public void progress(LocalPlayer player, LivingEntity target, Vec3 targetAimPos, boolean attackLikely) {
        if (target == null || player == null || targetAimPos == null) {
            currentYawVel = 0.0F;
            currentPitchVel = 0.0F;
            handTremorYaw = 0.0F;
            handTremorPitch = 0.0F;
            return ;
        }

        var profile = RotationBuilderManager.INSTANCE.getActiveProfile();
        Vec3 eyes = player.getEyePosition();
        Vec3 delta = targetAimPos.subtract(eyes);

        float rawYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
        float rawPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));

        double dist = eyes.distanceTo(targetAimPos);

        float pitchCorrection = profile.pitchBias + (float) ((dist - 3.0) * profile.pitchDistWeight);
        rawPitch = Mth.clamp(rawPitch + pitchCorrection, -89.5F, 89.5F);

        float currentYaw = RotationHandler.isActive() ? RotationHandler.getServerYaw() : player.getYRot();
        float currentPitch = RotationHandler.isActive() ? RotationHandler.getServerPitch() : player.getXRot();

        float deltaYaw = Mth.wrapDegrees(rawYaw - currentYaw);
        float deltaPitch = rawPitch - currentPitch;
        float totalError = (float) Math.hypot(deltaYaw, deltaPitch);

        AABB box = target.getBoundingBox();

        boolean inAir = !player.onGround() && !player.isInWater();
        float verticalSpan = (float) Math.toDegrees(Math.atan2(box.getYsize() * 0.55, dist));
        boolean pitchOnTarget = Math.abs(deltaPitch) < verticalSpan;

        if (inAir) {
            if (pitchOnTarget) {
                deltaPitch *= (1.0F - profile.airPitchLockStrength);
                currentPitchVel *= 0.1F;
            } else {
                deltaPitch *= 0.35F;
            }
        } else if (dist < 2.0 && pitchOnTarget) {
            deltaPitch *= 0.15F;
            currentPitchVel *= 0.2F;
        }

        float baseSpeed;
        if (totalError < 3.0F) {
            baseSpeed = profile.microSpeed;
        } else if (totalError < 15.0F) {
            float t = (totalError - 3.0F) / 12.0F;
            baseSpeed = Mth.lerp(t, profile.microSpeed, profile.trackingSpeed);
        } else if (totalError < 45.0F) {
            float t = (totalError - 15.0F) / 30.0F;
            baseSpeed = Mth.lerp(t, profile.trackingSpeed, profile.flickSpeed);
        } else {
            float t = Math.min(1.0F, (totalError - 45.0F) / 45.0F);
            baseSpeed = Mth.lerp(t, profile.flickSpeed, profile.snapSpeed);
        }

        if (attackLikely) {
            baseSpeed *= profile.preAttackSpeedMod;
            deltaPitch *= profile.preAttackPitchLock;
        }

        float speedYaw = baseSpeed;
        float speedPitch = baseSpeed * profile.pitchSpeedRatio;

        float targetVelYaw = Mth.clamp(deltaYaw, -speedYaw, speedYaw);
        float targetVelPitch = Mth.clamp(deltaPitch, -speedPitch, speedPitch);

        if (Math.signum(deltaYaw) != Math.signum(currentYawVel)) currentYawVel *= 0.18F;
        if (Math.signum(deltaPitch) != Math.signum(currentPitchVel)) currentPitchVel *= 0.18F;

        float inertiaYaw = Mth.clamp(profile.inertiaFactor, 0.08F, 0.40F);
        float inertiaPitch = Mth.clamp(profile.inertiaFactor * 1.6F, 0.15F, 0.55F);

        currentYawVel += (targetVelYaw - currentYawVel) * (1.0F - inertiaYaw);
        currentPitchVel += (targetVelPitch - currentPitchVel) * (1.0F - inertiaPitch);

        if (Math.abs(currentYawVel) > Math.abs(deltaYaw)) currentYawVel = deltaYaw;
        if (Math.abs(currentPitchVel) > Math.abs(deltaPitch)) currentPitchVel = deltaPitch;

        float tremorYaw = 0.0F;
        float tremorPitch = 0.0F;

        if (totalError > 0.4F && profile.jitterIntensity > 0.01F) {
            long time = System.currentTimeMillis();
            float baseJitter = profile.jitterIntensity;

            if (attackLikely && profile.clickVibration > 0.01F) {
                float clickImpulse = (float) ThreadLocalRandom.current().nextGaussian() * profile.clickVibration;
                tremorYaw += clickImpulse;
                tremorPitch += clickImpulse * 0.4F;
            }

            float wave1 = (float) Math.sin(time * 0.0095) * baseJitter;
            float wave2 = (float) Math.cos(time * 0.0062) * (baseJitter * 0.5F);
            handTremorYaw += ((wave1 + wave2) - handTremorYaw) * 0.35F;

            if (!inAir && dist > 1.8) {
                float waveP = (float) Math.sin(time * 0.0078) * (baseJitter * 0.35F);
                handTremorPitch += (waveP - handTremorPitch) * 0.35F;
            } else {
                handTremorPitch *= 0.2F;
            }

            tremorYaw += handTremorYaw;
            tremorPitch += handTremorPitch;
        }

        float nextYaw = currentYaw + currentYawVel + tremorYaw;
        float nextPitch = Mth.clamp(currentPitch + currentPitchVel + tremorPitch, -89.5F, 89.5F);

        double sens = mc.options.sensitivity().get() * 0.6D + 0.2D;
        double gcd = sens * sens * sens * 1.2D;
        if (gcd >= 1.0E-4D) {
            float fYaw = nextYaw - currentYaw;
            float fPitch = nextPitch - currentPitch;
            fYaw = (float) (Math.round(fYaw / gcd) * gcd);
            fPitch = (float) (Math.round(fPitch / gcd) * gcd);
            nextYaw = currentYaw + fYaw;
            nextPitch = currentPitch + fPitch;
        }
        RotationHandler.setRotation(new Angle(nextYaw, nextPitch), RotationHandler.Priority.NORMAL, RotationHandler.OWNER_AURA);
    }
}