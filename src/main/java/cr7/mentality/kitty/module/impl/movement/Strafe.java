package cr7.mentality.kitty.module.impl.movement;

import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.auxiliary.client.clients.Targets;
import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;


public final class Strafe extends Module {

    public static Strafe INSTANCE;

    public final ModeSetting mode = mode("Режим", "Default", "Default", "AirOnly");
    public final SliderSetting speedBoost = slider("Скорость", 1.0F, 0.8F, 1.4F, 0.05F);

    private final HeaderSetting overtakeHeader = header("Перегон");
    public final CheckBox overtake = checkbox("Перегон", true);
    public final SliderSetting overtakeLead = slider("Блоков перед таргетом", 1.0F, 0.5F, 2.5F, 0.1F).visible(overtake::getValue);
    public final SliderSetting overtakeDistance = slider("Дистанция захвата", 6.0F, 2.5F, 10.0F, 0.5F).visible(overtake::getValue);

    private final HeaderSetting potionsHeader = header("Зелья скорости");
    public final CheckBox customPotions = checkbox("Кастомные зелья", true);
    public final SliderSetting speed1 = slider("Скорость I", 1.20F, 1.0F, 2.0F, 0.05F).visible(customPotions::getValue);
    public final SliderSetting speed2 = slider("Скорость II", 1.40F, 1.0F, 2.5F, 0.05F).visible(customPotions::getValue);
    public final SliderSetting speed3 = slider("Скорость III", 1.70F, 1.0F, 3.0F, 0.05F).visible(customPotions::getValue);

    private boolean isOvertaking = false;

    public Strafe() {
        super("Strafe", "Контроль движения в воздухе и перегон таргета", Category.MOVEMENT);
        sub("Rage");
        INSTANCE = this;
    }

    @Override
    protected void onDisable() {
        this.isOvertaking = false;
    }

    @EventTarget
    public void onInput(PlayerInputEvent event) {
        if (mc.player == null || mc.level == null) return;

        this.isOvertaking = false;

        if (this.overtake.getValue()) {
            LivingEntity target = Targets.getCurrentTarget();

            if (target != null && target.isAlive() && !target.isRemoved() && mc.player.distanceTo(target) <= this.overtakeDistance.getValue()) {
                Vec3 targetVel = target.getDeltaMovement();
                Vec3 leadDir;

                if (Math.hypot(targetVel.x, targetVel.z) > 0.04) {
                    leadDir = new Vec3(targetVel.x, 0.0, targetVel.z).normalize();
                } else {
                    float targetYaw = target.getYRot();
                    leadDir = new Vec3(-Math.sin(Math.toRadians(targetYaw)), 0.0, Math.cos(Math.toRadians(targetYaw)));
                }

                Vec3 overtakePoint = target.position().add(leadDir.scale(this.overtakeLead.getValue()));

                double dx = overtakePoint.x - mc.player.getX();
                double dz = overtakePoint.z - mc.player.getZ();

                float moveYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                float diff = Mth.wrapDegrees(moveYaw - mc.player.getYRot());

                boolean f = diff >= -67.5F && diff <= 67.5F;
                boolean b = diff >= 112.5F || diff <= -112.5F;
                boolean r = diff >= 22.5F && diff <= 157.5F;
                boolean l = diff <= -22.5F && diff >= -157.5F;

                event.setForward(f);
                event.setBackward(b);
                event.setRight(r);
                event.setLeft(l);
                event.setSprint(true);

                this.isOvertaking = true;
            }
        }
    }

    @EventTarget
    public void onPlayerTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;
        if (mc.player == null || mc.player.isSpectator()) return;

        if (mc.player.isInWater() || mc.player.isInLava() || mc.player.onClimbable() || mc.player.isFallFlying()) {
            return;
        }

        if (this.mode.getValue().equals("AirOnly") && mc.player.onGround()) {
            return;
        }

        if (!MoveUtility.isMoving() && !this.isOvertaking) return;

        double currentSpeed = Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z);
        double baseSpeed = getBaseMoveSpeed() * this.speedBoost.getValue();

        double targetSpeed;
        if (mc.player.onGround()) {
            targetSpeed = Math.max(currentSpeed, baseSpeed);
        } else {
            targetSpeed = Math.max(currentSpeed, baseSpeed * 0.985);
        }

        MoveUtility.setSpeed(targetSpeed);
    }

    private double getBaseMoveSpeed() {
        double baseSpeed = 0.2873D;

        if (mc.player != null && mc.player.hasEffect(MobEffects.SPEED)) {
            int amplifier = mc.player.getEffect(MobEffects.SPEED).getAmplifier();

            if (this.customPotions.getValue()) {
                float multiplier = switch (amplifier) {
                    case 0 -> this.speed1.getValue();
                    case 1 -> this.speed2.getValue();
                    default -> this.speed3.getValue();
                };
                baseSpeed *= multiplier;
            } else {
                baseSpeed *= 1.0D + 0.2D * (amplifier + 1);
            }
        }

        return baseSpeed;
    }
}