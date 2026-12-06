package cr7.mentality.enjoy.mixin.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.Client;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.auxiliary.render.impl.MiasmWorlds;
import cr7.mentality.auxiliary.render.impl.RendererWorldProvider;
import cr7.mentality.auxiliary.render.impl.module.GlowRenderer;
import cr7.mentality.kitty.module.impl.render.Ambience;
import cr7.mentality.kitty.module.impl.render.BlockHighlight;
import cr7.mentality.kitty.module.impl.render.GlowESP;
import cr7.mentality.kitty.module.impl.render.cosmetic.WearableModule;
import cr7.mentality.kitty.module.impl.utility.Removals;

import java.util.Set;

@Mixin(value = LevelRenderer.class, priority = 1337)
public abstract class LevelRendererMixin {
    @Unique
    private static final LevelRenderEvent LEVEL_RENDER_EVENT = new LevelRenderEvent();

    @Shadow @Final private LevelRenderState levelRenderState;
    @Shadow @Nullable private RenderTarget entityOutlineTarget;

    @Unique private CameraRenderState popEffect$cameraRenderState;

    @Inject(method = "render", at = @At("HEAD"))
    private void beginCosmeticFrame(GraphicsResourceAllocator graphicsResourceAllocator, DeltaTracker deltaTracker, boolean renderBlockOutline, CameraRenderState cameraRenderState, Matrix4fc projectionMatrix, GpuBufferSlice fogParameters, Vector4f skyColor, boolean hasCapturedFrustum, CallbackInfo ci) {
        WearableModule.beginFrame();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void renderWorldEffects(GraphicsResourceAllocator graphicsResourceAllocator, DeltaTracker deltaTracker, boolean renderBlockOutline, CameraRenderState cameraRenderState, Matrix4fc projectionMatrix, GpuBufferSlice fogParameters, Vector4f skyColor, boolean hasCapturedFrustum, CallbackInfo ci) {
        this.popEffect$cameraRenderState = cameraRenderState;
        GlowRenderer.entityOutlineTarget = this.entityOutlineTarget;
        MiasmWorlds.render(new RendererWorldProvider(this.levelRenderState, cameraRenderState, deltaTracker.getGameTimeDeltaPartialTick(false)));
        if (GlowESP.INSTANCE != null) {
            GlowESP.INSTANCE.clearOutlines();
        }
        EventManager.call(LEVEL_RENDER_EVENT.set((LevelRenderer) (Object) this, this.levelRenderState, cameraRenderState, deltaTracker, projectionMatrix));
    }

    @Inject(method = "lambda$addSkyPass$0", at = @At("HEAD"), cancellable = true)
    private static void onSkyShaderPass(CallbackInfo ci) {


        if (Ambience.skyShaderActive()) {
            Ambience.INSTANCE.renderSkyShader();
            ci.cancel();
        }
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ShaderManager;getPostChain(Lnet/minecraft/resources/Identifier;Ljava/util/Set;)Lnet/minecraft/client/renderer/PostChain;"))
    private PostChain disableVanillaOutlinePostChain(ShaderManager shaderManager, Identifier id, Set targets) {
        if (id.getPath().equals("entity_outline")) {
            GlowESP glow = GlowESP.INSTANCE;
            if (glow != null && (glow.isState() || glow.isEnabled())) {
                return null;
            }
        }
        return shaderManager.getPostChain(id, targets);
    }

    @Inject(method = "doEntityOutline", at = @At("HEAD"), cancellable = true)
    private void onDoEntityOutline(CallbackInfo ci) {
        GlowESP glow = GlowESP.INSTANCE;
        if (glow != null && (glow.isState() || glow.isEnabled())) {
            ci.cancel();
        }
    }

    @Inject(method = "addWeatherPass", at = @At("HEAD"), cancellable = true)
    private void onAddWeatherPass(FrameGraphBuilder frame, GpuBufferSlice fog, CallbackInfo ci) {
        if (Removals.INSTANCE != null && Removals.INSTANCE.isWeatherDisabled()) {
            ci.cancel();
        }
    }

    @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
    private void replaceVanillaBlockOutline(PoseStack poseStack, SubmitNodeCollector collector, LevelRenderState levelRenderState, CallbackInfo ci) {
        BlockHighlight blockOutline = Client.INSTANCE.moduleManager.getModule(BlockHighlight.class);
        if (blockOutline != null && blockOutline.enables()) {
            ci.cancel();
        }
    }
}