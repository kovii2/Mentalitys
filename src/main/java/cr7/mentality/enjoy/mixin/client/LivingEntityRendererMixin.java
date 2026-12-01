package cr7.mentality.enjoy.mixin.client;

import cr7.mentality.cc.Angle;
import cr7.mentality.cc.utils.PredictUtils;
import cr7.mentality.kitty.module.impl.combat.AuraModule;
import cr7.mentality.kitty.module.impl.combat.ElytraTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>>
        extends EntityRenderer<T, S> implements RenderLayerParent<S, M> {

    protected LivingEntityRendererMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    @Unique private final Timer elytraRotationTimer = new Timer();
    @Unique private final Timer elytraGraceTimer = new Timer();
    @Unique private boolean elytraFacingTarget;
    @Unique private boolean elytraActive;
    @Unique private boolean elytraVisualInitialized;
    @Unique private float elytraVisualBodyRot;
    @Unique private float elytraVisualPitch;
    @Unique private float elytraVisualHeadRot;
    @Unique private long elytraLastFrameNanos;

    @Unique
    private float frameDeltaSeconds() {
        long now = System.nanoTime();
        float delta = this.elytraLastFrameNanos == 0L ? 0.016666668F : (float)(now - this.elytraLastFrameNanos) / 1.0E9F;
        this.elytraLastFrameNanos = now;
        return Mth.clamp(delta, 0.0F, 0.1F);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void extractRenderState(T entity, S state, float partialTick, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || entity != player) return;

        float delta = frameDeltaSeconds();
        float baseBodyRot = state.bodyRot;
        float baseHeadRot = state.yRot;
        float basePitch = state.xRot;

        AuraModule aura = AuraModule.INSTANCE;
        boolean elytraTargetEnabled = ElytraTarget.INSTANCE != null && ElytraTarget.INSTANCE.isEnabled();
        LivingEntity target = aura != null && aura.isEnabled() ? aura.getTarget() : null;

        boolean shouldFace = false;
        float targetYaw = baseBodyRot;
        float targetPitch = basePitch;

        if (elytraTargetEnabled && player.isFallFlying() && target != null && target.isAlive() && target.isFallFlying()) {
            Vec3 predict = PredictUtils.predict(target);
            Angle rot = Angle.fromVec(player.getEyePosition(), predict);
            targetYaw = rot.getYaw();
            targetPitch = rot.getPitch();
            shouldFace = true;
        }

        if (shouldFace) {
            elytraGraceTimer.reset();

            if (!elytraActive) {
                elytraActive = true;
                elytraFacingTarget = true;
                elytraRotationTimer.reset();
                if (!elytraVisualInitialized) {
                    elytraVisualBodyRot = baseBodyRot;
                    elytraVisualPitch = basePitch;
                    elytraVisualHeadRot = baseHeadRot;
                    elytraVisualInitialized = true;
                }
            } else if (elytraRotationTimer.hasReached(300)) {
                elytraFacingTarget = !elytraFacingTarget;
                elytraRotationTimer.reset();
            }
        } else {
            if (elytraActive && elytraGraceTimer.hasReached(150)) {
                elytraActive = false;
                elytraFacingTarget = false;
            }
        }

        if (elytraVisualInitialized) {
            float desiredYaw = elytraFacingTarget ? targetYaw : baseBodyRot;
            float desiredPitch = elytraFacingTarget ? targetPitch : basePitch;
            float desiredHeadYaw = elytraFacingTarget ? 0.0F : baseHeadRot;

            float smoothStep = Mth.clamp(delta * 25.0F, 0.0F, 1.0F);

            elytraVisualBodyRot = Mth.rotLerp(smoothStep, elytraVisualBodyRot, desiredYaw);
            elytraVisualPitch = Mth.lerp(smoothStep, elytraVisualPitch, desiredPitch);
            elytraVisualHeadRot = Mth.lerp(smoothStep, elytraVisualHeadRot, desiredHeadYaw);

            state.bodyRot = elytraVisualBodyRot;
            state.xRot = elytraVisualPitch;
            state.yRot = elytraVisualHeadRot;

            if (!elytraFacingTarget && !elytraActive) {
                float yawDiff = Math.abs(Mth.wrapDegrees(elytraVisualBodyRot - baseBodyRot));
                float pitchDiff = Math.abs(elytraVisualPitch - basePitch);
                if (yawDiff < 1.0F && pitchDiff < 1.0F) {
                    elytraVisualInitialized = false;
                }
            }
        }
    }

    @Unique
    private static class Timer {
        private long lastMs = System.currentTimeMillis();
        public boolean hasReached(long ms) { return System.currentTimeMillis() - lastMs >= ms; }
        public void reset() { lastMs = System.currentTimeMillis(); }
    }
}