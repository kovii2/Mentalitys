package cr7.mentality.kitty.module.impl.render;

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
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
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
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.*;

public final class Wings extends Module {

    private static final RenderPipeline WINGS_TRANSLUCENT = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/wings_translucent"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private static final RenderPipeline WINGS_ADDITIVE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/wings_additive"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public final MultiModeSetting targets = multiMode("Кого", List.of("Себя"), "Себя","Игроки", "Друзья", "Остальные");

    public final CheckBox glow = checkbox("Свечение ", true);
    public final CheckBox themecolor = checkbox("Цвет от темы", true);
    public final ColorSetting customColor = color("Цвет", ColorUtil.rgba(140, 90, 255, 255)).visible(() -> !themecolor.getValue());
    public final ColorSetting friendColor = color("Цвет друзей", ColorUtil.rgba(100, 255, 120, 255)).visible(() -> targets.isEnabled("Друзья"));
    public final SliderSetting size = slider("Размер", 1.0F, 0.5F, 2.2F, 0.05F);
    public final SliderSetting opacity = slider("Плотность", 180.0F, 40.0F, 255.0F, 5.0F);
    public final SliderSetting speed = slider("Скорость взмахов", 1.0F, 0.2F, 2.5F, 0.1F);

    private GpuBuffer vertexBuffer;
    private static GpuBuffer wingUniformBuffer;
    private static final int UBO_SIZE = new Std140SizeCalculator().putMat4f().get();

    private static final WingFeather[] FEATHERS = {
            new WingFeather(0.12f, 0.15f, 0.95f),
            new WingFeather(0.35f, 0.42f, 0.85f),
            new WingFeather(0.68f, 0.92f, 0.70f),
            new WingFeather(0.98f, 0.45f, 0.55f),
            new WingFeather(1.22f, 0.55f, 0.40f),
            new WingFeather(1.30f, 0.10f, 0.35f),
            new WingFeather(1.10f, -0.15f, 0.30f),
            new WingFeather(1.25f, -0.60f, 0.25f),
            new WingFeather(0.90f, -0.45f, 0.25f),
            new WingFeather(0.85f, -0.95f, 0.20f),
            new WingFeather(0.55f, -0.72f, 0.22f),
            new WingFeather(0.30f, -1.05f, 0.18f),
            new WingFeather(0.12f, -0.50f, 0.25f)
    };

    public Wings() {
        super("Wings", "Крылья", Category.RENDER);
        sub("Cosmetic");
    }

    @Override
    protected void onDisable() {
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
        if (wingUniformBuffer != null) {
            wingUniformBuffer.close();
            wingUniformBuffer = null;
        }
    }

    @EventTarget
    public void onRender3D(Render3DEvent event) {
        if (!isEnabled() || mc.level == null || mc.player == null || mc.gameRenderer == null) return;

        var target = mc.gameRenderer.mainRenderTarget();
        Matrix4f proj = Render3DUtil.levelProjectionCopy();
        if (target == null || target.getColorTextureView() == null || target.getDepthTextureView() == null || proj == null) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cameraPos = camera.position();
        Matrix4f viewPose = Render3DUtil.cameraViewPose(camera);

        float partialTicks = event.getDeltaTracker() != null ? event.getDeltaTracker().getGameTimeDeltaPartialTick(false) : 1.0F;

        List<LivingEntity> validEntities = new ArrayList<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && shouldRenderFor(living)) {
                validEntities.add(living);
            }
        }

        if (validEntities.isEmpty()) return;

        int trianglesPerWing = FEATHERS.length * 3 * 2;
        int totalVertices = validEntities.size() * trianglesPerWing * 2;

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(Math.max(totalVertices * DefaultVertexFormat.POSITION_COLOR.getVertexSize(), 2048)),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        float baseAlpha = this.opacity.getValue() / 255.0F;
        float baseScale = this.size.getValue();
        float flapSpeedMult = this.speed.getValue();

        int drawnVertices = 0;
        for (LivingEntity entity : validEntities) {
            int entityColor = getEntityColor(entity);
            drawnVertices += renderEntityWings(builder, entity, partialTicks, cameraPos, viewPose, entityColor, baseAlpha, baseScale, flapSpeedMult);
        }

        if (drawnVertices == 0) return;

        MeshData meshData = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = meshData.vertexBuffer();
            int remainingBytes = vertexData.remaining();
            ensureVertexCapacity(remainingBytes);
            device.createCommandEncoder().writeToBuffer(this.vertexBuffer.slice(0, remainingBytes), vertexData);

            ensureUniformCapacity();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer projData = Std140Builder.onStack(stack, UBO_SIZE).putMat4f(proj).get();
                device.createCommandEncoder().writeToBuffer(wingUniformBuffer.slice(), projData);
            }

            boolean isGlow = this.glow.getValue();
            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality Wings Pass",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(isGlow ? WINGS_ADDITIVE : WINGS_TRANSLUCENT);
                pass.setUniform("Projection", wingUniformBuffer);
                pass.setVertexBuffer(0, this.vertexBuffer.slice(0, remainingBytes));
                pass.draw(drawnVertices, 1, 0, 0);
            }
        } finally {
            meshData.close();
        }
    }

    private int renderEntityWings(BufferBuilder builder, LivingEntity entity, float partialTicks, Vec3 cameraPos, Matrix4f viewPose, int baseColor, float baseAlpha, float baseScale, float flapSpeedMult) {
        double px = Mth.lerp(partialTicks, entity.xOld, entity.getX());
        double py = Mth.lerp(partialTicks, entity.yOld, entity.getY());
        double pz = Mth.lerp(partialTicks, entity.zOld, entity.getZ());

        float smoothYaw = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);

        float moveSpeed = Mth.clamp(entity.walkAnimation.speed(partialTicks), 0.0F, 1.0F);

        float flapTimer = (entity.tickCount + partialTicks) * 0.15F * flapSpeedMult;
        float flapStrength = 18.0F + (moveSpeed * 12.0F);
        if (entity.fallDistance > 1.5F || entity.isFallFlying()) {
            flapStrength = 32.0F;
            flapTimer *= 1.4F;
        }

        float flapAngle = Mth.sin(flapTimer) * flapStrength;
        float baseSpread = 12.0F + (moveSpeed * 10.0F);
        float dynamicSpread = baseSpread + flapAngle;

        float spineHeight = entity.getBbHeight() * (entity.isCrouching() ? 0.60F : 0.68F);
        Vec3 spinePos = new Vec3(px, py + spineHeight, pz);

        Matrix4f baseMatrix = new Matrix4f();
        baseMatrix.rotateY((float) Math.toRadians(-smoothYaw));

        if (entity.isFallFlying()) {
            baseMatrix.rotateX((float) Math.toRadians(entity.getViewXRot(partialTicks) - 90.0F));
            baseMatrix.translate(0.0F, -0.4F, 0.15F);
        } else if (entity.isSwimming() || entity.isInWater()) {
            baseMatrix.rotateX((float) Math.toRadians(-40.0F));
            baseMatrix.translate(0.0F, 0.1F, 0.3F);
        } else if (entity.isCrouching()) {
            baseMatrix.rotateX((float) Math.toRadians(25.0F));
            baseMatrix.translate(0.0F, -0.15F, 0.08F);
        }

        baseMatrix.translate(0.0F, 0.0F, -0.16F);
        baseMatrix.scale(baseScale);

        int count = 0;
        count += emitWingFan(builder, -1.0F, dynamicSpread, flapAngle, baseMatrix, spinePos, cameraPos, viewPose, baseColor, baseAlpha);
        count += emitWingFan(builder, 1.0F, dynamicSpread, flapAngle, baseMatrix, spinePos, cameraPos, viewPose, baseColor, baseAlpha);

        return count;
    }

    private int emitWingFan(BufferBuilder builder, float dir, float spread, float flapAngle, Matrix4f baseMatrix,
                            Vec3 spinePos, Vec3 cameraPos, Matrix4f viewPose, int baseColor, float baseAlpha) {

        Matrix4f wingMat = new Matrix4f(baseMatrix);
        wingMat.translate(dir * 0.05F, 0.0F, 0.0F);
        wingMat.rotateY((float) Math.toRadians(dir * spread));
        wingMat.rotateZ((float) Math.toRadians(dir * (-12.0F + flapAngle * 0.25F)));
        wingMat.rotateX((float) Math.toRadians(-5.0F));

        int r = ColorUtil.red(baseColor);
        int g = ColorUtil.green(baseColor);
        int b = ColorUtil.blue(baseColor);

        int rootAlpha = Mth.clamp((int) (baseAlpha * 255.0F), 0, 255);
        int rootCol = (rootAlpha << 24) | (r << 16) | (g << 8) | b;

        Vector4f rootV = transformVertex(0.0F, 0.0F, 0.0F, wingMat, spinePos, cameraPos, viewPose);

        float cx = 0.35F;
        float cy = -0.1F;
        int centerAlpha = Mth.clamp((int) (baseAlpha * 0.85F * 255.0F), 0, 255);
        int centerCol = (centerAlpha << 24) | (r << 16) | (g << 8) | b;
        Vector4f centerV = transformVertex(dir * cx, cy, 0.0F, wingMat, spinePos, cameraPos, viewPose);

        int vertices = 0;

        for (int i = 0; i < FEATHERS.length - 1; i++) {
            WingFeather p1 = FEATHERS[i];
            WingFeather p2 = FEATHERS[i + 1];

            int tip1Alpha = Mth.clamp((int) (baseAlpha * p1.alphaMul * 255.0F), 0, 255);
            int tip2Alpha = Mth.clamp((int) (baseAlpha * p2.alphaMul * 255.0F), 0, 255);

            int c1 = (tip1Alpha << 24) | (r << 16) | (g << 8) | b;
            int c2 = (tip2Alpha << 24) | (r << 16) | (g << 8) | b;

            Vector4f v1 = transformVertex(dir * p1.x, p1.y, 0.0F, wingMat, spinePos, cameraPos, viewPose);
            Vector4f v2 = transformVertex(dir * p2.x, p2.y, 0.0F, wingMat, spinePos, cameraPos, viewPose);

            builder.addVertex(centerV.x, centerV.y, centerV.z).setColor(centerCol);
            builder.addVertex(v1.x, v1.y, v1.z).setColor(c1);
            builder.addVertex(v2.x, v2.y, v2.z).setColor(c2);

            builder.addVertex(rootV.x, rootV.y, rootV.z).setColor(rootCol);
            builder.addVertex(centerV.x, centerV.y, centerV.z).setColor(centerCol);
            builder.addVertex(v1.x, v1.y, v1.z).setColor(c1);

            builder.addVertex(centerV.x, centerV.y, centerV.z).setColor(centerCol);
            builder.addVertex(v2.x, v2.y, v2.z).setColor(c2);
            builder.addVertex(v1.x, v1.y, v1.z).setColor(c1);

            builder.addVertex(rootV.x, rootV.y, rootV.z).setColor(rootCol);
            builder.addVertex(v1.x, v1.y, v1.z).setColor(c1);
            builder.addVertex(centerV.x, centerV.y, centerV.z).setColor(centerCol);

            vertices += 12;
        }

        return vertices;
    }

    private static Vector4f transformVertex(float lx, float ly, float lz, Matrix4f modelMat, Vec3 spinePos, Vec3 cameraPos, Matrix4f viewPose) {
        Vector4f pos = new Vector4f(lx, ly, lz, 1.0F);
        modelMat.transform(pos);
        Vec3 world = spinePos.add(pos.x, pos.y, pos.z);
        return Render3DUtil.toViewSpace(world, cameraPos, viewPose);
    }

    private boolean shouldRenderFor(LivingEntity entity) {
        if (entity == mc.player) {
            return !mc.options.getCameraType().isFirstPerson() && targets.isEnabled("Себя");
        }
        if (entity instanceof Player player) {
            if (FriendManager.getInstance().isFriend(player)) {
                return targets.isEnabled("Друзья");
            }
            return targets.isEnabled("Игроки");
        }
        return targets.isEnabled("Остальные");
    }

    private int getEntityColor(LivingEntity entity) {
        if (entity instanceof Player player && FriendManager.getInstance().isFriend(player)) {
            return this.friendColor.getValue();
        }
        return this.themecolor.getValue() ? Theme.getAccentColor() : this.customColor.getValue();
    }


    private void ensureVertexCapacity(int byteSize) {
        if (this.vertexBuffer != null && this.vertexBuffer.size() >= byteSize) return;
        if (this.vertexBuffer != null) this.vertexBuffer.close();
        this.vertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "Wings Vertex Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                Math.max(byteSize + 2048, 32 * 1024)
        );
    }

    private static void ensureUniformCapacity() {
        if (wingUniformBuffer != null) return;
        wingUniformBuffer = RenderSystem.getDevice().createBuffer(
                () -> "Wings Uniform Buffer",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                UBO_SIZE
        );
    }

    private record WingFeather(float x, float y, float alphaMul) {}
}