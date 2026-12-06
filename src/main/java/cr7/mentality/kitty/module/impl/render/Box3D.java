package cr7.mentality.kitty.module.impl.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render3D;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render3DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.sosiski.friend.FriendManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

public final class Box3D extends Module {

    public final MultiModeSetting targets = multiMode(
            "Отображать",
            List.of("Игроки", "Друзья", "Предметы", "Себя", "Остальные"),
            "Игроки", "Друзья", "Предметы", "Себя", "Остальные"
    );

    public final CheckBox outline = checkbox("Обводка ", true);
    public final SliderSetting outlineAlpha = slider("Прозрачность линий", 255.0F, 10.0F, 255.0F, 5.0F);
    public final SliderSetting lineWidth = slider("Толщина линий", 0.008F, 0.002F, 0.025F, 0.001F);
    public final CheckBox fill = checkbox("Заливка", false);
    public final SliderSetting fillAlpha = slider("Прозрачность заливки", 35.0F, 5.0F, 255.0F, 5.0F).visible(() -> fill.getValue());
    public final CheckBox throughWalls = checkbox("Сквозь стены", false);
    public final CheckBox themecolor = checkbox("Цвет от темы", true);
    public final ColorSetting customColor = color("Цвет", ColorUtil.rgba(255, 255, 255, 255))
            .visible(() -> !themecolor.getValue());
    public final ColorSetting friendColor = color("Цвет друзей", ColorUtil.rgba(100, 255, 100, 255))
            .visible(() -> targets.isEnabled("Друзья"));
    public final ColorSetting itemColor = color("Цвет предметов", ColorUtil.rgba(255, 200, 50, 255))
            .visible(() -> targets.isEnabled("Предметы"));
    public final ColorSetting othersColor = color("Цвет остальных", ColorUtil.rgba(255, 120, 120, 255))
            .visible(() -> targets.isEnabled("Остальные"));

    private static GpuBuffer boxVertexBuffer;
    private static GpuBuffer boxUniformBuffer;
    private static final int UBO_SIZE = new Std140SizeCalculator().putMat4f().get();

    public Box3D() {
        super("Box3D", "Бокси", Category.RENDER);
        sub("World");
    }

    @Override
    protected void onDisable() {
        if (boxVertexBuffer != null) {
            boxVertexBuffer.close();
            boxVertexBuffer = null;
        }
        if (boxUniformBuffer != null) {
            boxUniformBuffer.close();
            boxUniformBuffer = null;
        }
    }

    @EventTarget
    public void onRender3D(Render3DEvent event) {
        if (!isEnabled() || mc.level == null || mc.player == null || mc.gameRenderer == null) return;
        if (!this.outline.getValue() && !this.fill.getValue()) return;

        var target = mc.gameRenderer.mainRenderTarget();
        Matrix4f proj = Render3DUtil.levelProjectionCopy();
        if (target == null || target.getColorTextureView() == null || proj == null) return;

        float tickDelta = event.getDeltaTracker() != null
                ? event.getDeltaTracker().getGameTimeDeltaPartialTick(false)
                : 1.0F;

        boolean passThrough = this.throughWalls.getValue();
        float width = this.lineWidth.getValue();
        boolean doFill = this.fill.getValue();
        boolean doOutline = this.outline.getValue();

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(32768),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int totalFillVertices = 0;
        int totalLineVertices = 0;
        Vector4f[] v = new Vector4f[8];

        if (doFill) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!shouldRender(entity)) continue;
                if (!calculateBoxVertices(entity, tickDelta, v)) continue;

                int baseColor = getEntityColor(entity);
                int r = ColorUtil.red(baseColor);
                int g = ColorUtil.green(baseColor);
                int b = ColorUtil.blue(baseColor);
                int fCol = ((int) this.fillAlpha.getValue().floatValue() << 24) | (r << 16) | (g << 8) | b;

                totalFillVertices += addBoxFaces(builder, v, fCol);
            }
        }

        if (doOutline) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!shouldRender(entity)) continue;
                if (!calculateBoxVertices(entity, tickDelta, v)) continue;

                int baseColor = getEntityColor(entity);
                int r = ColorUtil.red(baseColor);
                int g = ColorUtil.green(baseColor);
                int b = ColorUtil.blue(baseColor);
                int outCol = ((int) this.outlineAlpha.getValue().floatValue() << 24) | (r << 16) | (g << 8) | b;

                totalLineVertices += Render3D.addViewLine(builder, v[0], v[1], width, outCol);
                totalLineVertices += Render3D.addViewLine(builder, v[1], v[2], width, outCol);
                totalLineVertices += Render3D.addViewLine(builder, v[2], v[3], width, outCol);
                totalLineVertices += Render3D.addViewLine(builder, v[3], v[0], width, outCol);

                totalLineVertices += Render3D.addViewLine(builder, v[4], v[5], width, outCol);
                totalLineVertices += Render3D.addViewLine(builder, v[5], v[6], width, outCol);
                totalLineVertices += Render3D.addViewLine(builder, v[6], v[7], width, outCol);
                totalLineVertices += Render3D.addViewLine(builder, v[7], v[4], width, outCol);

                totalLineVertices += Render3D.addViewLine(builder, v[0], v[4], width, outCol);
                totalLineVertices += Render3D.addViewLine(builder, v[1], v[5], width, outCol);
                totalLineVertices += Render3D.addViewLine(builder, v[2], v[6], width, outCol);
                totalLineVertices += Render3D.addViewLine(builder, v[3], v[7], width, outCol);
            }
        }

        int totalVertices = totalFillVertices + totalLineVertices;
        if (totalVertices == 0) return;

        MeshData mesh = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = mesh.vertexBuffer();
            int remaining = vertexData.remaining();
            ensureVertexCapacity(remaining);
            device.createCommandEncoder().writeToBuffer(boxVertexBuffer.slice(0, remaining), vertexData);

            ensureUniformCapacity();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer projData = Std140Builder.onStack(stack, UBO_SIZE).putMat4f(proj).get();
                device.createCommandEncoder().writeToBuffer(boxUniformBuffer.slice(), projData);
            }

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality Box3D Render",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                if (totalFillVertices > 0) {
                    pass.setPipeline(passThrough ? Render3D.PIPELINE_FILL_THROUGH : Render3D.PIPELINE_FILL_DEPTH);
                    pass.setUniform("Projection", boxUniformBuffer);
                    pass.setVertexBuffer(0, boxVertexBuffer.slice(0, remaining));
                    pass.draw(totalFillVertices, 1, 0, 0);
                }

                if (totalLineVertices > 0) {
                    pass.setPipeline(passThrough ? Render3D.PIPELINE_OUTLINE_THROUGH : Render3D.PIPELINE_OUTLINE_DEPTH);
                    pass.setUniform("Projection", boxUniformBuffer);
                    pass.setVertexBuffer(0, boxVertexBuffer.slice(0, remaining));
                    pass.draw(totalLineVertices, 1, totalFillVertices, 0);
                }
            }
        } finally {
            mesh.close();
        }
    }

    private boolean calculateBoxVertices(Entity entity, float tickDelta, Vector4f[] v) {
        Vec3 interpPos = Render3DUtil.interpolatedPosition(entity, tickDelta);
        double dx = interpPos.x - entity.getX();
        double dy = interpPos.y - entity.getY();
        double dz = interpPos.z - entity.getZ();

        AABB bb = entity.getBoundingBox().move(dx, dy, dz);

        v[0] = Render3DUtil.worldToViewSpace(new Vec3(bb.minX, bb.minY, bb.minZ));
        v[1] = Render3DUtil.worldToViewSpace(new Vec3(bb.maxX, bb.minY, bb.minZ));
        v[2] = Render3DUtil.worldToViewSpace(new Vec3(bb.maxX, bb.minY, bb.maxZ));
        v[3] = Render3DUtil.worldToViewSpace(new Vec3(bb.minX, bb.minY, bb.maxZ));
        v[4] = Render3DUtil.worldToViewSpace(new Vec3(bb.minX, bb.maxY, bb.minZ));
        v[5] = Render3DUtil.worldToViewSpace(new Vec3(bb.maxX, bb.maxY, bb.minZ));
        v[6] = Render3DUtil.worldToViewSpace(new Vec3(bb.maxX, bb.maxY, bb.maxZ));
        v[7] = Render3DUtil.worldToViewSpace(new Vec3(bb.minX, bb.maxY, bb.maxZ));

        return v[0] != null && v[1] != null && v[2] != null && v[3] != null
                && v[4] != null && v[5] != null && v[6] != null && v[7] != null;
    }

    private int addBoxFaces(BufferBuilder b, Vector4f[] v, int color) {
        addFace(b, v[0], v[1], v[2], v[3], color);
        addFace(b, v[4], v[7], v[6], v[5], color);
        addFace(b, v[0], v[4], v[5], v[1], color);
        addFace(b, v[2], v[6], v[7], v[3], color);
        addFace(b, v[3], v[7], v[4], v[0], color);
        addFace(b, v[1], v[5], v[6], v[2], color);
        return 36;
    }

    private void addFace(BufferBuilder b, Vector4f p1, Vector4f p2, Vector4f p3, Vector4f p4, int color) {
        b.addVertex(p1.x, p1.y, p1.z).setColor(color);
        b.addVertex(p2.x, p2.y, p2.z).setColor(color);
        b.addVertex(p3.x, p3.y, p3.z).setColor(color);

        b.addVertex(p1.x, p1.y, p1.z).setColor(color);
        b.addVertex(p3.x, p3.y, p3.z).setColor(color);
        b.addVertex(p4.x, p4.y, p4.z).setColor(color);
    }

    private static void ensureVertexCapacity(int size) {
        if (boxVertexBuffer != null && boxVertexBuffer.size() >= size) return;
        if (boxVertexBuffer != null) boxVertexBuffer.close();
        boxVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "Box3D Vertex Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                Math.max(size + 2048, 32 * 1024)
        );
    }

    private static void ensureUniformCapacity() {
        if (boxUniformBuffer != null) return;
        boxUniformBuffer = RenderSystem.getDevice().createBuffer(
                () -> "Box3D Uniform Buffer",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                UBO_SIZE
        );
    }

    private int getEntityColor(Entity entity) {
        if (entity instanceof Player player && FriendManager.getInstance().isFriend(player)) {
            return this.friendColor.getValue();
        }
        if (entity instanceof ItemEntity) {
            return this.itemColor.getValue();
        }
        if (!(entity instanceof Player)) {
            return this.othersColor.getValue();
        }
        return this.themecolor.getValue() ? Theme.getAccentColor() : this.customColor.getValue();
    }

    private boolean shouldRender(Entity entity) {
        if (entity == mc.player) {
            return !mc.options.getCameraType().isFirstPerson() && targets.isEnabled("Себя");
        }
        if (entity instanceof Player player) {
            if (FriendManager.getInstance().isFriend(player)) {
                return targets.isEnabled("Друзья");
            }
            return targets.isEnabled("Игроки");
        }
        if (entity instanceof ItemEntity) {
            return targets.isEnabled("Предметы");
        }
        if (entity instanceof LivingEntity) {
            return targets.isEnabled("Остальные");
        }
        return false;
    }


}