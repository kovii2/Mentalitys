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
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.render.ambient.ConstellationPlayer;
import cr7.mentality.kitty.module.impl.render.ambient.PlayerAmbient;
import cr7.mentality.kitty.module.impl.render.ambient.PlayerCube;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;

import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;


public final class PlayerParticle extends Module {

    public final CheckBox onlyThirdPerson = checkbox("Only Third Person", true);
    public final CheckBox themeColor = checkbox("Color From Theme", true);
    public final ColorSetting color = color("Color", ColorUtil.rgba(112, 165, 255, 255)).visible(() -> !themeColor.getValue());

    public final ConstellationPlayer constellation = new ConstellationPlayer();
    public final PlayerAmbient hitbox = new PlayerAmbient();
    public final PlayerCube cube = new PlayerCube();

    public final ChoiceSetting mode = choiceSetting("Mode", constellation, hitbox, cube);

    private static final RenderPipeline AMBIENT_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/ambient_particle"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private GpuBuffer vertexBuffer;
    private long lastFrameNanos = 0;

    public PlayerParticle() {
        super("PlayerPt", "Партиклы около типа", Category.RENDER);sub("Cosmetic");
    }

    public int getColor() {
        return this.themeColor.getValue() ? Theme.getAccentColor() : this.color.getValue();
    }

    @Override
    protected void onEnable() {
        this.lastFrameNanos = 0;
        this.constellation.reset();
        this.hitbox.reset();
        this.cube.reset();
        this.mode.onEnabled();
    }

    @Override
    public void onDisable() {
        releaseBuffer();
        this.constellation.reset();
        this.hitbox.reset();
        this.cube.reset();
        this.mode.onDisabled();
    }

    @Override
    public void onEvent(Event event) {
        if (mc.player == null) return;
        this.mode.onEvent(event);
    }

    @EventTarget
    public void onRender3D(LevelRenderEvent event) {
        if (!isEnabled()) return;
        if (mc.player == null || mc.level == null || mc.gameRenderer == null) return;
        if (onlyThirdPerson.getValue() && mc.options.getCameraType().isFirstPerson()) return;

        long now = System.nanoTime();
        if (lastFrameNanos == 0) lastFrameNanos = now;
        float dt = (float) ((now - lastFrameNanos) / 1_000_000_000.0);
        lastFrameNanos = now;
        dt = Mth.clamp(dt, 0.001f, 0.05f);

        var targetRT = mc.gameRenderer.mainRenderTarget();
        if (targetRT == null || targetRT.getColorTextureView() == null || targetRT.getDepthTextureView() == null) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 camPos = camera.position();
        Matrix4f viewPose = Render3DUtil.cameraViewPose(camera);
        float tickDelta = event.getDeltaTracker() != null
                ? event.getDeltaTracker().getGameTimeDeltaPartialTick(false)
                : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 playerPos = Render3DUtil.interpolatedPosition(mc.player, tickDelta);

        int baseColor = getColor();

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(64 * 1024),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int drawnVertices = 0;

        if (mode.getValue() == constellation || constellation.isSelected()) {
            drawnVertices = constellation.render(builder, dt, tickDelta, mc.player, playerPos, camPos, viewPose, baseColor);
        } else if (mode.getValue() == hitbox || hitbox.isSelected()) {
            drawnVertices = hitbox.render(builder, dt, tickDelta, mc.player, playerPos, camPos, viewPose, baseColor);
        } else if (mode.getValue() == cube || cube.isSelected()) {
            drawnVertices = cube.render(builder, dt, tickDelta, mc.player, playerPos, camPos, viewPose, baseColor);
        }

        if (drawnVertices <= 0) return;

        MeshData meshData = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = meshData.vertexBuffer();
            int remainingBytes = vertexData.remaining();
            ensureVertexCapacity(remainingBytes);
            device.createCommandEncoder().writeToBuffer(this.vertexBuffer.slice(0, remainingBytes), vertexData);

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality Ambient Player Particle Pass",
                    targetRT.getColorTextureView(),
                    Optional.empty(),
                    targetRT.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(AMBIENT_PIPELINE);
                pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                pass.setVertexBuffer(0, this.vertexBuffer.slice(0, remainingBytes));
                pass.draw(drawnVertices, 1, 0, 0);
            }
        } finally {
            meshData.close();
        }
    }

    public static int addSoftDisc(BufferBuilder b, Vec3 worldPos, float radius, int innerColor, int outerColor, Vec3 camPos, Matrix4f viewPose) {
        Vec3 toCam = camPos.subtract(worldPos);
        double distSq = toCam.lengthSqr();
        Vec3 renderPos = worldPos;
        if (distSq > 0.001) {
            renderPos = worldPos.add(toCam.normalize().scale(Math.min(0.045, Math.sqrt(distSq) * 0.04)));
        }

        Vector4f center = Render3DUtil.toViewSpace(renderPos, camPos, viewPose);
        int segments = 20;

        for (int i = 0; i < segments; i++) {
            double a1 = i * (Math.PI * 2.0 / segments);
            double a2 = (i + 1) * (Math.PI * 2.0 / segments);

            float x1 = (float) Math.cos(a1) * radius;
            float y1 = (float) Math.sin(a1) * radius;
            float x2 = (float) Math.cos(a2) * radius;
            float y2 = (float) Math.sin(a2) * radius;

            b.addVertex(center.x, center.y, center.z).setColor(innerColor);
            b.addVertex(center.x + x1, center.y + y1, center.z).setColor(outerColor);
            b.addVertex(center.x + x2, center.y + y2, center.z).setColor(outerColor);
        }
        return segments * 3;
    }

    public static void addQuad(BufferBuilder b, Vector4f v1, Vector4f v2, Vector4f v3, Vector4f v4, int c1, int c2) {
        b.addVertex(v1.x, v1.y, v1.z).setColor(c1);
        b.addVertex(v2.x, v2.y, v2.z).setColor(c1);
        b.addVertex(v3.x, v3.y, v3.z).setColor(c2);

        b.addVertex(v1.x, v1.y, v1.z).setColor(c1);
        b.addVertex(v3.x, v3.y, v3.z).setColor(c2);
        b.addVertex(v4.x, v4.y, v4.z).setColor(c2);
    }

    public static int addRibbonSegment(BufferBuilder b, Vec3 curr, Vec3 next, float w1, float w2, int c1, int c2, Vec3 camPos, Matrix4f viewPose) {
        double dirX = next.x - curr.x;
        double dirY = next.y - curr.y;
        double dirZ = next.z - curr.z;
        double lenSq = dirX * dirX + dirY * dirY + dirZ * dirZ;
        if (lenSq < 0.000001) return 0;

        double invLen = 1.0 / Math.sqrt(lenSq);
        dirX *= invLen; dirY *= invLen; dirZ *= invLen;

        double camDirX = curr.x - camPos.x;
        double camDirY = curr.y - camPos.y;
        double camDirZ = curr.z - camPos.z;
        double camLenSq = camDirX * camDirX + camDirY * camDirY + camDirZ * camDirZ;
        if (camLenSq < 0.000001) return 0;
        double camLenInv = 1.0 / Math.sqrt(camLenSq);
        camDirX *= camLenInv; camDirY *= camLenInv; camDirZ *= camLenInv;

        double sideX = dirY * camDirZ - dirZ * camDirY;
        double sideY = dirZ * camDirX - dirX * camDirZ;
        double sideZ = dirX * camDirY - dirY * camDirX;
        double sideLenSq = sideX * sideX + sideY * sideY + sideZ * sideZ;
        if (sideLenSq < 0.000001) return 0;
        double sideLenInv = 1.0 / Math.sqrt(sideLenSq);
        sideX *= sideLenInv; sideY *= sideLenInv; sideZ *= sideLenInv;

        Vector4f v1 = Render3DUtil.toViewSpace(new Vec3(curr.x + sideX * w1, curr.y + sideY * w1, curr.z + sideZ * w1), camPos, viewPose);
        Vector4f v2 = Render3DUtil.toViewSpace(new Vec3(curr.x - sideX * w1, curr.y - sideY * w1, curr.z - sideZ * w1), camPos, viewPose);
        Vector4f v3 = Render3DUtil.toViewSpace(new Vec3(next.x - sideX * w2, next.y - sideY * w2, next.z - sideZ * w2), camPos, viewPose);
        Vector4f v4 = Render3DUtil.toViewSpace(new Vec3(next.x + sideX * w2, next.y + sideY * w2, next.z + sideZ * w2), camPos, viewPose);

        addQuad(b, v1, v2, v3, v4, c1, c2);
        return 6;
    }

    private void ensureVertexCapacity(int byteSize) {
        if (this.vertexBuffer != null && this.vertexBuffer.size() >= byteSize) return;
        if (this.vertexBuffer != null) this.vertexBuffer.close();
        int capacity = Math.max(byteSize + byteSize / 2, 64 * 1024);
        this.vertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "Ambient Player Particle Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                capacity
        );
    }

    private void releaseBuffer() {
        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }
        this.lastFrameNanos = 0;
    }
}