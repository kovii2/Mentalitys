package cr7.mentality.kitty.module.impl.movement.speed;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.auxiliary.client.clients.Targets;
import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class SpeedMetaHvH extends Choice {

    public final SliderSetting speedDefault = slider("Базовая скорость", 0.50F, 0.1F, 2.0F, 0.01F);
    public final SliderSetting speed1 = slider("Скорость I", 0.60F, 0.1F, 2.0F, 0.01F);
    public final SliderSetting speed2 = slider("Скорость II", 0.70F, 0.1F, 2.0F, 0.01F);
    public final SliderSetting speed3 = slider("Скорость III+", 0.80F, 0.1F, 3.0F, 0.01F);

    public final CheckBox autojump = checkbox("Авто-прыжок", false);
    public final CheckBox customJump = checkbox("Кастомный прыжок", false, autojump::getValue);
    public final SliderSetting jumpMotion = slider("Сила прыжка", 0.42F, 0.0F, 1.0F, 0.01F, () -> autojump.getValue() && customJump.getValue());

    public final CheckBox followTarget = checkbox("Следовать за таргетом", false);
    public final CheckBox overtake = checkbox("Перегон", true, followTarget::getValue);
    public final SliderSetting overtakeLead = slider("Блоков перед таргетом", 1.0F, 0.5F, 3.0F, 0.1F, () -> followTarget.getValue() && overtake.getValue());

    public SpeedMetaHvH() {
        super("MetaHvH");
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof PlayerTickEvent tick && tick.getPhase() == PlayerTickEvent.Phase.PRE) {
            LivingEntity target = Targets.getCurrentTarget();
            boolean hasTarget = this.followTarget.getValue() && target != null && target.isAlive() && !target.isRemoved();

            if (!MoveUtility.isMoving() && !hasTarget) return;

            if (mc.player.onGround() && this.autojump.getValue()) {
                mc.player.jumpFromGround();
                if (this.customJump.getValue()) {
                    mc.player.setDeltaMovement(
                            mc.player.getDeltaMovement().x,
                            this.jumpMotion.getValue(),
                            mc.player.getDeltaMovement().z
                    );
                }
            }

            double currentSpeed = getSpeedByEffect();
            double angle;

            if (hasTarget) {
                Vec3 targetPos = target.position();

                if (this.overtake.getValue()) {
                    Vec3 targetVel = target.getDeltaMovement();
                    Vec3 leadDir;

                    if (Math.hypot(targetVel.x, targetVel.z) > 0.04) {
                        leadDir = new Vec3(targetVel.x, 0.0, targetVel.z).normalize();
                    } else {
                        float targetYaw = target.getYRot();
                        leadDir = new Vec3(-Math.sin(Math.toRadians(targetYaw)), 0.0, Math.cos(Math.toRadians(targetYaw)));
                    }

                    targetPos = targetPos.add(leadDir.scale(this.overtakeLead.getValue()));
                }

                double dx = targetPos.x - mc.player.getX();
                double dz = targetPos.z - mc.player.getZ();
                angle = Math.atan2(-dx, dz);
            } else {
                angle = MoveUtility.getDirection();
            }

            double motionX = -Math.sin(angle) * currentSpeed;
            double motionZ = Math.cos(angle) * currentSpeed;

            mc.player.setDeltaMovement(motionX, mc.player.getDeltaMovement().y, motionZ);
        }
    }

    private double getSpeedByEffect() {
        if (mc.player == null) return this.speedDefault.getValue();
        if (mc.player.hasEffect(MobEffects.SPEED)) {
            int level = mc.player.getEffect(MobEffects.SPEED).getAmplifier() + 1;
            return switch (level) {
                case 1 -> this.speed1.getValue();
                case 2 -> this.speed2.getValue();
                default -> this.speed3.getValue();
            };
        }
        return this.speedDefault.getValue();
    }
}