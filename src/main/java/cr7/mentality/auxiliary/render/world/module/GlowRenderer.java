package cr7.mentality.auxiliary.render.world.module;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.system.MemoryStack;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.render.pipline.FullscreenQuad;
import cr7.mentality.auxiliary.render.pipline.PiplinePost;
import cr7.mentality.auxiliary.render.pipline.Post;
import cr7.mentality.kitty.module.impl.render.GlowESP;

import java.nio.ByteBuffer;
import java.util.Optional;

import static cr7.mentality.IMinecraft.mc;

public final class GlowRenderer {
    public static RenderTarget entityOutlineTarget;

    private static final int UBO_SIZE = new Std140SizeCalculator()
            .putVec4()
            .putVec4()
            .putVec4()
            .get();

    private GpuBuffer uniformsBuffer;

    private GpuBuffer getUniformBuffer() {
        if (this.uniformsBuffer == null) {
            this.uniformsBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "glow ubo",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    UBO_SIZE
            );
        }
        return this.uniformsBuffer;
    }


    public int getRenderColor(GlowESP module) {
        if (mc.level == null) {
            return module.getColor();
        }

        if (mc.crosshairPickEntity != null && module.isValidTarget(mc.crosshairPickEntity)) {
            return module.getColor(mc.crosshairPickEntity);
        }

        Entity e = null;
        double minDistanceSq = Double.MAX_VALUE;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player && !module.targetin.isEnabled("Self")) {
                continue;
            }
            if (module.isValidTarget(entity)) {
                double distSq = mc.player != null ? mc.player.distanceToSqr(entity) : 0;
                if (distSq < minDistanceSq) {
                    minDistanceSq = distSq;
                    e = entity;
                }
            }
        }

        if (e != null) {
            return module.getColor(e);
        }

        return module.getColor();
    }


    public void render(GlowESP module, RenderTarget outlineTarget, int color) {
        RenderTarget mainTarget = mc.gameRenderer.mainRenderTarget();
        if (mainTarget == null || mainTarget.getColorTextureView() == null || outlineTarget == null || outlineTarget.getColorTextureView() == null) {
            return;
        }

        writeUniforms(module, color);

        GpuSampler linearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "entity glow pass",
                mainTarget.getColorTextureView(),
                Optional.empty()
        )) {
            pass.setPipeline(PiplinePost.WORLD_GLOW_OUTLINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("GlowUniforms", getUniformBuffer());
            pass.bindTexture("MaskSampler", outlineTarget.getColorTextureView(), linearSampler);
            pass.setVertexBuffer(0, FullscreenQuad.buffer().slice());
            pass.draw(FullscreenQuad.vertexCount(), 1, 0, 0);
        }
    }

    private void writeUniforms(GlowESP module, int tint) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            float r = ColorUtil.red(tint) / 255.0F;
            float g = ColorUtil.green(tint) / 255.0F;
            float b = ColorUtil.blue(tint) / 255.0F;
            float a = module.alpha.getValue();

            float radius = module.radius.getValue();
            float intensity = module.intensity.getValue();
            float pulse = Post.shaderTime();
            float softness = module.softness.getValue();

            float fill = module.fill.getValue();
            float style = module.isEnergy() ? 1.0F : 0.0F;
            float softGlow = module.softGlow.getValue() ? 1.0F : 0.0F;

            ByteBuffer data = Std140Builder.onStack(stack, UBO_SIZE)
                    .putVec4(r, g, b, a)
                    .putVec4(radius, intensity, pulse, softness)
                    .putVec4(fill, style, softGlow, 0.0F)
                    .get();

            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(getUniformBuffer().slice(), data);
        }
    }

    public void release() {
        if (this.uniformsBuffer != null) {
            this.uniformsBuffer.close();
            this.uniformsBuffer = null;
        }
    }
}
