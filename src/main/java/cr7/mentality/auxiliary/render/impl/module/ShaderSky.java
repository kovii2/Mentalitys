package cr7.mentality.auxiliary.render.impl.module;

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
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.kitty.render.util.FullscreenQuad;
import cr7.mentality.auxiliary.render.impl.PiplinePost;
import cr7.mentality.kitty.render.Post;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.Optional;

import static cr7.mentality.IMinecraft.mc;

public final class ShaderSky  {
    private static final int SKY_UNIFORM_SIZE = new Std140SizeCalculator()
            .putMat4f()
            .putVec4()
            .putVec4()
            .putVec4()
            .putVec4()
            .get();

    private static GpuBuffer skyUniformBuffer;
    private static TextureTarget skyCloudsTarget;

    public static void render(int mode, float scale, float speed, int color1, int color2, int quality) {
        if (mc.level == null) return;

        RenderTarget mainTarget = mc.gameRenderer.mainRenderTarget();
        if (!valid(mainTarget)) return;

        CameraRenderState cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        if (cameraState == null || !cameraState.initialized) return;

        Matrix4f projection = Render3DUtil.levelProjectionCopy();
        if (projection == null) {
            projection = cameraState.projectionMatrix;
        }

        Matrix4f viewMatrix = new Matrix4f(cameraState.viewRotationMatrix);
        Matrix4f invViewProj = new Matrix4f(projection).mul(viewMatrix).invert();
        boolean zZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();

        ensureSkyClouds(mainTarget.width, mainTarget.height, quality);

        RenderPipeline cloudsPipeline = getCloudsPipeline(mode);
        RenderPipeline skyPipeline = getSkyPipeline(mode);

        if (cloudsPipeline == null || skyPipeline == null) return;

        GpuBuffer ubo = getSkyUniformBuffer();
        float time = Post.shaderTime();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, SKY_UNIFORM_SIZE)
                    .putMat4f(invViewProj)
                    .putVec4(ColorUtil.red(color1) / 255.0F, ColorUtil.green(color1) / 255.0F, ColorUtil.blue(color1) / 255.0F, ColorUtil.alpha(color1) / 255.0F)
                    .putVec4(ColorUtil.red(color2) / 255.0F, ColorUtil.green(color2) / 255.0F, ColorUtil.blue(color2) / 255.0F, ColorUtil.alpha(color2) / 255.0F)
                    .putVec4(time, scale, speed, zZeroToOne ? 1.0F : 0.0F)
                    .putVec4(1.0F / mainTarget.width, 1.0F / mainTarget.height, quality, 0.0F)
                    .get();

            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(ubo.slice(), data);
        }

        GpuSampler depthSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        GpuSampler linearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "mentality sky clouds",
                skyCloudsTarget.getColorTextureView(),
                Optional.empty()
        )) {
            pass.setPipeline(cloudsPipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("WorldSkyUniforms", ubo);
            pass.bindTexture("DepthSampler", mainTarget.getDepthTextureView(), depthSampler);
            drawFullscreen(pass);
        }

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "mentality sky composite",
                mainTarget.getColorTextureView(),
                Optional.empty()
        )) {
            pass.setPipeline(skyPipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("WorldSkyUniforms", ubo);
            pass.bindTexture("DepthSampler", mainTarget.getDepthTextureView(), depthSampler);
            pass.bindTexture("CloudSampler", skyCloudsTarget.getColorTextureView(), linearSampler);
            drawFullscreen(pass);
        }
    }

    private static RenderPipeline getCloudsPipeline(int mode) {
        return switch (mode) {
            case 1 -> PiplinePost.WORLD_SKY_CLOUDS_NEBULA;
            case 2 -> PiplinePost.WORLD_SKY_CLOUDS_PLASMA;
            case 3 -> PiplinePost.WORLD_SKY_CLOUDS_CAUSTIC;
            case 4 -> PiplinePost.WORLD_SKY_CLOUDS_AURORA;
            case 0 -> PiplinePost.WORLD_SKY_STARRY_SKY_SPACE;
            default -> PiplinePost.WORLD_SKY_STARRY_SKY_SPACE;
        };
    }

    private static RenderPipeline getSkyPipeline(int mode) {
        return switch (mode) {
            case 1 -> PiplinePost.WORLD_SKY_NEBULA;
            case 2 -> PiplinePost.WORLD_SKY_PLASMA;
            case 3 -> PiplinePost.WORLD_SKY_CAUSTIC;
            case 4 -> PiplinePost.WORLD_SKY_AURORA;
            case 0 -> PiplinePost.WORLD_SKY_STARRY_SKY;
            default -> PiplinePost.WORLD_SKY_STARRY_SKY;
        };
    }

    private static void drawFullscreen(RenderPass pass) {
        pass.setVertexBuffer(0, FullscreenQuad.buffer().slice());
        pass.draw(FullscreenQuad.vertexCount(), 1, 0, 0);
    }

    private static void ensureSkyClouds(int width, int height, int quality) {
        int divisor = quality <= 0 ? 4 : (quality >= 2 ? 1 : 2);
        int halfWidth = Math.max(1, width / divisor);
        int halfHeight = Math.max(1, height / divisor);

        if (skyCloudsTarget != null && skyCloudsTarget.width == halfWidth && skyCloudsTarget.height == halfHeight) {
            return;
        }

        if (skyCloudsTarget != null) {
            skyCloudsTarget.destroyBuffers();
        }

        skyCloudsTarget = new TextureTarget("sky cloud" + divisor, halfWidth, halfHeight, false, PiplinePost.SKY_CLOUDS_FORMAT);
    }

    private static boolean valid(RenderTarget target) {
        return target != null && target.width > 0 && target.height > 0
                && target.getColorTexture() != null && target.getColorTextureView() != null
                && target.getDepthTexture() != null && target.getDepthTextureView() != null;
    }

    public static GpuBuffer getSkyUniformBuffer() {
        if (skyUniformBuffer == null || skyUniformBuffer.isClosed()) {
            skyUniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "mentality sky uniforms",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    SKY_UNIFORM_SIZE
            );
        }
        return skyUniformBuffer;
    }

    public static void reset() {
        if (skyCloudsTarget != null) {
            skyCloudsTarget.destroyBuffers();
            skyCloudsTarget = null;
        }

        if (skyUniformBuffer != null) {
            skyUniformBuffer.close();
            skyUniformBuffer = null;
        }
    }
}