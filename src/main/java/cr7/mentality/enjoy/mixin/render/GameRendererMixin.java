package cr7.mentality.enjoy.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import cr7.mentality.kitty.module.impl.render.AspectRatio;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.Client;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.list.Render3DEvent;
import cr7.mentality.kitty.module.impl.render.HandShader;
import cr7.mentality.kitty.module.impl.utility.Removals;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.auxiliary.render.renders.MenuBacks;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;


@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    private static final Render3DEvent RENDER_3D_EVENT = new Render3DEvent();

    @Shadow
    @Final
    private Minecraft minecraft;

        @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"))
    private Matrix4f captureLevelProjection(Matrix4f projectionMatrix) {
        Render3DUtil.captureLevelProjection(projectionMatrix);
        return projectionMatrix;
    }
    @Unique
    private static ProjectionMatrixBuffer cr7$worldProjection;
    @Inject(
            method = "renderLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V",
                    shift = At.Shift.AFTER
            )
    )
    public void modifyRenderLevelAfterRenderLevel(
            DeltaTracker deltaTracker,
            CallbackInfo ci,
            @Local(name = "modelViewMatrix") Matrix4fc modelViewMatrix,
            @Local(name = "projectionMatrix") Matrix4f projectionMatrix
    ) {
        if (this.minecraft.player != null) {
            RenderSystem.getModelViewStack().pushMatrix().mul(modelViewMatrix);
            if (cr7$worldProjection == null) {
                cr7$worldProjection = new ProjectionMatrixBuffer("cr7-world");
            }
            RenderSystem.backupProjectionMatrix();
            RenderSystem.setProjectionMatrix(cr7$worldProjection.getBuffer(projectionMatrix), ProjectionType.PERSPECTIVE);

            try {
                EventManager.call(new LevelRenderPostEvent());
            } catch (Throwable throwable) {
                throwable.printStackTrace();
            } finally {
                RenderSystem.restoreProjectionMatrix();
                RenderSystem.getModelViewStack().popMatrix();
            }
        }
    }

    @ModifyArgs(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/Projection;setupPerspective(FFFFF)V"))
    private void levelaspect(Args args) {
        float width = (Float)args.get(3);
        float height = (Float)args.get(4);
        if (width > 0.0F && height > 0.0F) {
            float original = width / height;
            float ratio = AspectRatio.resolve(original);
            if (ratio != original) {
                args.set(3, height * ratio);
            }
        }
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void onRender3D(DeltaTracker deltaTracker, CallbackInfo ci) {
        RenderExtend.enter3D((GameRenderer) (Object) this, deltaTracker);
        try {
            EventManager.call(RENDER_3D_EVENT.set(this.minecraft, (GameRenderer) (Object) this, deltaTracker));
        } finally {
            RenderExtend.exit3D();
        }
        MenuBacks.captureWorldFrame(this.minecraft.gameRenderer.mainRenderTarget());
    }

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void onBobHurt(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled() && Removals.INSTANCE.getOverlays().isEnabled("HurtCam")) {
            ci.cancel();
        }
    }
    @WrapOperation(
            method = "renderItemInHand",
            at = @org.spongepowered.asm.mixin.injection.At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures(Lnet/minecraft/client/renderer/SubmitNodeStorage;)V"
            )
    )
    private void renderShaderHands(FeatureRenderDispatcher dispatcher, SubmitNodeStorage storage, Operation<Void> original) {
        HandShader module = Client.INSTANCE.moduleManager.getModule(HandShader.class);
        if (module == null || !module.isEnabled() || !module.hasAnyEffect()) {
            original.call(dispatcher, storage);
            return;
        }

        module.getRenderer().render(module, () -> original.call(dispatcher, storage));
    }
}