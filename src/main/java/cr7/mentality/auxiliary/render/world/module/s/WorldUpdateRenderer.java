package cr7.mentality.auxiliary.render.world.module.s;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.BlendFactor;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.kitty.module.impl.render.ScanWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.Optional;

import static cr7.mentality.IMinecraft.mc;

public final class WorldUpdateRenderer {
    public static final WorldUpdateRenderer INSTANCE = new WorldUpdateRenderer();
    public static final int MAX_SCANS = 12;
    public static final Identifier SHADER = Identifier.fromNamespaceAndPath("mentality", "core/scanworld");
    public static final int PARAMS_SIZE = new Std140SizeCalculator()
            .putMat4f()
            .putVec4()
            .putVec4()
            .putVec4()
            .putVec4()
            .putVec4()
            .putVec4()
            .get();

    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/scanworld"))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withSampler("DepthSampler")
                                    .withUniform("ScanData", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE)))
                    .withDepthStencilState(Optional.empty())
                    .withCull(false)
                    .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                    .build()
    );

    public static final ScansHolder DEFAULT_CHANNEL = new ScansHolder();
    public static GpuBuffer dummyVertexBuffer;
    public static GpuBuffer paramsBuffer;
    public static boolean disabled;

    public static ScansHolder createChannel() {
        return new ScansHolder();
    }

    public static void startScan(Vec3 center) {
        startScan(DEFAULT_CHANNEL, center);
    }

    public static void startScan(ScansHolder channel, Vec3 center) {
        if (channel != null && center != null) {
            if (channel.scans.size() >= MAX_SCANS) {
                channel.scans.remove(0);
            }
            channel.scans.add(new Scan(center.x, center.y, center.z, System.currentTimeMillis()));
        }
    }

    public static void stopScan() {
        clear(DEFAULT_CHANNEL);
    }

    public static boolean hasScans() {
        return hasScans(DEFAULT_CHANNEL);
    }

    public static boolean hasScans(ScansHolder channel) {
        return channel != null && !channel.scans.isEmpty();
    }

    public static void clear() {
        clear(DEFAULT_CHANNEL);
    }

    public static void clear(ScansHolder channel) {
        if (channel != null) {
            channel.scans.clear();
        }
    }

    public static void render3D(ScanWorld module, Vec3 cameraPos) {
        if (disabled || !hasScans() || module == null || !module.isEnabled()) return;

        RenderTarget main = mc.gameRenderer.mainRenderTarget();
        if (!valid(main)) return;

        Matrix4f projection = Render3DUtil.levelProjectionCopy();
        if (projection == null) return;

        CameraRenderState cameraState = null;
        if (mc.gameRenderer.gameRenderState() != null && mc.gameRenderer.gameRenderState().levelRenderState != null) {
            cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        }

        Matrix4f viewMatrix = (cameraState != null && cameraState.initialized)
                ? new Matrix4f(cameraState.viewRotationMatrix)
                : new Matrix4f(RenderSystem.getModelViewStack());

        Matrix4f invViewProj = new Matrix4f(projection).mul(viewMatrix).invert();
        Vec3 cam = cameraPos != null ? cameraPos : (cameraState != null ? cameraState.pos : Vec3.ZERO);

        GpuTextureView depthView = main.getDepthTextureView();
        if (depthView == null) return;

        long now = System.currentTimeMillis();
        float safeDuration = Math.max(module.duration.getValue(), 0.001F);
        float fadeStart = 1.0F - Math.max(0.01F, Math.min(0.25F, 0.95F));

        Iterator<Scan> it = DEFAULT_CHANNEL.scans.iterator();
        while (it.hasNext()) {
            Scan s = it.next();
            if ((float) (now - s.start) / 1000.0F > safeDuration) {
                it.remove();
            }
        }

        if (DEFAULT_CHANNEL.scans.isEmpty()) return;

        int color = module.getColor();
        float pr = (color >> 16 & 0xFF) / 255.0F;
        float pg = (color >> 8 & 0xFF) / 255.0F;
        float pb = (color & 0xFF) / 255.0F;
        float hr = pr + (1.0F - pr) * 0.62F;
        float hg = pg + (1.0F - pg) * 0.62F;
        float hb = pb + (1.0F - pb) * 0.62F;
        float time = (float) (now % 1000000L) / 1000.0F;

        GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

        try {
            for (Scan scan : DEFAULT_CHANNEL.scans) {
                float elapsed = (float) (now - scan.start) / 1000.0F;
                float progress = elapsed / safeDuration;
                float radius = progress * module.maxRadius.getValue();
                float fade = 1.0F;

                if (progress >= fadeStart) {
                    float t = (progress - fadeStart) / (1.0F - fadeStart);
                    t = Math.max(0.0F, Math.min(t, 1.0F));
                    fade = 1.0F - t;
                    fade *= fade;
                }

                float cx = (float) (scan.x - cam.x);
                float cy = (float) (scan.y - cam.y);
                float cz = (float) (scan.z - cam.z);

                upload(
                        invViewProj,
                        cx, cy, cz,
                        radius,
                        module.width.getValue(),
                        fade,
                        time,
                        1.0F,
                        pr, pg, pb, 0.28F,
                        pr, pg, pb, 0.38F,
                        hr, hg, hb, 0.78F,
                        hr, hg, hb, 0.62F
                );

                try (RenderPass pass = RenderSystem.getDevice()
                        .createCommandEncoder()
                        .createRenderPass(() -> "mentality/scanworld", main.getColorTextureView(), Optional.empty())) {
                    pass.setPipeline(PIPELINE);
                    RenderSystem.bindDefaultUniforms(pass);
                    pass.setUniform("ScanData", paramsBuffer);
                    pass.bindTexture("DepthSampler", depthView, nearest);
                    pass.draw(6, 1, 0, 0);
                }
            }
        } catch (Throwable t) {
            disabled = true;
            t.printStackTrace();
        }
    }

    public static void upload(
            Matrix4f invViewProj,
            float cx, float cy, float cz,
            float radius, float bandWidth, float fade, float time, float shimmer,
            float or, float og, float ob, float oa,
            float mr, float mg, float mb, float ma,
            float ir, float ig, float ib, float ia,
            float sr, float sg, float sb, float sa
    ) {
        if (paramsBuffer == null || paramsBuffer.isClosed()) {
            paramsBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "mentality scanworld params",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    PARAMS_SIZE
            );
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, PARAMS_SIZE)
                    .putMat4f(invViewProj)
                    .putVec4(cx, cy, cz, radius)
                    .putVec4(or, og, ob, oa)
                    .putVec4(mr, mg, mb, ma)
                    .putVec4(ir, ig, ib, ia)
                    .putVec4(sr, sg, sb, sa)
                    .putVec4(bandWidth, fade, time, shimmer)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(paramsBuffer.slice(), data);
        }
    }

    private static boolean valid(RenderTarget target) {
        return target != null
                && target.width > 0
                && target.height > 0
                && target.getColorTexture() != null
                && target.getColorTextureView() != null
                && target.getDepthTexture() != null;
    }

    public void release() {
        if (paramsBuffer != null && !paramsBuffer.isClosed()) {
            paramsBuffer.close();
            paramsBuffer = null;
        }
        if (dummyVertexBuffer != null && !dummyVertexBuffer.isClosed()) {
            dummyVertexBuffer.close();
            dummyVertexBuffer = null;
        }
    }
}