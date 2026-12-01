package cr7.mentality.auxiliary.render.renders;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.lwjgl.system.MemoryStack;
import cr7.mentality.auxiliary.render.pipline.FullscreenQuad;
import cr7.mentality.auxiliary.render.pipline.Pipelines;

import java.nio.ByteBuffer;
import java.util.Optional;

import static cr7.mentality.IMinecraft.mc;


public final class MenuBacks {
    private static final int PASS_COUNT = 3;
    private static final int UNIFORM_SIZE = new Std140SizeCalculator().putVec2().putVec2().putFloat().get();

    private static TextureTarget halfTarget;
    private static TextureTarget quarterTarget;
    private static TextureTarget fullTarget;
    private static GpuBuffer[] passUniforms;

    private static float requestedRadius;
    private static boolean requestedThisFrame;
    private static float activeRadius = 16.0F;

    private static long worldFrames;
    private static long blurFrame = Long.MIN_VALUE;
    private static boolean capturedForGui;

    private MenuBacks() {}

    public static GpuTextureView acquireView() {
        if (mc == null || RenderSystem.tryGetDevice() == null) {
            return null;
        }
        if (!ensureTargets(mc.gameRenderer.mainRenderTarget())) return null;
        return halfTarget.getColorTextureView();
    }

    public static void requestBlurRadius(float radiusPx) {
        requestedRadius = Math.max(requestedRadius, radiusPx);
        requestedThisFrame = true;
        blurFrame = worldFrames;
    }

    public static boolean blurRequestedThisFrame() {
        return requestedThisFrame;
    }


    public static void captureWorldFrame(RenderTarget mainTarget) {
        boolean blurVisible = blurFrame == worldFrames;
        worldFrames++;
        requestedThisFrame = false;
        if (!blurVisible) {
            return;
        }
        if (captureNow(mainTarget)) {
            capturedForGui = true;
        }
    }
    public static boolean consumeWorldCapture() {
        boolean captured = capturedForGui;
        capturedForGui = false;
        return captured;
    }

    public static boolean captureNow(RenderTarget mainTarget) {
        if (RenderSystem.tryGetDevice() == null) return false;
        if (!ensureTargets(mainTarget)) return false;

        if (requestedRadius > 0.0F) {
            activeRadius = requestedRadius;
            requestedRadius = 0.0F;
        }
        ensureStaticResources();

        float offset = Mth.clamp(activeRadius / 8.0F, 0.5F, 4.0F);
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                mainTarget.getColorTexture(), fullTarget.getColorTexture(),
                0, 0, 0, 0, 0, mainTarget.width, mainTarget.height);

        runPass(0, Pipelines.GUI_BLUR_DOWN, fullTarget.getColorTextureView(), fullTarget.width, fullTarget.height, halfTarget, 1.0F, sampler);

        if (activeRadius >= 4.0F) {
            runPass(1, Pipelines.GUI_BLUR_DOWN, halfTarget.getColorTextureView(), halfTarget.width, halfTarget.height, quarterTarget, offset, sampler);
            runPass(2, Pipelines.GUI_BLUR_UP, quarterTarget.getColorTextureView(), quarterTarget.width, quarterTarget.height, halfTarget, offset, sampler);
        }
        return true;
    }

    private static boolean ensureTargets(RenderTarget mainTarget) {
        if (mainTarget == null || mainTarget.getColorTexture() == null
                || mainTarget.width <= 1 || mainTarget.height <= 1) {
            return false;
        }

        int halfWidth = Math.max(1, mainTarget.width / 2);
        int halfHeight = Math.max(1, mainTarget.height / 2);
        if (fullTarget != null && halfTarget != null && quarterTarget != null
                && halfTarget.width == halfWidth && halfTarget.height == halfHeight) {
            return true;
        }

        if (fullTarget != null) fullTarget.destroyBuffers();
        if (halfTarget != null) halfTarget.destroyBuffers();
        if (quarterTarget != null) quarterTarget.destroyBuffers();

        fullTarget = new TextureTarget("mentality-gui-backdrop-full", mainTarget.width, mainTarget.height, false, GpuFormat.RGBA8_UNORM);
        halfTarget = new TextureTarget("mentality-gui-backdrop-half", halfWidth, halfHeight, false, GpuFormat.RGBA8_UNORM);
        quarterTarget = new TextureTarget(
                "mentality-gui-backdrop-quarter",
                Math.max(1, halfWidth / 2),
                Math.max(1, halfHeight / 2),
                false,
                GpuFormat.RGBA8_UNORM
        );
        return true;
    }

    private static void runPass(
            int passIndex,
            RenderPipeline pipeline,
            GpuTextureView input,
            int inputWidth,
            int inputHeight,
            TextureTarget destination,
            float offset,
            GpuSampler sampler
    ) {
        GpuBuffer uniforms = passUniforms[passIndex];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, UNIFORM_SIZE)
                    .putFloat(0.5F / inputWidth)
                    .putFloat(0.5F / inputHeight)
                    .putFloat(0.0F)
                    .putFloat(0.0F)
                    .putFloat(offset)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniforms.slice(), data);
        }

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "mentality GUI backdrop blur",
                destination.getColorTextureView(),
                Optional.empty()
        )) {
            pass.setPipeline(pipeline);
            pass.setUniform("GuiKawaseUniforms", uniforms);
            pass.bindTexture("CurrentInput", input, sampler);
            pass.setVertexBuffer(0, FullscreenQuad.buffer().slice());
            pass.draw(FullscreenQuad.vertexCount(), 1, 0, 0);
        }
    }

    private static void ensureStaticResources() {
        if (passUniforms == null) {
            passUniforms = new GpuBuffer[PASS_COUNT];
            for (int i = 0; i < PASS_COUNT; i++) {
                int index = i;
                passUniforms[i] = RenderSystem.getDevice().createBuffer(
                        () -> "mentality Kawase UBO " + index,
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                        UNIFORM_SIZE
                );
            }
        }
    }
}