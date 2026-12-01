package cr7.mentality.auxiliary.render.world.module;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import cr7.mentality.kitty.module.impl.render.BlockHighlight;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.auxiliary.render.pipline.PiplinePost;
import cr7.mentality.auxiliary.render.pipline.Post;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

import static cr7.mentality.IMinecraft.mc;

public final class BlockHighlightRenderer {
    private static final float BOX_EPSILON = 0.002F;
    private static final int TRANSFORM_SIZE = new Std140SizeCalculator().putMat4f().get();
    private static final int STYLE_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().get();
    private static final RenderPipeline PIPELINE_DEFAULT_NORMAL = createDefaultPipeline(CompareOp.GREATER_THAN_OR_EQUAL);
    private static final RenderPipeline PIPELINE_DEFAULT_THROUGH = createDefaultPipeline(CompareOp.ALWAYS_PASS);

    private static RenderPipeline createDefaultPipeline(CompareOp depthCompare) {
        return RenderPipeline.builder()
                .withLocation(Identifier.parse("mentality:pipeline/world/block_highlight_" + depthCompare.name().toLowerCase()))
                .withVertexShader(Identifier.parse("mentality:core/lines"))
                .withFragmentShader(Identifier.parse("mentality:core/lines"))
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
                .withDepthStencilState(new DepthStencilState(depthCompare, false))
                .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withCull(false)
                .build();
    }

    private final GpuBuffer transformUniforms = uniformBuffer("Block HighLight Transform UBO", TRANSFORM_SIZE);
    private final GpuBuffer styleUniforms = uniformBuffer("Block HighLight Style UBO", STYLE_SIZE);

    private BlockPos selectedPos;
    private BlockState selectedState;
    private long lastFrameNanos;

    private double currentX, currentY, currentZ;
    private float alpha = 0.0F;
    private boolean hasTarget = false;

    private List<AABB> currentBoxes = Collections.emptyList();
    private AABB currentBounds = new AABB(0, 0, 0, 1, 1, 1);
    private GpuBuffer cachedVertexBuffer;
    private int cachedVertexCount;

    private GpuBuffer defaultVertexBuffer;

    public void render(BlockHighlight module, CameraRenderState cameraState) {
        long now = System.nanoTime();
        float deltaSeconds = (this.lastFrameNanos == 0L) ? 0.016F : Math.min(0.1F, (float) ((now - this.lastFrameNanos) / 1.0E9D));
        this.lastFrameNanos = now;

        boolean validHit = mc.level != null
                && mc.gameRenderer != null
                && cameraState != null
                && cameraState.initialized
                && (mc.hitResult instanceof BlockHitResult hit)
                && hit.getType() == HitResult.Type.BLOCK;

        BlockPos blockPos = validHit ? ((BlockHitResult) mc.hitResult).getBlockPos() : null;
        BlockState state = (validHit && blockPos != null) ? mc.level.getBlockState(blockPos) : null;

        if (state != null && state.isAir()) {
            validHit = false;
        }

        float animSpeed = module.animationSpeed.getValue();
        float factor = 1.0F - (float) Math.exp(-animSpeed * deltaSeconds);

        if (validHit) {
            this.alpha += (1.0F - this.alpha) * factor;

            if (!this.hasTarget || this.alpha < 0.05F) {
                this.currentX = blockPos.getX();
                this.currentY = blockPos.getY();
                this.currentZ = blockPos.getZ();
                this.hasTarget = true;
            } else {
                this.currentX += (blockPos.getX() - this.currentX) * factor;
                this.currentY += (blockPos.getY() - this.currentY) * factor;
                this.currentZ += (blockPos.getZ() - this.currentZ) * factor;
            }

            boolean selectionChanged = !blockPos.equals(this.selectedPos);
            if (selectionChanged || state != this.selectedState || this.cachedVertexBuffer == null) {
                this.selectedPos = blockPos.immutable();
                this.selectedState = state;
                rebuildMesh(mc, blockPos, state);
            }
        } else {
            this.alpha += (0.0F - this.alpha) * factor;
            if (this.alpha <= 0.005F) {
                this.hasTarget = false;
                resetSelection();
                return;
            }
        }

        if (this.currentBoxes.isEmpty()) {
            return;
        }

        var target = mc.gameRenderer.mainRenderTarget();
        if (target == null || target.getColorTextureView() == null || target.getDepthTextureView() == null) {
            return;
        }

        if (BlockHighlight.VARIANT_DEFAULT.equals(module.modes.getValue())) {
            renderDefault(module, target);
            return;
        }

        if (this.cachedVertexBuffer == null || this.cachedVertexCount == 0) {
            return;
        }

        Matrix4f projection = Render3DUtil.levelProjectionCopy();
        if (projection == null) {
            return;
        }

        Matrix4f modelViewProjection = projection
                .mul(cameraState.viewRotationMatrix)
                .translate(
                        (float) (this.currentX - cameraState.pos.x() + 0.5D),
                        (float) (this.currentY - cameraState.pos.y() + 0.5D),
                        (float) (this.currentZ - cameraState.pos.z() + 0.5D)
                )
                .translate(-0.5F, -0.5F, -0.5F);

        writeUniforms(module, modelViewProjection, target.width, target.height, this.alpha);

        RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Block HighLight",
                target.getColorTextureView(),
                Optional.empty(),
                target.getDepthTextureView(),
                OptionalDouble.empty()
        );

        try {
            pass.setPipeline(pipeline(module));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("BlockHighLightTransform", this.transformUniforms);
            pass.setUniform("BlockHighLightStyle", this.styleUniforms);
            pass.setVertexBuffer(0, this.cachedVertexBuffer.slice());
            pass.draw(this.cachedVertexCount, 1, 0, 0);
        } finally {
            pass.close();
        }
    }

    private void renderDefault(BlockHighlight module, com.mojang.blaze3d.pipeline.RenderTarget target) {
        Camera camera = mc.gameRenderer.mainCamera();
        if (camera == null) return;

        Vec3 cameraPos = camera.position();
        Matrix4f viewPose = Render3DUtil.cameraViewPose(camera);

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(Math.max(this.currentBoxes.size() * 1200 * DefaultVertexFormat.POSITION_COLOR.getVertexSize(), 8192)),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int color = module.getColors();
        float glow = module.glowIntensity.getValue();
        float fAlpha = module.fillAlpha.getValue() * this.alpha;
        boolean hasEdgeGlow = module.edgeGlow.getValue();

        int cFace = applyShade(color, 1.0F, fAlpha);
        int cHalo = hasEdgeGlow ? applyShade(color, 1.5F, this.alpha * 0.35F * glow) : 0;
        int cNeon = applyShade(color, 2.5F, this.alpha * 0.85F * glow);
        int cWhite = hasEdgeGlow ? ColorUtil.rgba(255, 255, 255, (int) Mth.clamp(255 * this.alpha * 0.9F * glow, 0, 255)) : 0;

        int drawnVertices = 0;
        for (AABB localBox : this.currentBoxes) {
            AABB worldBox = localBox.move(this.currentX, this.currentY, this.currentZ);
            drawnVertices += renderGlowBox(builder, worldBox, cFace, cHalo, cNeon, cWhite, hasEdgeGlow, cameraPos, viewPose);
        }

        if (drawnVertices == 0) return;

        MeshData meshData = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = meshData.vertexBuffer();
            int remainingBytes = vertexData.remaining();
            ensureDefaultVertexCapacity(remainingBytes);
            device.createCommandEncoder().writeToBuffer(this.defaultVertexBuffer.slice(0, remainingBytes), vertexData);

            RenderPipeline pipeline = module.ignoreDepth.getValue() ? PIPELINE_DEFAULT_THROUGH : PIPELINE_DEFAULT_NORMAL;

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "Block HighLight Default Pass",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(pipeline);
                pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                pass.setVertexBuffer(0, this.defaultVertexBuffer.slice(0, remainingBytes));
                pass.draw(drawnVertices, 1, 0, 0);
            }
        } finally {
            meshData.close();
        }
    }

    private static int renderGlowBox(BufferBuilder builder, AABB bb,
                                     int cFace, int cHalo, int cNeon, int cWhite, boolean hasEdgeGlow,
                                     Vec3 cameraPos, Matrix4f viewPose) {
        Vec3 center = bb.getCenter();
        double hw = (bb.maxX - bb.minX) * 0.5;
        double hh = (bb.maxY - bb.minY) * 0.5;
        double hd = (bb.maxZ - bb.minZ) * 0.5;

        Vector3f[] baseCorners = new Vector3f[]{
                new Vector3f((float)(center.x - hw), (float)(center.y - hh), (float)(center.z - hd)),
                new Vector3f((float)(center.x + hw), (float)(center.y - hh), (float)(center.z - hd)),
                new Vector3f((float)(center.x + hw), (float)(center.y - hh), (float)(center.z + hd)),
                new Vector3f((float)(center.x - hw), (float)(center.y - hh), (float)(center.z + hd)),
                new Vector3f((float)(center.x - hw), (float)(center.y + hh), (float)(center.z - hd)),
                new Vector3f((float)(center.x + hw), (float)(center.y + hh), (float)(center.z - hd)),
                new Vector3f((float)(center.x + hw), (float)(center.y + hh), (float)(center.z + hd)),
                new Vector3f((float)(center.x - hw), (float)(center.y + hh), (float)(center.z + hd))
        };

        Vector4f[] p = new Vector4f[8];
        for (int i = 0; i < 8; i++) {
            Vec3 world = new Vec3(baseCorners[i].x, baseCorners[i].y, baseCorners[i].z);
            Vector4f view = Render3DUtil.toViewSpace(world, cameraPos, viewPose);
            p[i] = new Vector4f(view.x, view.y, view.z, 1.0F);
        }

        int v = 0;
        if (cFace != 0) {
            v += addQuad(builder, p[0], p[1], p[2], p[3], cFace);
            v += addQuad(builder, p[4], p[7], p[6], p[5], cFace);
            v += addQuad(builder, p[0], p[4], p[5], p[1], cFace);
            v += addQuad(builder, p[2], p[6], p[7], p[3], cFace);
            v += addQuad(builder, p[3], p[7], p[4], p[0], cFace);
            v += addQuad(builder, p[1], p[5], p[6], p[2], cFace);
        }

        int[][] edges = {
                {0,1}, {1,2}, {2,3}, {3,0},
                {4,5}, {5,6}, {6,7}, {7,4},
                {0,4}, {1,5}, {2,6}, {3,7}
        };

        for (int[] e : edges) {
            if (hasEdgeGlow) {
                v += addLine(builder, p[e[0]], p[e[1]], 0.018F, cHalo);
                v += addLine(builder, p[e[0]], p[e[1]], 0.009F, cNeon);
                v += addLine(builder, p[e[0]], p[e[1]], 0.0035F, cWhite);
            } else {
                v += addLine(builder, p[e[0]], p[e[1]], 0.008F, cNeon);
            }
        }

        return v;
    }

    private static int addQuad(BufferBuilder builder, Vector4f v1, Vector4f v2, Vector4f v3, Vector4f v4, int color) {
        builder.addVertex(v1.x, v1.y, v1.z).setColor(color);
        builder.addVertex(v2.x, v2.y, v2.z).setColor(color);
        builder.addVertex(v3.x, v3.y, v3.z).setColor(color);
        builder.addVertex(v1.x, v1.y, v1.z).setColor(color);
        builder.addVertex(v3.x, v3.y, v3.z).setColor(color);
        builder.addVertex(v4.x, v4.y, v4.z).setColor(color);
        return 6;
    }

    private static int addLine(BufferBuilder builder, Vector4f a, Vector4f b, float width, int color) {
        if (color == 0) return 0;
        float dx = b.x - a.x;
        float dy = b.y - a.y;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.00001F) return 0;

        float avgDist = (float) (Math.hypot(a.x, a.y) + Math.abs(a.z) + Math.hypot(b.x, b.y) + Math.abs(b.z)) * 0.25F;
        float actualWidth = width * Math.max(0.7F, avgDist * 0.18F);

        float nx = -dy / len * actualWidth;
        float ny = dx / len * actualWidth;

        builder.addVertex(a.x + nx, a.y + ny, a.z).setColor(color);
        builder.addVertex(a.x - nx, a.y - ny, a.z).setColor(color);
        builder.addVertex(b.x - nx, b.y - ny, b.z).setColor(color);
        builder.addVertex(a.x + nx, a.y + ny, a.z).setColor(color);
        builder.addVertex(b.x - nx, b.y - ny, b.z).setColor(color);
        builder.addVertex(b.x + nx, b.y + ny, b.z).setColor(color);
        return 6;
    }

    private static int applyShade(int color, float shade, float alpha) {
        int r = Math.min(255, (int) (ColorUtil.red(color) * shade));
        int g = Math.min(255, (int) (ColorUtil.green(color) * shade));
        int b = Math.min(255, (int) (ColorUtil.blue(color) * shade));
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private void ensureDefaultVertexCapacity(int byteSize) {
        if (this.defaultVertexBuffer != null && this.defaultVertexBuffer.size() >= byteSize) return;
        if (this.defaultVertexBuffer != null) this.defaultVertexBuffer.close();
        int capacity = Math.max(byteSize + byteSize / 2, 64 * 1024);
        this.defaultVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "Block HighLight Default Vertex Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                capacity
        );
    }

    private void rebuildMesh(Minecraft mc, BlockPos blockPos, BlockState state) {
        releaseMesh();
        List<AABB> boxes = state.getShape(mc.level, blockPos).toAabbs();
        if (boxes.isEmpty()) {
            boxes = List.of(new AABB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
        }

        this.currentBoxes = boxes;

        AABB bounds = boxes.get(0);
        for (int i = 1; i < boxes.size(); i++) {
            bounds = bounds.minmax(boxes.get(i));
        }
        this.currentBounds = bounds;

        MeshData mesh = buildMesh(this.currentBoxes);
        if (mesh == null) {
            return;
        }

        try (mesh) {
            this.cachedVertexCount = mesh.drawState().vertexCount();
            this.cachedVertexBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "Block HighLight Vertices",
                    GpuBuffer.USAGE_VERTEX,
                    mesh.vertexBuffer()
            );
        }
    }

    private void releaseMesh() {
        if (this.cachedVertexBuffer != null) {
            this.cachedVertexBuffer.close();
            this.cachedVertexBuffer = null;
        }
        this.cachedVertexCount = 0;
        this.currentBoxes = Collections.emptyList();
    }

    public void resetSelection() {
        this.selectedPos = null;
        this.selectedState = null;
        this.lastFrameNanos = 0L;
        this.hasTarget = false;
        releaseMesh();
    }

    public void release() {
        resetSelection();
        this.transformUniforms.close();
        this.styleUniforms.close();
        if (this.defaultVertexBuffer != null) {
            this.defaultVertexBuffer.close();
            this.defaultVertexBuffer = null;
        }
    }

    private void writeUniforms(BlockHighlight module, Matrix4f modelViewProjection, int width, int height, float alpha) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer transform = Std140Builder.onStack(stack, TRANSFORM_SIZE)
                    .putMat4f(modelViewProjection)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(
                    this.transformUniforms.slice(),
                    transform
            );

            int tint = module.getColors();

            float cornerMode = 0.0F;
            if (module.modes.is(BlockHighlight.VARIANT_CORNERS)) {
                if (module.cornerStyle.is("Soft Glow")) {
                    cornerMode = 1.0F;
                } else if (module.cornerStyle.is("Corner Lines")) {
                    cornerMode = 2.0F;
                }
            }

            boolean isMultiBox = this.currentBoxes.size() > 1;

            ByteBuffer style = Std140Builder.onStack(stack, STYLE_SIZE)
                    .putVec4(ColorUtil.red(tint) / 255.0F, ColorUtil.green(tint) / 255.0F, ColorUtil.blue(tint) / 255.0F, alpha)
                    .putVec4(cornerMode, (float) height, Post.shaderTime() * module.shaderSpeed.getValue(), module.shaderIntensity.getValue())
                    .putVec4((float) this.currentBounds.minX, (float) this.currentBounds.minY, (float) this.currentBounds.minZ, isMultiBox ? -1.0F : 1.0F)
                    .putVec4((float) this.currentBounds.maxX, (float) this.currentBounds.maxY, (float) this.currentBounds.maxZ, (float) this.currentBoxes.size())
                    .get();

            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(
                    this.styleUniforms.slice(),
                    style
            );
        }
    }

    private RenderPipeline pipeline(BlockHighlight module) {
        boolean through = module.ignoreDepth.getValue();
        return switch (module.modes.getValue()) {
            case BlockHighlight.VARIANT_CORNERS -> through ? PiplinePost.BLOCK_HIGHLIGHT_CORNERS_THROUGH : PiplinePost.BLOCK_HIGHLIGHT_CORNERS;
            default -> through ? PiplinePost.BLOCK_HIGHLIGHT_DEEP_SPACE_THROUGH : PiplinePost.BLOCK_HIGHLIGHT_DEEP_SPACE;
        };
    }

    private MeshData buildMesh(List<AABB> boxes) {
        int vertexCount = boxes.size() * 36;
        if (vertexCount == 0) {
            return null;
        }

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(Math.max(256, vertexCount * DefaultVertexFormat.POSITION.getVertexSize())),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION
        );

        for (AABB box : boxes) {
            float minX = (float) box.minX - BOX_EPSILON;
            float minY = (float) box.minY - BOX_EPSILON;
            float minZ = (float) box.minZ - BOX_EPSILON;
            float maxX = (float) box.maxX + BOX_EPSILON;
            float maxY = (float) box.maxY + BOX_EPSILON;
            float maxZ = (float) box.maxZ + BOX_EPSILON;

            quad(builder, minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ);
            quad(builder, maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ);
            quad(builder, minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ);
            quad(builder, maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ);
            quad(builder, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, minX, maxY, minZ);
            quad(builder, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ);
        }
        return builder.buildOrThrow();
    }

    private void quad(BufferBuilder builder,
                      float x1, float y1, float z1,
                      float x2, float y2, float z2,
                      float x3, float y3, float z3,
                      float x4, float y4, float z4) {
        builder.addVertex(x1, y1, z1);
        builder.addVertex(x2, y2, z2);
        builder.addVertex(x3, y3, z3);

        builder.addVertex(x1, y1, z1);
        builder.addVertex(x3, y3, z3);
        builder.addVertex(x4, y4, z4);
    }

    private static GpuBuffer uniformBuffer(String label, int size) {
        return RenderSystem.getDevice().createBuffer(
                () -> label,
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                size
        );
    }
}