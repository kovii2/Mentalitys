package cr7.mentality.cc.rotations;

import cr7.mentality.cc.Angle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.cc.AuraRotation;
import cr7.mentality.cc.RotationHandler;


public final class LinearRotation implements AuraRotation {
    @Override
    public String getName() {
        return "Linear";
    }

    @Override
    public void progress(LocalPlayer player, LivingEntity target, Vec3 targetEyePos, boolean attackLikely) {
        if (target == null) return;
        Vec3 delta = targetEyePos.subtract(player.getEyePosition());
        float rawYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
        float rawPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));

        float currentYaw = RotationHandler.isActive() ? RotationHandler.getServerYaw() : player.getYRot();
        float currentPitch = RotationHandler.isActive() ? RotationHandler.getServerPitch() : player.getXRot();

        float deltaYaw = Mth.wrapDegrees(rawYaw - currentYaw);
        float deltaPitch = rawPitch - currentPitch;

        float speed =360;
        float stepYaw = Mth.clamp(deltaYaw, -speed, speed);
        float stepPitch = Mth.clamp(deltaPitch, -speed, speed);
        RotationHandler.setRotation(new Angle(currentYaw + stepYaw, currentPitch + stepPitch), RotationHandler.Priority.NORMAL, RotationHandler.OWNER_AURA);
    }
}