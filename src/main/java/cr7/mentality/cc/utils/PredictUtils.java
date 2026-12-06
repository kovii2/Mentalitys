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

    public static Vec3 predictElytra(Vec3 velocity, Vec3 look, float pitch, double gravity, boolean slowFalling) {
        float pitchRadians = pitch * (float) (Math.PI / 180.0);
        double lookHorizontal = Math.sqrt(look.x * look.x + look.z * look.z);
        double horizontalSpeed = velocity.horizontalDistance();
        double lift = Math.cos(pitchRadians);
        lift = lift * lift * Math.min(1.0D, look.length() / 0.4D);

        if (velocity.y <= 0.0D && slowFalling) {
            gravity = Math.min(gravity, 0.01D);
        }

        Vec3 result = velocity.add(0.0D, gravity * (-1.0D + lift * 0.75D), 0.0D);
        if (result.y < 0.0D && lookHorizontal > 0.0D) {
            double convert = result.y * -0.1D * lift;
            result = result.add(look.x * convert / lookHorizontal, convert, look.z * convert / lookHorizontal);
        }

        if (pitchRadians < 0.0F && lookHorizontal > 0.0D) {
            double convert = horizontalSpeed * -Mth.sin(pitchRadians) * 0.04D;
            result = result.add(-look.x * convert / lookHorizontal, convert * 3.2D, -look.z * convert / lookHorizontal);
        }

        if (lookHorizontal > 0.0D) {
            result = result.add(
                    (look.x / lookHorizontal * horizontalSpeed - result.x) * 0.1D,
                    0.0D,
                    (look.z / lookHorizontal * horizontalSpeed - result.z) * 0.1D
            );
        }

        return result.multiply(0.99F, 0.98F, 0.99F);
    }
}