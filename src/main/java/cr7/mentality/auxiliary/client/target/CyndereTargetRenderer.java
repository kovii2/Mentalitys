package cr7.mentality.auxiliary.client.target;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.auxiliary.render.impl.particles.ParticlesWorldRenderer.Sprite;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static cr7.mentality.IMinecraft.mc;

public final class CyndereTargetRenderer {

    public static final Identifier GLOW_RECT_TEXTURE = Identifier.fromNamespaceAndPath("mentality", "textures/generated/cyndere.png");
    private static final int UNIFORM_SIZE = new Std140SizeCalculator().putVec4().get();
    private static final int BARS_COUNT = 7;
    private static final BindGroupLayout IMAGE_LAYOUT = BindGroupLayout.builder()
            .withSampler("texSampler")
            .withUniform("params", UniformType.UNIFORM_BUFFER)
            .build();

    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/world/cyndere"))
            .withVertexShader(Identifier.fromNamespaceAndPath("mentality", "core/image_target"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("mentality", "core/image_target"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(IMAGE_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(Optional.empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private final TargetDeathDissolve deathDissolve = new TargetDeathDissolve();
    private final List<Sprite> cachedSprites = new ArrayList<>();
    private GpuBuffer paramsBuffer;
    private DynamicTexture generatedTexture;
    private LivingEntity lastTarget;
    private float appearProgress = 0.0F;
    private float disperseProgress = 0.0F;
    private boolean isDispersing = false;
    private float hitAnimation = 0.0F;
    private int lastHurtTime = 0;
    private long lastFrameTime = 0L;
    private Vec3 lastTargetPos = Vec3.ZERO;
    private float lastBbWidth = 0.6F;
    private float lastBbHeight = 1.8F;

    public void render(LivingEntity activeTarget, float tickDelta, int baseColor) {
        if (mc == null || mc.player == null || mc.level == null || mc.gameRenderer == null) {
            reset();
            return;
        }

        long now = System.currentTimeMillis();
        if (this.lastTarget != null && (!this.lastTarget.isAlive() || this.lastTarget.isDeadOrDying() || this.lastTarget.getHealth() <= 0.0F)) {
            this.deathDissolve.burst(this.cachedSprites, this.lastTarget, baseColor, now);
            this.cachedSprites.clear();
            this.lastTarget = null;
            this.appearProgress = 0.0F;
            this.isDispersing = false;
        }

        if (this.deathDissolve.hasActive()) {
            this.deathDissolve.render(tickDelta, now);
        }

        updateAnimation(activeTarget, tickDelta);

        if (this.appearProgress <= 0.01F && !this.isDispersing) {
            return;
        }

        Camera camera = mc.gameRenderer.mainCamera();
        if (camera == null || !camera.isInitialized()) {
            return;
        }

        ensureRectTexture();

        Vec3 position = this.lastTargetPos;
        double yCenter = this.lastBbHeight * 0.52D;

        Matrix4f pose = Render3DUtil.buildBillboardPose(camera, position, yCenter, 0.0F);

        renders(mc, camera, pose, position, yCenter, baseColor);
    }

    public void reset() {
        this.lastTarget = null;
        this.appearProgress = 0.0F;
        this.disperseProgress = 0.0F;
        this.isDispersing = false;
        this.hitAnimation = 0.0F;
        this.lastHurtTime = 0;
        this.lastFrameTime = 0L;
        this.cachedSprites.clear();
        this.deathDissolve.clear();
    }

    public boolean hasActive() {
        return this.appearProgress > 0.005F || this.isDispersing || this.deathDissolve.hasActive();
    }

    private void updateAnimation(LivingEntity activeTarget, float tickDelta) {
        long now = System.currentTimeMillis();
        float delta = lastFrameTime == 0L ? 0.016F : Math.min(100L, now - lastFrameTime) / 1000.0F;
        lastFrameTime = now;

        boolean hasTarget = valid(activeTarget);

        if (hasTarget) {
            this.lastTarget = activeTarget;
            this.lastTargetPos = Render3DUtil.interpolatedPosition(activeTarget, tickDelta);
            this.lastBbWidth = activeTarget.getBbWidth();
            this.lastBbHeight = activeTarget.getBbHeight();
            this.isDispersing = false;
            this.disperseProgress = 0.0F;
            this.appearProgress = Math.min(1.0F, this.appearProgress + delta * 5.0F);
            if (activeTarget.hurtTime > this.lastHurtTime && activeTarget.hurtTime >= 6) {
                this.hitAnimation = 1.0F;
            }
            this.lastHurtTime = activeTarget.hurtTime;
        } else {
            this.lastHurtTime = 0;

            if (this.lastTarget != null && !this.isDispersing) {
                this.isDispersing = true;
                this.disperseProgress = 0.0F;
            }

            if (this.isDispersing) {
                this.disperseProgress += delta * 3.5F;
                this.appearProgress = Math.max(0.0F, 1.0F - this.disperseProgress);
                if (this.disperseProgress >= 1.0F) {
                    this.isDispersing = false;
                    this.lastTarget = null;
                }
            } else {
                this.appearProgress = 0.0F;
            }
        }
        this.hitAnimation = Math.max(0.0F, this.hitAnimation - delta * 5.2F);
    }

    private void renders(Minecraft mc, Camera camera, Matrix4f pose, Vec3 targetPos, double yCenter, int color) {
        var renderTarget = mc.gameRenderer.mainRenderTarget();
        GpuTextureView colorView = renderTarget != null ? renderTarget.getColorTextureView() : null;
        if (colorView == null) return;

        AbstractTexture texture = mc.getTextureManager().getTexture(GLOW_RECT_TEXTURE);
        GpuTextureView textureView = texture != null ? texture.getTextureView() : null;
        if (textureView == null) return;

        ensureParamsBuffer();
        writeParams(color);

        MeshData mesh = buildMeshAndCache(camera, pose, targetPos, yCenter, color);
        GpuBuffer vertexBuffer = null;
        try {
            vertexBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "cyndere Vertics",
                    GpuBuffer.USAGE_VERTEX,
                    mesh.vertexBuffer()
            );

            GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "cendere Pass",
                    colorView,
                    Optional.empty()
            )) {
                pass.setPipeline(PIPELINE);
                pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                pass.setUniform("params", paramsBuffer);
                pass.bindTexture("texSampler", textureView, sampler);
                pass.setVertexBuffer(0, vertexBuffer.slice());
                pass.draw(mesh.drawState().vertexCount(), 1, 0, 0);
            }
        } finally {
            if (vertexBuffer != null) vertexBuffer.close();
            mesh.close();
        }
    }

    private MeshData buildMeshAndCache(Camera camera, Matrix4f pose, Vec3 targetPos, double yCenter, int color) {
        this.cachedSprites.clear();

        int totalQuads = BARS_COUNT * 2 + 1;
        BufferBuilder builder = new BufferBuilder(
                ByteBufferBuilder.exactlySized(totalQuads * 6 * DefaultVertexFormat.POSITION_TEX.getVertexSize()),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_TEX
        );

        float halfWidth = this.lastBbWidth * 0.5F;
        float widthScale = (this.lastBbWidth < 1.0F) ? 0.95F : (this.lastBbWidth > 2.0F ? 1.25F : 1.0F);
        float baseDistance = (halfWidth + 0.13F) * widthScale;
        float compression = (this.hitAnimation * 0.12F * widthScale);
        float currentDistance = baseDistance - compression;
        float flyOffset = (1.0F - this.appearProgress) * 0.40F + (this.isDispersing ? this.disperseProgress * 0.85F : 0.0F);
        float barHeight = 0.018F * widthScale;
        float barSpacing = 0.042F * widthScale;
        float barLength = 0.18F * widthScale;
        float chevronIndent = 0.11F * widthScale;
        int mid = (BARS_COUNT - 1) / 2;
        double radYaw = Math.toRadians(camera.yRot());
        double rightX = -Math.cos(radYaw);
        double rightZ = -Math.sin(radYaw);
        Vec3 centerWorld = targetPos.add(0.0D, yCenter, 0.0D);
        for (int i = 0; i < BARS_COUNT; i++) {
            float y = (i - mid) * barSpacing;

            float normDist = Math.abs(i - mid) / (float) mid;
            float curve = (float) Math.cos(normDist * (Math.PI / 2.0D));
            float tipOffset = curve * chevronIndent;

            float leftInnerX = -currentDistance + tipOffset - flyOffset;
            float leftOuterX = leftInnerX - barLength;
            addQuad(builder, pose, leftOuterX, y - barHeight / 2.0F, leftInnerX, y + barHeight / 2.0F);

            float rightInnerX = currentDistance - tipOffset + flyOffset;
            float rightOuterX = rightInnerX + barLength;
            addQuad(builder, pose, rightInnerX, y - barHeight / 2.0F, rightOuterX, y + barHeight / 2.0F);

            float leftMidX = (leftInnerX + leftOuterX) * 0.5F;
            float rightMidX = (rightInnerX + rightOuterX) * 0.5F;

            this.cachedSprites.add(new Sprite(centerWorld.add(rightX * leftMidX, y, rightZ * leftMidX), barHeight * 1.5F, color));
            this.cachedSprites.add(new Sprite(centerWorld.add(rightX * rightMidX, y, rightZ * rightMidX), barHeight * 1.5F, color));
        }

        float underlineY = (-(mid + 1.15F) * barSpacing) - (this.isDispersing ? this.disperseProgress * 0.2F : 0.0F);
        float underlineHalfWidth = (0.11F * widthScale) * Math.min(1.0F, this.appearProgress * 1.25F);
        float underlineHeight = barHeight * 0.95F;

        addQuad(builder, pose, -underlineHalfWidth, underlineY - underlineHeight / 2.0F, underlineHalfWidth, underlineY + underlineHeight / 2.0F);
        this.cachedSprites.add(new Sprite(centerWorld.add(0.0D, underlineY, 0.0D), underlineHeight * 1.5F, color));

        return builder.buildOrThrow();
    }

    private void addQuad(BufferBuilder builder, Matrix4f pose, float x0, float y0, float x1, float y1) {
        builder.addVertex(pose, x0, y0, 0.0F).setUv(0.0F, 1.0F);
        builder.addVertex(pose, x1, y0, 0.0F).setUv(1.0F, 1.0F);
        builder.addVertex(pose, x0, y1, 0.0F).setUv(0.0F, 0.0F);

        builder.addVertex(pose, x1, y0, 0.0F).setUv(1.0F, 1.0F);
        builder.addVertex(pose, x1, y1, 0.0F).setUv(1.0F, 0.0F);
        builder.addVertex(pose, x0, y1, 0.0F).setUv(0.0F, 0.0F);
    }

    private void ensureRectTexture() {
        if (this.generatedTexture != null) return;

        int w = 64;
        int h = 16;
        NativeImage image = new NativeImage(NativeImage.Format.RGBA, w, h, false);

        for (int y = 0; y < h; y++) {
            float ny = ((y + 0.5F) / (float) h) * 2.0F - 1.0F;
            float distY = Math.abs(ny);

            float glowY = Mth.clamp(1.0F - distY * distY, 0.0F, 1.0F);

            for (int x = 0; x < w; x++) {
                float edgeFactorX = 1.0F;
                if (x == 0 || x == w - 1) {
                    edgeFactorX = 0.65F;
                }

                int a = (int) (glowY * edgeFactorX * 255.0F);
                int pixel = (a << 24) | 0x00FFFFFF;

                image.setPixel(x, y, pixel);
            }
        }

        this.generatedTexture = new DynamicTexture(() -> "cyndere", image);
        this.generatedTexture.upload();
        mc.getTextureManager().register(GLOW_RECT_TEXTURE, this.generatedTexture);
    }

    private void ensureParamsBuffer() {
        if (paramsBuffer == null) {
            paramsBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "cyndere UBO",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    UNIFORM_SIZE
            );
        }
    }

    private void writeParams(int color) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            float r = ((color >> 16) & 0xFF) / 255.0F;
            float g = ((color >> 8) & 0xFF) / 255.0F;
            float b = (color & 0xFF) / 255.0F;

            float currentAlpha = (((color >> 24) & 0xFF) / 255.0F) * this.appearProgress;
            float hitGlow = this.hitAnimation * 0.45F;
            r = Math.min(1.0F, r + hitGlow);
            g = Math.min(1.0F, g + hitGlow);
            b = Math.min(1.0F, b + hitGlow);

            ByteBuffer data = Std140Builder.onStack(stack, UNIFORM_SIZE)
                    .putVec4(r, g, b, currentAlpha)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(paramsBuffer.slice(), data);
        }
    }

    public void release() {
        reset();
        if (this.paramsBuffer != null) {
            this.paramsBuffer.close();
            this.paramsBuffer = null;
        }
        if (this.generatedTexture != null) {
            this.generatedTexture.close();
            this.generatedTexture = null;
        }
        this.deathDissolve.clear();
        this.cachedSprites.clear();
    }

    private static boolean valid(LivingEntity entity) {
        return entity != null && entity.isAlive() && !entity.isRemoved();
    }
}