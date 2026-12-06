package cr7.mentality.kitty.module.impl.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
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
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.BlockBreakEvent;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;


public final class Highlighter extends Module {

    public static Highlighter INSTANCE;

    private static final float SIN_45 = (float) Math.sin(Math.PI / 4.0D);

    private static final RenderPipeline PIPELINE_NORMAL = createPipeline(CompareOp.GREATER_THAN_OR_EQUAL);
    private static final RenderPipeline PIPELINE_THROUGH = createPipeline(CompareOp.ALWAYS_PASS);

    private static RenderPipeline createPipeline(CompareOp depthCompare) {
        return RenderPipeline.builder()
                .withLocation(Identifier.parse("mentality:pipeline/world/highlighter_" + depthCompare.name().toLowerCase()))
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

    public final CheckBox crystals = checkbox("Crystals", true);
    public final CheckBox blocks = checkbox("Broken Blocks", true);
    public final CheckBox throughWalls = checkbox("Through Walls", true);

    public final CheckBox themeColor = checkbox("Color From Theme", false);
    public final ColorSetting color = color("Color", ColorUtil.rgba(255, 60, 215, 255)).visible(() -> !themeColor.getValue());

    public final SliderSetting duration = slider("Duration", 1.4F, 0.4F, 3.5F, 0.1F);
    public final SliderSetting floatHeight = slider("Fly Height", 0.9F, 0.1F, 2.5F, 0.05F);
    public final SliderSetting scale = slider("Scale", 1.0F, 0.5F, 1.5F, 0.05F);

    private final List<CrystalGhost> crystalGhosts = new ArrayList<>();
    private final List<BlockGhost> blockGhosts = new ArrayList<>();
    private GpuBuffer vertexBuffer;

    public Highlighter() {
        super("Highlighter", "Подсветка разрушений", Category.RENDER);sub("World");
        INSTANCE = this;
    }

    public int getColor() {
        return this.themeColor.getValue() ? Theme.getAccentColor() : this.color.getValue();
    }

    @Override
    public void onDisable() {
        this.crystalGhosts.clear();
        this.blockGhosts.clear();
        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (!isEnabled() || !crystals.getValue()) return;
        if (event.getTarget() instanceof EndCrystal crystal) {
            Vec3 center = crystal.position().add(0, crystal.getBbHeight() * 0.5, 0);
            this.crystalGhosts.add(new CrystalGhost(
                    center,
                    crystal.time,
                    this.duration.getValue(),
                    this.floatHeight.getValue(),
                    this.scale.getValue(),
                    this.getColor()
            ));
        }
    }

    @EventTarget
    public void onBlockBreak(BlockBreakEvent event) {
        if (!isEnabled() || !blocks.getValue()) return;
        BlockPos pos = event.getPos();
        if (pos == null) return;

        BlockState state = event.getState();
        if (state == null && mc.level != null) {
            state = mc.level.getBlockState(pos);
        }

        List<AABB> boxes = new ArrayList<>();
        if (state != null && !state.isAir() && mc.level != null) {
            try {
                VoxelShape shape = state.getShape(mc.level, pos);
                if (!shape.isEmpty()) {
                    for (AABB localBox : shape.toAabbs()) {
                        boxes.add(localBox.move(pos.getX(), pos.getY(), pos.getZ()));
                    }
                }
            } catch (Exception ignored) {}
        }

        if (boxes.isEmpty()) {
            boxes.add(new AABB(pos));
        }

        this.blockGhosts.add(new BlockGhost(
                boxes,
                this.duration.getValue(),
                this.floatHeight.getValue(),
                this.scale.getValue(),
                this.getColor()
        ));
    }

    @EventTarget
    public void onRender(LevelRenderEvent event) {
        if (!isEnabled() || (this.crystalGhosts.isEmpty() && this.blockGhosts.isEmpty())) return;
        if (mc.player == null || mc.gameRenderer == null) return;

        float dt = event.getDeltaTracker() != null ? event.getDeltaTracker().getGameTimeDeltaTicks() : 1.0F;
        float actualDt = Math.max(0.001F, Math.min(0.05F, dt * 0.05F));

        this.crystalGhosts.removeIf(c -> c.update(actualDt));
        this.blockGhosts.removeIf(b -> b.update(actualDt));

        if (this.crystalGhosts.isEmpty() && this.blockGhosts.isEmpty()) return;

        var target = mc.gameRenderer.mainRenderTarget();
        if (target == null || target.getColorTextureView() == null || target.getDepthTextureView() == null) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cameraPos = camera.position();
        Matrix4f viewPose = Render3DUtil.cameraViewPose(camera);

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(Math.max((this.crystalGhosts.size() * 1500 + this.blockGhosts.size() * 400) * DefaultVertexFormat.POSITION_COLOR.getVertexSize(), 16384)),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int drawnVertices = 0;

        for (CrystalGhost crystal : this.crystalGhosts) {
            float progress = crystal.getProgress();
            float easeUp = 1.0F - (float) Math.pow(1.0F - progress, 2.5);
            double curY = crystal.pos.y + crystal.floatHeight * easeUp;
            Vec3 center = new Vec3(crystal.pos.x, curY, crystal.pos.z);

            float alpha = progress > 0.55F ? (1.0F - ((progress - 0.55F) / 0.45F)) : 1.0F;
            if (alpha <= 0.01F) continue;

            drawnVertices += renderGlowingCrystal(builder, center, crystal.scale, crystal.rotationTime, crystal.color, alpha, cameraPos, viewPose);
        }

        for (BlockGhost block : this.blockGhosts) {
            float progress = block.getProgress();
            float easeUp = 1.0F - (float) Math.pow(1.0F - progress, 2.5);
            double yOffset = block.floatHeight * easeUp;

            float alpha = progress > 0.55F ? (1.0F - ((progress - 0.55F) / 0.45F)) : 1.0F;
            if (alpha <= 0.01F) continue;

            int cFace = applyShade(block.color, 1.0F, alpha * 0.12F);
            int cHalo = applyShade(block.color, 1.6F, alpha * 0.40F);
            int cNeon = applyShade(block.color, 2.6F, alpha * 0.90F);
            int cWhite = ColorUtil.rgba(255, 255, 255, (int) (255 * alpha));

            for (AABB bb : block.boxes) {
                AABB shifted = bb.move(0, yOffset, 0);
                drawnVertices += renderBlockBox(builder, shifted, block.scale, cFace, cHalo, cNeon, cWhite, cameraPos, viewPose);
            }
        }

        if (drawnVertices == 0) return;

        MeshData meshData = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = meshData.vertexBuffer();
            int remainingBytes = vertexData.remaining();
            ensureVertexCapacity(remainingBytes);
            device.createCommandEncoder().writeToBuffer(this.vertexBuffer.slice(0, remainingBytes), vertexData);

            RenderPipeline pipeline = this.throughWalls.getValue() ? PIPELINE_THROUGH : PIPELINE_NORMAL;

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality Highlighter Pass",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(pipeline);
                pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                pass.setVertexBuffer(0, this.vertexBuffer.slice(0, remainingBytes));
                pass.draw(drawnVertices, 1, 0, 0);
            }
        } finally {
            meshData.close();
        }
    }

    private static int renderGlowingCrystal(BufferBuilder builder, Vec3 center, float scale, float rotTime,
                                            int baseColor, float alpha, Vec3 cameraPos, Matrix4f viewPose) {
        int v = 0;
        float rot = rotTime * 3.0F;

        int cGlass = applyShade(baseColor, 1.0F, alpha * 0.02F);
        int cHalo = applyShade(baseColor, 1.5F, alpha * 0.35F);
        int cNeon = applyShade(baseColor, 2.8F, alpha * 0.90F);
        int cWhite = ColorUtil.rgba(255, 255, 255, (int) (255 * alpha));
        Matrix4f m1 = new Matrix4f()
                .rotateY((float) Math.toRadians(rot))
                .rotate(new Quaternionf().setAngleAxis((float) Math.toRadians(60.0F), SIN_45, 0.0F, SIN_45));
        v += renderWireCube(builder, center, 0.98F * scale, m1, cGlass, cHalo, cNeon, cWhite, cameraPos, viewPose);
        Matrix4f m2 = new Matrix4f(m1)
                .rotate(new Quaternionf().setAngleAxis((float) Math.toRadians(60.0F), SIN_45, 0.0F, SIN_45))
                .rotateY((float) Math.toRadians(rot * 1.25F));
        v += renderWireCube(builder, center, 0.78F * scale, m2, cGlass, cHalo, cNeon, cWhite, cameraPos, viewPose);

        Matrix4f m3 = new Matrix4f()
                .rotateY((float) Math.toRadians(-rot * 1.5F))
                .rotate(new Quaternionf().setAngleAxis((float) Math.toRadians(45.0F), 0.0F, 0.0F, 1.0F));
        v += renderGlowingOctahedron(builder, center, 0.44F * scale, m3, cHalo, cNeon, cWhite, cameraPos, viewPose);

        return v;
    }

    private static int renderWireCube(BufferBuilder builder, Vec3 center, float size, Matrix4f rotMatrix,
                                      int cGlass, int cHalo, int cNeon, int cWhite, Vec3 cameraPos, Matrix4f viewPose) {
        float h = size * 0.5F;
        Vector3f[] baseCorners = new Vector3f[]{
                new Vector3f(-h, -h, -h), new Vector3f(h, -h, -h),
                new Vector3f(h, -h, h),   new Vector3f(-h, -h, h),
                new Vector3f(-h, h, -h),  new Vector3f(h, h, -h),
                new Vector3f(h, h, h),    new Vector3f(-h, h, h)
        };

        Vector4f[] p = new Vector4f[8];
        for (int i = 0; i < 8; i++) {
            p[i] = new Vector4f(baseCorners[i], 1.0F);
            rotMatrix.transform(p[i]);
            Vec3 world = center.add(p[i].x, p[i].y, p[i].z);
            Vector4f view = Render3DUtil.toViewSpace(world, cameraPos, viewPose);
            p[i].set(view.x, view.y, view.z, 1.0F);
        }

        int v = 0;
        if (cGlass != 0) {
            v += addQuad(builder, p[0], p[1], p[2], p[3], cGlass);
            v += addQuad(builder, p[4], p[7], p[6], p[5], cGlass);
            v += addQuad(builder, p[0], p[4], p[5], p[1], cGlass);
            v += addQuad(builder, p[2], p[6], p[7], p[3], cGlass);
            v += addQuad(builder, p[3], p[7], p[4], p[0], cGlass);
            v += addQuad(builder, p[1], p[5], p[6], p[2], cGlass);
        }

        int[][] edges = {
                {0,1}, {1,2}, {2,3}, {3,0},
                {4,5}, {5,6}, {6,7}, {7,4},
                {0,4}, {1,5}, {2,6}, {3,7}
        };

        for (int[] e : edges) {
            v += addGlowLine(builder, p[e[0]], p[e[1]], cHalo, cNeon, cWhite);
        }

        return v;
    }

    private static int renderGlowingOctahedron(BufferBuilder builder, Vec3 center, float radius, Matrix4f rotMatrix,
                                               int cHalo, int cNeon, int cWhite, Vec3 cameraPos, Matrix4f viewPose) {
        float r = radius * 0.72F;
        float h = radius;

        Vector3f[] baseCorners = new Vector3f[]{
                new Vector3f(0, h, 0),
                new Vector3f(0, -h, 0),
                new Vector3f(r, 0, 0),
                new Vector3f(-r, 0, 0),
                new Vector3f(0, 0, r),
                new Vector3f(0, 0, -r)
        };

        Vector4f[] p = new Vector4f[6];
        for (int i = 0; i < 6; i++) {
            p[i] = new Vector4f(baseCorners[i], 1.0F);
            rotMatrix.transform(p[i]);
            Vec3 world = center.add(p[i].x, p[i].y, p[i].z);
            Vector4f view = Render3DUtil.toViewSpace(world, cameraPos, viewPose);
            p[i].set(view.x, view.y, view.z, 1.0F);
        }

        int v = 0;
        int[][] edges = {
                {0,2}, {0,3}, {0,4}, {0,5},
                {1,2}, {1,3}, {1,4}, {1,5},
                {2,4}, {4,3}, {3,5}, {5,2}
        };

        for (int[] e : edges) {
            v += addGlowLine(builder, p[e[0]], p[e[1]], cHalo, cNeon, cWhite);
        }

        return v;
    }

    private static int renderBlockBox(BufferBuilder builder, AABB bb, float scaleFactor,
                                      int cFace, int cHalo, int cNeon, int cWhite, Vec3 cameraPos, Matrix4f viewPose) {
        Vec3 center = bb.getCenter();
        double hw = (bb.maxX - bb.minX) * 0.5 * scaleFactor;
        double hh = (bb.maxY - bb.minY) * 0.5 * scaleFactor;
        double hd = (bb.maxZ - bb.minZ) * 0.5 * scaleFactor;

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
        v += addQuad(builder, p[0], p[1], p[2], p[3], cFace);
        v += addQuad(builder, p[4], p[7], p[6], p[5], cFace);
        v += addQuad(builder, p[0], p[4], p[5], p[1], cFace);
        v += addQuad(builder, p[2], p[6], p[7], p[3], cFace);
        v += addQuad(builder, p[3], p[7], p[4], p[0], cFace);
        v += addQuad(builder, p[1], p[5], p[6], p[2], cFace);

        int[][] edges = {
                {0,1}, {1,2}, {2,3}, {3,0},
                {4,5}, {5,6}, {6,7}, {7,4},
                {0,4}, {1,5}, {2,6}, {3,7}
        };

        for (int[] e : edges) {
            v += addGlowLine(builder, p[e[0]], p[e[1]], cHalo, cNeon, cWhite);
        }

        return v;
    }
    private static int addGlowLine(BufferBuilder builder, Vector4f a, Vector4f b, int cHalo, int cNeon, int cWhite) {
        int v = 0;
        v += addLine(builder, a, b, 0.016F, cHalo);
        v += addLine(builder, a, b, 0.008F, cNeon);
        v += addLine(builder, a, b, 0.0028F, cWhite);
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

    private void ensureVertexCapacity(int byteSize) {
        if (this.vertexBuffer != null && this.vertexBuffer.size() >= byteSize) return;
        if (this.vertexBuffer != null) this.vertexBuffer.close();
        int capacity = Math.max(byteSize + byteSize / 2, 64 * 1024);
        this.vertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "Highlighter Vertex Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                capacity
        );
    }

    private static class CrystalGhost {
        public final Vec3 pos;
        public float rotationTime;
        public final float maxLife, floatHeight, scale;
        public final int color;
        public float life = 0.0F;

        public CrystalGhost(Vec3 pos, int initialTime, float maxLife, float floatHeight, float scale, int color) {
            this.pos = pos;
            this.rotationTime = initialTime;
            this.maxLife = maxLife;
            this.floatHeight = floatHeight;
            this.scale = scale;
            this.color = color;
        }

        public boolean update(float dt) {
            this.life += dt;
            this.rotationTime += dt * 25.0F;
            return this.life >= this.maxLife;
        }

        public float getProgress() {
            return Math.min(1.0F, this.life / this.maxLife);
        }
    }

    private static class BlockGhost {
        public final List<AABB> boxes;
        public final float maxLife, floatHeight, scale;
        public final int color;
        public float life = 0.0F;

        public BlockGhost(List<AABB> boxes, float maxLife, float floatHeight, float scale, int color) {
            this.boxes = boxes;
            this.maxLife = maxLife;
            this.floatHeight = floatHeight;
            this.scale = scale;
            this.color = color;
        }

        public boolean update(float dt) {
            this.life += dt;
            return this.life >= this.maxLife;
        }

        public float getProgress() {
            return Math.min(1.0F, this.life / this.maxLife);
        }
    }
}