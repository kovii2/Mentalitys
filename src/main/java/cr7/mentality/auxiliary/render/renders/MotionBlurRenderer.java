package cr7.mentality.auxiliary.render.renders;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import cr7.mentality.auxiliary.render.pipline.FullscreenQuad;
import cr7.mentality.auxiliary.render.pipline.PiplinePost;
import cr7.mentality.kitty.module.impl.render.MotionBlur;

import java.nio.ByteBuffer;
import java.util.Optional;

import static cr7.mentality.IMinecraft.mc;


public class MotionBlurRenderer {

    private static final int UNIFORM_SIZE = new Std140SizeCalculator()
            .putVec4()
            .putVec4()
            .get();

    private final GpuBuffer uniforms = uniformBuffer("motion blur ubo", UNIFORM_SIZE);
    private TextureTarget sceneCopy;
    private TextureTarget prevFrame;
    private boolean hasPrevFrame;

    public void render(MotionBlur module) {
        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        if (!valid(target)) return;

        ensureTargets(target.width, target.height);

        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                target.getColorTexture(), this.sceneCopy.getColorTexture(),
                0, 0, 0, 0, 0, target.width, target.height);

        MotionBlur.Frame frame = module.frame();
        float strength = this.hasPrevFrame ? frame.strength() : 0.0F;

        try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, UNIFORM_SIZE)
                    .putVec4(strength, 0.0F, 0.0F, 0.0F)
                    .putVec4(frame.motionX(), frame.motionY(), 0.0F, 0.0F)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.uniforms.slice(), data);
        }
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "motion blur",
                target.getColorTextureView(),
                Optional.empty()
        )) {
            pass.setPipeline(PiplinePost.WORLD_MOTION_BLUR);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("MotionBlurUniforms", this.uniforms);
            pass.bindTexture("SceneSampler", this.sceneCopy.getColorTextureView(), sampler);
            pass.bindTexture("PrevSampler", this.prevFrame.getColorTextureView(), sampler);
            drawFullscreen(pass);
        }

        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                this.sceneCopy.getColorTexture(), this.prevFrame.getColorTexture(),
                0, 0, 0, 0, 0, target.width, target.height);
        this.hasPrevFrame = true;
    }

    private void ensureTargets(int width, int height) {
        if (this.sceneCopy == null || this.sceneCopy.width != width || this.sceneCopy.height != height) {
            if (this.sceneCopy != null) this.sceneCopy.destroyBuffers();
            this.sceneCopy = new TextureTarget("motion blur scene", width, height, false, PiplinePost.MASK_RAW_FORMAT);
            this.hasPrevFrame = false;
        }
        if (this.prevFrame == null || this.prevFrame.width != width || this.prevFrame.height != height) {
            if (this.prevFrame != null) this.prevFrame.destroyBuffers();
            this.prevFrame = new TextureTarget("motion blur prev", width, height, false, PiplinePost.MASK_RAW_FORMAT);
            this.hasPrevFrame = false;
        }
    }

    private static void drawFullscreen(RenderPass pass) {
        pass.setVertexBuffer(0, FullscreenQuad.buffer().slice());
        pass.draw(FullscreenQuad.vertexCount(), 1, 0, 0);
    }

    private static boolean valid(RenderTarget target) {
        return target != null && target.width > 0 && target.height > 0
                && target.getColorTexture() != null && target.getColorTextureView() != null;
    }

    private static GpuBuffer uniformBuffer(String label, int size) {
        return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, size);
    }

    public void release() {
        if (this.sceneCopy != null) {
            this.sceneCopy.destroyBuffers();
            this.sceneCopy = null;
        }
        if (this.prevFrame != null) {
            this.prevFrame.destroyBuffers();
            this.prevFrame = null;
        }
        this.hasPrevFrame = false;
        this.uniforms.close();
    }
}
