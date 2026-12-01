package cr7.mentality.auxiliary.render.world.module.hitmodels;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.cc.utils.PredictUtils;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;

public final class PredictionModel implements IMinecraft {
    public static final double PREDICTION_SNAP_DISTANCE_SQ = 144.0;
    public static final double MAX_MODEL_DISTANCE_SQ = 36864.0;
    public static final float MODEL_ALPHA = 0.62F;
    public static final float MODEL_GLOW_BASE = 0.98F;
    public static final float MODEL_GLOW_PULSE = 0.18F;
    public static final long FADE_OUT_NANOS = 300000000L;
    public final PoseStack predictionMatrices = new PoseStack();
    public PlayerModel widePredictionModel;
    public PlayerModel slimPredictionModel;
    public Vec3 smoothedPrediction;
    public AbstractClientPlayer smoothedTarget;
    public float smoothedBodyYaw;
    public float smoothedHeadYaw;
    public float smoothedPitch;
    public long lastRenderNanos;
    public long fadeOutStartedNanos;

    public void render(LivingEntity selectedTarget, boolean enabled) {
        if (mc.player != null && mc.level != null && (this.smoothedTarget == null || this.smoothedTarget.level() == mc.level)) {
            AbstractClientPlayer target = selectedTarget instanceof AbstractClientPlayer player ? player : null;
            boolean active = enabled
                    && mc.player.isFallFlying()
                    && target != null
                    && target.isAlive()
                    && target.isFallFlying()
                    && target.level() == mc.level
                    && target != mc.player;
            Vec3 wanted = active ? PredictUtils.predict(target) : null;
            float visibility = 1.0F;
            Vec3 predicted;
            if (active && finite(wanted)) {
                predicted = this.smoothPrediction(target, wanted);
                this.fadeOutStartedNanos = 0L;
            } else {
                if (this.smoothedPrediction == null || this.smoothedTarget == null) {
                    return;
                }

                long now = System.nanoTime();
                if (this.fadeOutStartedNanos == 0L) {
                    this.fadeOutStartedNanos = now;
                }

                float progress = Mth.clamp((float)(now - this.fadeOutStartedNanos) / 3.0E8F, 0.0F, 1.0F);
                if (progress >= 1.0F) {
                    this.resetPredictionModel();
                    return;
                }

                visibility = 1.0F - progress * progress * (3.0F - 2.0F * progress);
                target = this.smoothedTarget;
                predicted = this.smoothedPrediction;
            }

            Vec3 camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.pos;
            if (!(predicted.distanceToSqr(camera) > 36864.0)) {
                PlayerModel model = this.predictionModel(target.getSkin().model() == PlayerModelType.SLIM);
                this.applyFlightPose(model, target);
                this.predictionMatrices.pushPose();
                this.predictionMatrices.translate(predicted.x - camera.x, predicted.y - camera.y, predicted.z - camera.z);
                this.predictionMatrices.mulPose(Axis.YP.rotationDegrees(180.0F - this.smoothedBodyYaw));
                this.predictionMatrices.mulPose(Axis.XP.rotationDegrees(-90.0F - this.smoothedPitch));
                this.predictionMatrices.translate(0.0F, -1.0F, 0.3F);
                this.predictionMatrices.scale(-0.9375F, -0.9375F, 0.9375F);
                this.predictionMatrices.translate(0.0F, -1.501F, 0.0F);
                int theme = Theme.getAccentColor();
                int tint = (int)(0.62F * visibility * 255.0F) << 24 | theme & 16777215;
                ModelRenderer.begin();
                this.renderPlayerParts(model, tint);
                ModelRenderer.sealGeometry();
                this.predictionMatrices.popPose();
                Identifier skin = target.getSkin().body().texturePath();
                float pulse = 0.5F + 0.5F * (float)Math.sin(System.nanoTime() * 3.2E-9);
                ModelRenderer.flushFlat(skin, (0.98F + 0.18F * pulse) * visibility, true);
            }
        } else {
            this.resetPredictionModel();
        }
    }

    public Vec3 smoothPrediction(AbstractClientPlayer target, Vec3 wanted) {
        long now = System.nanoTime();
        float dt = this.lastRenderNanos == 0L ? 0.016666668F : Math.min(0.1F, (float)(now - this.lastRenderNanos) / 1.0E9F);
        this.lastRenderNanos = now;
        if (this.smoothedPrediction != null && this.smoothedTarget == target && !(this.smoothedPrediction.distanceToSqr(wanted) > 144.0)) {
            float factor = Mth.clamp(1.0F - (float)Math.exp(-11.0F * dt), 0.08F, 0.32F);
            this.smoothedPrediction = this.smoothedPrediction.lerp(wanted, factor);
            this.smoothedBodyYaw = Mth.rotLerp(factor, this.smoothedBodyYaw, target.yBodyRot);
            this.smoothedHeadYaw = Mth.rotLerp(factor, this.smoothedHeadYaw, target.yHeadRot);
            this.smoothedPitch = Mth.lerp(factor, this.smoothedPitch, target.getXRot());
            return this.smoothedPrediction;
        } else {
            this.smoothedPrediction = wanted;
            this.smoothedTarget = target;
            this.smoothedBodyYaw = target.yBodyRot;
            this.smoothedHeadYaw = target.yHeadRot;
            this.smoothedPitch = target.getXRot();
            return wanted;
        }
    }

    public PlayerModel predictionModel(boolean slim) {
        if (slim) {
            if (this.slimPredictionModel == null) {
                this.slimPredictionModel = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot(), true);
            }

            return this.slimPredictionModel;
        } else {
            if (this.widePredictionModel == null) {
                this.widePredictionModel = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            }

            return this.widePredictionModel;
        }
    }

    public void applyFlightPose(PlayerModel model, AbstractClientPlayer target) {
        model.hat.visible = true;
        model.jacket.visible = true;
        model.leftSleeve.visible = true;
        model.rightSleeve.visible = true;
        model.leftPants.visible = true;
        model.rightPants.visible = true;
        model.body.xRot = 0.0F;
        model.body.yRot = 0.0F;
        model.body.zRot = 0.0F;
        model.head.xRot = -0.7F;
        model.head.yRot = Mth.wrapDegrees(this.smoothedHeadYaw - this.smoothedBodyYaw) * (float) (Math.PI / 180.0);
        model.head.zRot = 0.0F;
        model.rightArm.xRot = 0.3F;
        model.leftArm.xRot = 0.3F;
        model.rightArm.yRot = 0.0F;
        model.leftArm.yRot = 0.0F;
        model.rightArm.zRot = 0.08F;
        model.leftArm.zRot = -0.08F;
        model.rightLeg.xRot = 0.1F;
        model.leftLeg.xRot = 0.1F;
        model.rightLeg.yRot = 0.0F;
        model.leftLeg.yRot = 0.0F;
        model.rightLeg.zRot = -0.02F;
        model.leftLeg.zRot = 0.02F;
        copyRotation(model.head, model.hat);
        copyRotation(model.body, model.jacket);
        copyRotation(model.rightArm, model.rightSleeve);
        copyRotation(model.leftArm, model.leftSleeve);
        copyRotation(model.rightLeg, model.rightPants);
        copyRotation(model.leftLeg, model.leftPants);
    }

    public static void copyRotation(ModelPart from, ModelPart to) {
        to.xRot = from.xRot;
        to.yRot = from.yRot;
        to.zRot = from.zRot;
    }

    public void renderPlayerParts(PlayerModel model, int tint) {
        model.head.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.body.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightArm.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftArm.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightLeg.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftLeg.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.hat.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.jacket.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightSleeve.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftSleeve.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightPants.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftPants.render(this.predictionMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
    }

    public void resetPredictionModel() {
        this.smoothedPrediction = null;
        this.smoothedTarget = null;
        this.smoothedBodyYaw = 0.0F;
        this.smoothedHeadYaw = 0.0F;
        this.smoothedPitch = 0.0F;
        this.lastRenderNanos = 0L;
        this.fadeOutStartedNanos = 0L;
    }

    public static boolean finite(Vec3 value) {
        return value != null && Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }
}
