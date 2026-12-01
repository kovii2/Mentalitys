package cr7.mentality.auxiliary.render.world.module.s;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.BlendFactor;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import cr7.mentality.kitty.module.impl.render.PearlUpdater;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

import static cr7.mentality.IMinecraft.mc;

public final class PearlBlockWaveRenderer {
    public static final PearlBlockWaveRenderer INSTANCE = new PearlBlockWaveRenderer();

    public static final RenderPipeline NEON_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/pearl_wave_neon"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE)))
                    .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                    .build()
    );

    public static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/pearl_wave_fill"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                    .build()
    );

    private static final int INITIAL_BUFFER_SIZE = 1024 * 1024 * 4;
    private static ByteBuffer lineStaging;
    private static ByteBuffer fillStaging;
    private static GpuBuffer lineVertexBuffer;
    private static GpuBuffer fillVertexBuffer;
    private static int lineVertexCount = 0;
    private static int fillVertexCount = 0;

    public static final List<Wave> WAVES = new ArrayList<>();

    public static class Wave {
        public final Vec3 center;
        public final long startTime;

        public Wave(Vec3 center, long startTime) {
            this.center = center;
            this.startTime = startTime;
        }
    }

    public static synchronized void addWave(Vec3 pos) {
        if (pos == null) return;
        if (WAVES.size() >= 10) {
            WAVES.remove(0);
        }
        WAVES.add(new Wave(pos, System.currentTimeMillis()));
    }

    public static synchronized boolean hasWaves() {
        return !WAVES.isEmpty();
    }

    public static synchronized void clear() {
        WAVES.clear();
    }

    public static synchronized void render(PearlUpdater module, Vec3 cameraPos) {
        if (WAVES.isEmpty() || module == null || !module.isEnabled() || mc.level == null) return;

        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        if (target == null) return;

        long now = System.currentTimeMillis();
        float duration = 4.0F;
        float minRadius = 2.5F;
        float maxRadius = module.radius.getValue();
        float waveWidth = 3.0F;
        float maxHeight = 0.22F;
        float beamThickness = module.thickness.getValue() * 0.014F;
        boolean drawFill = module.fill.getValue();
        boolean drawGlow = module.glow.getValue();

        Iterator<Wave> it = WAVES.iterator();
        while (it.hasNext()) {
            Wave wave = it.next();
            if ((float) (now - wave.startTime) / 1000.0F > duration) {
                it.remove();
            }
        }

        if (WAVES.isEmpty()) return;

        ensureBuffers();
        lineStaging.clear();
        fillStaging.clear();
        lineVertexCount = 0;
        fillVertexCount = 0;

        int color = module.getColor();
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        BlockPos.MutableBlockPos mut = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos aboveMut = new BlockPos.MutableBlockPos();

        for (Wave wave : WAVES) {
            float elapsed = (float) (now - wave.startTime) / 1000.0F;
            float progress = elapsed / duration;
            if (progress >= 1.0F) continue;

            float fadeIn = Math.min(1.0F, progress / 0.10F);
            float fadeOut = (float) Math.pow(1.0F - progress, 1.8);
            float globalFade = fadeIn * fadeOut;

            float currentFront = minRadius + progress * (maxRadius - minRadius + waveWidth);

            int minX = (int) Math.floor(wave.center.x - currentFront - 1);
            int maxX = (int) Math.ceil(wave.center.x + currentFront + 1);
            int minZ = (int) Math.floor(wave.center.z - currentFront - 1);
            int maxZ = (int) Math.ceil(wave.center.z + currentFront + 1);

            for (int bx = minX; bx <= maxX; bx++) {
                for (int bz = minZ; bz <= maxZ; bz++) {
                    double dx = (bx + 0.5) - wave.center.x;
                    double dz = (bz + 0.5) - wave.center.z;
                    double dist = Math.sqrt(dx * dx + dz * dz);

                    if (dist < minRadius) continue;

                    double innerFade = Mth.clamp((dist - minRadius) / 1.2, 0.0, 1.0);
                    innerFade = innerFade * innerFade * (3.0 - 2.0 * innerFade);

                    double delta = currentFront - dist;
                    if (delta < 0.0 || delta > waveWidth) continue;

                    double wavePhase = delta / waveWidth;
                    double liftFactor = Math.sin(wavePhase * Math.PI);
                    liftFactor = liftFactor * liftFactor;

                    double lift = liftFactor * maxHeight * globalFade;
                    if (lift < 0.003) continue;

                    int groundY = Integer.MIN_VALUE;
                    for (int dy = 3; dy >= -4; dy--) {
                        int checkY = (int) Math.floor(wave.center.y) + dy;
                        mut.set(bx, checkY, bz);
                        BlockState state = mc.level.getBlockState(mut);

                        if (!state.isAir() && !state.getCollisionShape(mc.level, mut).isEmpty()) {
                            aboveMut.set(bx, checkY + 1, bz);
                            BlockState aboveState = mc.level.getBlockState(aboveMut);

                            if (aboveState.isAir() || aboveState.getCollisionShape(mc.level, aboveMut).isEmpty()) {
                                groundY = checkY;
                                break;
                            }
                        }
                    }

                    if (groundY == Integer.MIN_VALUE) continue;

                    float x0 = (float) (bx - cameraPos.x);
                    float x1 = x0 + 1.0F;
                    float z0 = (float) (bz - cameraPos.z);
                    float z1 = z0 + 1.0F;

                    float baseTopY = (float) (groundY + 1.0 - cameraPos.y);
                    float liftedTopY = (float) (groundY + 1.0 + lift - cameraPos.y);

                    float totalFactor = (float) (liftFactor * globalFade * innerFade);
                    if (totalFactor <= 0.005F) continue;

                    int lineAlpha = (int) (255 * totalFactor);
                    int fillAlpha = (int) (55 * totalFactor);

                    putGlowingBeam(x0, liftedTopY, z0, x1, liftedTopY, z0, beamThickness, r, g, b, lineAlpha, drawGlow);
                    putGlowingBeam(x1, liftedTopY, z0, x1, liftedTopY, z1, beamThickness, r, g, b, lineAlpha, drawGlow);
                    putGlowingBeam(x1, liftedTopY, z1, x0, liftedTopY, z1, beamThickness, r, g, b, lineAlpha, drawGlow);
                    putGlowingBeam(x0, liftedTopY, z1, x0, liftedTopY, z0, beamThickness, r, g, b, lineAlpha, drawGlow);

                    putGlowingBeam(x0, baseTopY, z0, x0, liftedTopY, z0, beamThickness, r, g, b, lineAlpha, drawGlow);
                    putGlowingBeam(x1, baseTopY, z0, x1, liftedTopY, z0, beamThickness, r, g, b, lineAlpha, drawGlow);
                    putGlowingBeam(x1, baseTopY, z1, x1, liftedTopY, z1, beamThickness, r, g, b, lineAlpha, drawGlow);
                    putGlowingBeam(x0, baseTopY, z1, x0, liftedTopY, z1, beamThickness, r, g, b, lineAlpha, drawGlow);

                    if (drawFill) {
                        putQuad(x0, liftedTopY, z0,
                                x1, liftedTopY, z0,
                                x1, liftedTopY, z1,
                                x0, liftedTopY, z1,
                                r, g, b, fillAlpha);
                    }
                }
            }
        }

        CameraRenderState cameraState = null;
        if (mc.gameRenderer.gameRenderState() != null && mc.gameRenderer.gameRenderState().levelRenderState != null) {
            cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        }

        Matrix4f viewMatrix = (cameraState != null && cameraState.initialized)
                ? new Matrix4f(cameraState.viewRotationMatrix)
                : new Matrix4f(RenderSystem.getModelViewStack());

        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(viewMatrix, new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());

        if (drawFill && fillVertexCount > 0) {
            fillStaging.flip();
            if (fillVertexBuffer == null || fillVertexBuffer.isClosed() || fillVertexBuffer.size() < fillStaging.remaining()) {
                if (fillVertexBuffer != null) fillVertexBuffer.close();
                fillVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "pearl wave fill vbo", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, Math.max(INITIAL_BUFFER_SIZE, fillStaging.remaining()));
            }
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(fillVertexBuffer.slice(0, fillStaging.remaining()), fillStaging);

            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "mentality/pearl_wave_fill", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
                pass.setPipeline(FILL_PIPELINE);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setVertexBuffer(0, fillVertexBuffer.slice(0, fillVertexCount * DefaultVertexFormat.POSITION_COLOR.getVertexSize()));
                pass.draw(fillVertexCount, 1, 0, 0);
            }
        }

        if (lineVertexCount > 0) {
            lineStaging.flip();
            if (lineVertexBuffer == null || lineVertexBuffer.isClosed() || lineVertexBuffer.size() < lineStaging.remaining()) {
                if (lineVertexBuffer != null) lineVertexBuffer.close();
                lineVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "pearl wave neon vbo", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, Math.max(INITIAL_BUFFER_SIZE, lineStaging.remaining()));
            }
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(lineVertexBuffer.slice(0, lineStaging.remaining()), lineStaging);

            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "mentality/pearl_wave_neon", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
                pass.setPipeline(NEON_PIPELINE);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setVertexBuffer(0, lineVertexBuffer.slice(0, lineVertexCount * DefaultVertexFormat.POSITION_COLOR.getVertexSize()));
                pass.draw(lineVertexCount, 1, 0, 0);
            }
        }
    }

    private static void putGlowingBeam(float x1, float y1, float z1, float x2, float y2, float z2, float radius, int r, int g, int b, int a, boolean glow) {
        if (glow) {
            float haloRadius = radius * 2.8F;
            int haloAlpha = (int) (a * 0.28F);
            if (haloAlpha > 0) {
                putBeam(x1, y1, z1, x2, y2, z2, haloRadius, r, g, b, haloAlpha);
            }

            int coreR = Math.min(255, (r + 255) / 2);
            int coreG = Math.min(255, (g + 255) / 2);
            int coreB = Math.min(255, (b + 255) / 2);
            putBeam(x1, y1, z1, x2, y2, z2, radius, coreR, coreG, coreB, a);
        } else {
            putBeam(x1, y1, z1, x2, y2, z2, radius, r, g, b, a);
        }
    }

    private static void putBeam(float x1, float y1, float z1, float x2, float y2, float z2, float radius, int r, int g, int b, int a) {
        if (lineStaging.remaining() < 12 * 16) return;

        float dx = x2 - x1;
        float dy = y2 - y1;

        if (Math.abs(dy) > 0.001F) {
            putLineQuad(x1 - radius, y1, z1, x2 - radius, y2, z2, x2 + radius, y2, z2, x1 + radius, y1, z1, r, g, b, a);
            putLineQuad(x1, y1, z1 - radius, x2, y2, z2 - radius, x2, y2, z2 + radius, x1, y1, z1 + radius, r, g, b, a);
        } else if (Math.abs(dx) > 0.001F) {
            putLineQuad(x1, y1 - radius, z1, x2, y2 - radius, z2, x2, y2 + radius, z2, x1, y1 + radius, z1, r, g, b, a);
            putLineQuad(x1, y1, z1 - radius, x2, y2, z2 - radius, x2, y2, z2 + radius, x1, y1, z1 + radius, r, g, b, a);
        } else {
            putLineQuad(x1 - radius, y1, z1, x2 - radius, y2, z2, x2 + radius, y2, z2, x1 + radius, y1, z1, r, g, b, a);
            putLineQuad(x1, y1 - radius, z1, x2, y2 - radius, z2, x2, y2 + radius, z2, x1, y1 + radius, z1, r, g, b, a);
        }
    }

    private static void putLineQuad(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, int r, int g, int b, int a) {
        putLineVertex(x0, y0, z0, r, g, b, a);
        putLineVertex(x1, y1, z1, r, g, b, a);
        putLineVertex(x2, y2, z2, r, g, b, a);

        putLineVertex(x0, y0, z0, r, g, b, a);
        putLineVertex(x2, y2, z2, r, g, b, a);
        putLineVertex(x3, y3, z3, r, g, b, a);
    }

    private static void putQuad(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, int r, int g, int b, int a) {
        if (fillStaging.remaining() < 6 * 16) return;
        putFillVertex(x0, y0, z0, r, g, b, a);
        putFillVertex(x1, y1, z1, r, g, b, a);
        putFillVertex(x2, y2, z2, r, g, b, a);

        putFillVertex(x0, y0, z0, r, g, b, a);
        putFillVertex(x2, y2, z2, r, g, b, a);
        putFillVertex(x3, y3, z3, r, g, b, a);
    }

    private static void putLineVertex(float x, float y, float z, int r, int g, int b, int a) {
        lineStaging.putFloat(x).putFloat(y).putFloat(z);
        lineStaging.put((byte) r).put((byte) g).put((byte) b).put((byte) a);
        lineVertexCount++;
    }

    private static void putFillVertex(float x, float y, float z, int r, int g, int b, int a) {
        fillStaging.putFloat(x).putFloat(y).putFloat(z);
        fillStaging.put((byte) r).put((byte) g).put((byte) b).put((byte) a);
        fillVertexCount++;
    }

    private static void ensureBuffers() {
        if (lineStaging == null) lineStaging = MemoryUtil.memAlloc(INITIAL_BUFFER_SIZE);
        if (fillStaging == null) fillStaging = MemoryUtil.memAlloc(INITIAL_BUFFER_SIZE);
    }

    public void release() {
        clear();
        if (lineVertexBuffer != null) {
            lineVertexBuffer.close();
            lineVertexBuffer = null;
        }
        if (fillVertexBuffer != null) {
            fillVertexBuffer.close();
            fillVertexBuffer = null;
        }
        if (lineStaging != null) {
            MemoryUtil.memFree(lineStaging);
            lineStaging = null;
        }
        if (fillStaging != null) {
            MemoryUtil.memFree(fillStaging);
            fillStaging = null;
        }
    }
}