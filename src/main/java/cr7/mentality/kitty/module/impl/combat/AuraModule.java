package cr7.mentality.kitty.module.impl.combat;

import cr7.mentality.auxiliary.builder.BuilderPoints;
import cr7.mentality.auxiliary.client.clients.Targets;
import cr7.mentality.auxiliary.player.MaceUtility;
import cr7.mentality.auxiliary.render.impl.module.hitmodels.PredictionModel;
import cr7.mentality.cc.*;
import cr7.mentality.cc.utils.AttackHandler;
import cr7.mentality.cc.utils.PredictUtils;
import cr7.mentality.cc.utils.UBoxPoints;
import cr7.mentality.cc.utils.UBoxPoints.TargetPoint;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.*;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.*;
import lombok.Getter;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.phys.Vec3;

@Getter
public class AuraModule extends Module {
    public static AuraModule INSTANCE;

    private final SliderSetting attackRange = slider("Attack Range", 3.0f, 1.0f, 6.0f, 0.1f);
    private final SliderSetting aimRange = slider("Aim Range", 4.5f, 1.0f, 8.0f, 0.1f);

    private final ModeSetting rotMode = mode("Rotation", RotationRegistry.getNames()[0], RotationRegistry.getNames());
    private final ModeSetting disengageMode = mode("Disengage", "Smooth", "Smooth", "Camera", "None");
    private final MultiModeSetting targets = multiMode("Targets", "Players", "Mobs", "Animals", "Naked", "Friends", "Villagers");

    private final HeaderSetting dopa = header("Settings");
    private final CheckBox autoMace = checkbox("Auto Mace", true);
    private final CheckBox breakShield = checkbox("Break Shield", true);
    private final CheckBox unblockShield = checkbox("No UnBlock Shield on Attack", true);
    private final CheckBox raytrace = checkbox("Raytrace", true);
    private final CheckBox throughWalls = checkbox("Through Walls", false);
    private final CheckBox aimThroughWalls = checkbox("Aim Through Walls", false).visible(() -> !throughWalls.get());
    private final CheckBox onlyCrits = checkbox("Only Crits", true);

    private final CheckBox smartCrits = checkbox("Smart Crits", true).visible(onlyCrits::get);
    private final CheckBox pauseEating = checkbox("Pause while Eating", true);
    private final CheckBox predictionModel = checkbox("Prediction Model", true);

    private LivingEntity target;
    private Vec3 predictedElytraPos = null;

    private final PredictionModel predictionRenderer = new PredictionModel();

    public AuraModule() {
        super("Aura", "Писюнчики", Category.COMBAT);
        sub("Basic");
        INSTANCE = this;
    }

    public boolean isElytraPredictActive() {
        return ElytraTarget.INSTANCE != null && ElytraTarget.INSTANCE.isEnabled();
    }

    public void clearPredictionModel() {
        this.predictionRenderer.resetPredictionModel();
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.predictionRenderer.resetPredictionModel();
    }

    @Override
    public void onDisable() {
        target = null;
        predictedElytraPos = null;
        RotationHandler.disengage(disengageMode.getValue(), RotationHandler.OWNER_AURA);
        AttackHandler.reset();
        Targets.reset();
        this.predictionRenderer.resetPredictionModel();
    }

    public float getElytraRangeBonus() {
        if (player() != null && player().isFallFlying() && isElytraPredictActive()) {
            return 55.0f;
        }
        return 0.0f;
    }

    public float getEffectiveAttackRange() {
        float range = attackRange.getValue();
        if (autoMace.getValue() && player() != null && MaceUtility.canMace(player()) && player().fallDistance > 1.0f) {
            return range + 1.2f;
        }
        return range;
    }

    public boolean isEating() {
        if (player() == null || !player().isUsingItem()) return false;
        ItemUseAnimation anim = player().getUseItem().getUseAnimation();
        return anim == ItemUseAnimation.EAT || anim == ItemUseAnimation.DRINK;
    }

    private boolean shouldWaitForPostPacketCrit() {
        if (Criticals.INSTANCE == null || !Criticals.INSTANCE.isEnabled()) return false;
        if (player().isInWater() || player().isUnderWater() || player().isSwimming()) return false;
        if (!player().hasEffect(MobEffects.SLOW_FALLING)) return false;
        if (AttackHandler.isInCobweb(player())) return false;

        return !player().onGround();
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (!inGame() || player() == null || mc.gameMode == null) return;

        if (event.getPhase() == PlayerTickEvent.Phase.PRE) {

            float maxFindDist = aimRange.getValue() + getElytraRangeBonus() + attackRange.getValue();
            LivingEntity newTarget = Targets.findTarget(maxFindDist, targets);

            target = newTarget;
            AttackHandler.getInstance().setTarget(target);

            if (target == null) {
                predictedElytraPos = null;
                RotationHandler.disengage(disengageMode.getValue(), RotationHandler.OWNER_AURA);
                AttackHandler.reset();
                return;
            }

            Vec3 aimPos;
            boolean isVisible;

            if (player().isFallFlying() && target.isFallFlying() && isElytraPredictActive()) {
                predictedElytraPos = PredictUtils.predict(target);
                aimPos = ElytraTarget.INSTANCE.aimPoint(target);
                isVisible = true;
            } else {
                predictedElytraPos = null;
                TargetPoint targetPoint;
                if (rotMode.getValue().equalsIgnoreCase("Builder")) {
                    targetPoint = BuilderPoints.getBestPoint(player(), target);
                } else {
                    targetPoint = UBoxPoints.getBestPoint(target);
                }

                if (targetPoint == null) {
                    RotationHandler.disengage(disengageMode.getValue(), RotationHandler.OWNER_AURA);
                    return;
                }

                if (player().getBoundingBox().intersects(target.getBoundingBox())) {
                    aimPos = target.getEyePosition();
                    isVisible = true;
                } else {
                    aimPos = targetPoint.point();
                    isVisible = targetPoint.isVisible();
                }
            }

            boolean canAimThroughWalls = this.aimThroughWalls.getValue() || this.throughWalls.getValue();

            if (!canAimThroughWalls && !isVisible) {
                RotationHandler.disengage(disengageMode.getValue(), RotationHandler.OWNER_AURA);
                return;
            }

            RotationHandler.setTargetEntity(target);

            AuraRotation rotation = RotationRegistry.get(rotMode.getValue());
            boolean canAttackNow = AttackHandler.getInstance().canAttack(target, this) && !(pauseEating.getValue() && isEating());

            rotation.progress(player(), target, aimPos, canAttackNow);

            if (!shouldWaitForPostPacketCrit()) {
                processAttack(rotation);
            }
        }

        if (event.getPhase() == PlayerTickEvent.Phase.POST) {
            if (shouldWaitForPostPacketCrit() && player().fallDistance > 0 && player().fallDistance < 1) {
                if (target != null) {
                    AuraRotation rotation = RotationRegistry.get(rotMode.getValue());
                    processAttack(rotation);
                }
            }
        }
    }

    private void processAttack(AuraRotation rotation) {
        if (target == null) return;
        if (pauseEating.getValue() && isEating()) return;

        if (autoMace.getValue() && MaceUtility.shouldMace(player(), target)) {
            MaceUtility.performMaceAttack(player(), () -> {
                AttackHandler.getInstance().handleAttack(target, this, rotation);
            });
        } else {
            AttackHandler.getInstance().handleAttack(target, this, rotation);
        }
    }

    @EventTarget
    public void onWorldRenderPost(LevelRenderPostEvent event) {
        if (!inGame() || player() == null) return;
        this.predictionRenderer.render(this.target, this.predictionModel.getValue());
    }
}