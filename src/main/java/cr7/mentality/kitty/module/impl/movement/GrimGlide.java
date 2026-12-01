package cr7.mentality.kitty.module.impl.movement;

import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.mixin.accessor.LivingEntityAccessor;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.movement.grimglide.GrimGlideNew;
import cr7.mentality.kitty.module.impl.movement.grimglide.GrimGlideOld;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;


public final class GrimGlide extends Module {
    public static GrimGlide INSTANCE;
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final double SLOW_FALLING_GRAVITY = 0.01;
    private static final double PITCH_FACTOR = 0.04F;
    private static final double PITCH_BOOST_Y = 3.2;
    private static final double LOOK_FACTOR = 0.1;
    private static final double YAW_PUSH = 0.09F;
    public final ChoiceSetting mode = choiceSetting("Режим",
            new GrimGlideNew(),
            new GrimGlideOld()
    );

    public GrimGlide() {
        super("GrimGlide", "Полет тест", Category.MOVEMENT);
        sub("Rage");
        INSTANCE = this;
    }

    @Override
    protected void onEnable() {
        mode.onEnabled();
    }

    @Override
    protected void onDisable() {
        mode.onDisabled();
    }

    @Override
    @EventTarget
    public void onEvent(Event event) {
        if (mc.player == null) return;
        mode.onEvent(event);
    }
    public static Vec3 calculateGlideVelocity(LivingEntity entity) {
        float pitch = entity.getXRot();
        Vec3 velocity = entity.getDeltaMovement();
        Vec3 lookAngle = entity.getLookAngle();
        float pitchRad = pitch * DEG_TO_RAD;

        double lookHorizDist = Math.sqrt(lookAngle.x * lookAngle.x + lookAngle.z * lookAngle.z);
        double horizDist = velocity.horizontalDistance();

        boolean falling = entity.getDeltaMovement().y <= 0.0;
        double gravity = getGravity(entity);

        if (falling && entity.hasEffect(MobEffects.SLOW_FALLING)) {
            gravity = Math.min(gravity, SLOW_FALLING_GRAVITY);
        }

        velocity = applyGlideGravity(velocity, lookAngle, pitchRad, lookHorizDist, gravity);

        if (pitchRad < 0.0F && lookHorizDist > 0.0) {
            double lift = horizDist * -Mth.sin(pitchRad) * PITCH_FACTOR;
            velocity = velocity.add(-lookAngle.x * lift / lookHorizDist, lift * PITCH_BOOST_Y, -lookAngle.z * lift / lookHorizDist);
        }

        if (lookHorizDist > 0.0) {
            velocity = velocity.add(
                    (lookAngle.x / lookHorizDist * horizDist - velocity.x) * LOOK_FACTOR,
                    0.0,
                    (lookAngle.z / lookHorizDist * horizDist - velocity.z) * LOOK_FACTOR
            );
        }

        double yawRad = Math.toRadians(entity.getYRot());
        double sinYaw = -Math.sin(yawRad);
        double cosYaw = Math.cos(yawRad);

        return velocity.multiply(0.99F, 0.98F, 0.99F)
                .add(sinYaw * YAW_PUSH, 0.03F, cosYaw * YAW_PUSH);
    }

    private static Vec3 applyGlideGravity(Vec3 velocity, Vec3 lookAngle, double pitchRad, double lookHorizDist, double gravity) {
        double cosPitchSq = Mth.square(Math.cos(pitchRad));
        velocity = velocity.add(0.0, gravity * (-1.0 + cosPitchSq * 0.75), 0.0);

        if (velocity.y < 0.0 && lookHorizDist > 0.0) {
            double downFactor = velocity.y * -0.1 * cosPitchSq;
            velocity = velocity.add(lookAngle.x * downFactor / lookHorizDist, downFactor, lookAngle.z * downFactor / lookHorizDist);
        }

        return velocity;
    }

    public static double getGravity(LivingEntity entity) {
        try {
            return ((LivingEntityAccessor) entity).mentality$getEffectiveGravity();
        } catch (Throwable ignored) {
            if (entity.getAttributes().hasAttribute(Attributes.GRAVITY)) {
                return entity.getAttributeValue(Attributes.GRAVITY);
            }
            return 0.08;
        }
    }
}