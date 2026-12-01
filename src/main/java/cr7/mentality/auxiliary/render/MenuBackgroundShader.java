package cr7.mentality.auxiliary.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import cr7.mentality.IMinecraft;
import net.minecraft.client.Minecraft;
import org.lwjgl.system.MemoryStack;
import cr7.mentality.auxiliary.render.pipline.FullscreenQuad;
import cr7.mentality.auxiliary.render.pipline.Pipelines;

import java.nio.ByteBuffer;
import java.util.Optional;


public final class MenuBackgroundShader implements IMinecraft {

    private static final int UNIFORM_SIZE = new Std140SizeCalculator()
            .putVec4()
            .putVec4()
            .putVec4()
            .putVec2()
            .putFloat()
            .putFloat()
            .putFloat()
            .putFloat()
            .putFloat()
            .get();

    private static final long INIT_TIME = System.currentTimeMillis();

    private static GpuBuffer uniformBuffer;

    private MenuBackgroundShader() {
    }

    public static void render(int width, int height, int style, int previousStyle, float transition, float shade,
                              int colorA, int colorB, int themeAccent) {
        if (width <= 0 || height <= 0) return;
        if (RenderSystem.tryGetDevice() == null) return;

        if (mc == null || mc.gameRenderer == null) return;

        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        if (target == null || target.getColorTextureView() == null) return;

        GpuBuffer uniforms = uniformBuffer();
        float time = (System.currentTimeMillis() - INIT_TIME) / 1000.0F;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, UNIFORM_SIZE)
                    .putVec4(red(colorA), green(colorA), blue(colorA), alpha(colorA))
                    .putVec4(red(colorB), green(colorB), blue(colorB), alpha(colorB))
                    .putVec4(red(themeAccent), green(themeAccent), blue(themeAccent), alpha(themeAccent))
                    .putVec2((float) width, (float) height)
                    .putFloat(time)
                    .putFloat(transition)
                    .putFloat(shade)
                    .putFloat(previousStyle)
                    .putFloat(style)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniforms.slice(), data);
        }

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "mentality menu background",
                target.getColorTextureView(),
                Optional.empty()
        )) {
            pass.setPipeline(Pipelines.MENU_BACKGROUND);
            pass.setUniform("MenuBackgroundUniforms", uniforms);
            pass.setVertexBuffer(0, FullscreenQuad.buffer().slice());
            pass.draw(FullscreenQuad.vertexCount(), 1, 0, 0);
        }
    }

    private static GpuBuffer uniformBuffer() {
        if (uniformBuffer == null || uniformBuffer.isClosed()) {
            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "mentality menu background uniforms",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    UNIFORM_SIZE
            );
        }
        return uniformBuffer;
    }

    private static float red(int color) {
        return ((color >> 16) & 0xFF) / 255.0F;
    }

    private static float green(int color) {
        return ((color >> 8) & 0xFF) / 255.0F;
    }

    private static float blue(int color) {
        return (color & 0xFF) / 255.0F;
    }

    private static float alpha(int color) {
        float a = ((color >>> 24) & 0xFF) / 255.0F;
        return a <= 0.0F ? 1.0F : a;
    }

    public static void release() {
        if (uniformBuffer != null) {
            uniformBuffer.close();
            uniformBuffer = null;
        }
    }
}
