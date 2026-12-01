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
import cr7.mentality.auxiliary.render.world.GlowUtil;
import cr7.mentality.auxiliary.render.world.particles.CubePipelines;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.GameTickEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.enjoy.event.list.Render3DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class Particles extends Module {

    private static final RenderPipeline TRANSLUCENT_PIPELINE = CubePipelines.TRANSLUCENT;
    private static final RenderPipeline ADDITIVE_PIPELINE = CubePipelines.ADDITIVE;

    public final ModeSetting texture = mode("Текстура", "Star",
            "Star", "Heart", "Genshin", "Crown", "Dollar", "Sakura", "Cross", "CubeBlast", "Lightning",
            "Line", "Rhombus", "Snowflake", "Triangle", "Cube"
    );

    public final MultiModeSetting triggers = multiMode(
            "Спавнить от",
            List.of("Атака", "Ходьба", "Снаряды", "Тотем"),
            "Атака", "Ходьба", "Снаряды", "Тотем"
    );

    public final ModeSetting glowMode = mode("Свечение", "Оба", "Оба", "Bloom", "Sample", "Выкл");

    public final CheckBox corner = checkbox("Уголки", false).visible(this::isCube);
    public final CheckBox physics = checkbox("Гравитация", false);
    public final CheckBox themecolor = checkbox("Цвет от темы", true);
    public final CheckBox randomColor = checkbox("Случайные цвета", false).visible(() -> !themecolor.getValue());
    public final ColorSetting customColor = color("Цвет", ColorUtil.rgba(255, 120, 180, 255)).visible(() -> !themecolor.getValue() && !randomColor.getValue());
    public final SliderSetting count = slider("Количество", 20.0F, 1.0F, 60.0F, 1.0F);
    public final SliderSetting countWalk = slider("Количество при ходьбе", 2.0F, 1.0F, 10.0F, 1.0F).visible(() -> triggers.isEnabled("Ходьба"));
    public final SliderSetting size = slider("Размер", 20.0F, 8.0F, 60.0F, 1.0F);
    public final SliderSetting lifetime = slider("Время жизни (сек)", 1.5F, 0.3F, 4.0F, 0.1F);
    public final SliderSetting spread = slider("Сила разлёта", 1.0F, 0.1F, 3.0F, 0.1F);
    public final SliderSetting speed = slider("Скорость", 1.2F, 0.1F, 3.0F, 0.1F);

    private final List<ParticleInstance> particles = new ArrayList<>();
    private final ByteBufferBuilder byteBufferBuilder = new ByteBufferBuilder(64 * 1024);
    private Vec3 lastPlayerPos = null;
    private GpuBuffer vertexBuffer;
    private static final int MAX_PARTICLES = 350;

    public Particles() {
        super("Particles", "Пт на силу", Category.RENDER);
        sub("World");
    }

    private boolean isCube() {
        return this.texture.is("Cube");
    }


    private int getParticleColor() {
        if (this.themecolor.getValue()) {
            return Theme.getAccentColor();
        }
        if (this.randomColor.getValue()) {
            float hue = ThreadLocalRandom.current().nextFloat();
            int rgb = Mth.hsvToRgb(hue, 0.85F, 1.0F);
            return ColorUtil.rgba((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255);
        }
        return this.customColor.getValue();
    }

    @Override
    protected void onDisable() {
        particles.clear();
        lastPlayerPos = null;
        this.byteBufferBuilder.clear();
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
    }

    private static class ParticleInstance {
        public Vec3 pos;
        public Vec3 motion;
        public float size;
        public float life;
        public float maxLife;
        public float rotation;
        public float rotSpeed;

        public float pitch, yaw, roll;
        public float rotPitchSpeed, rotYawSpeed, rotRollSpeed;

        public int color;
        public Identifier texture;

        public ParticleInstance(Vec3 pos, Vec3 motion, float size, float maxLife, int color, Identifier texture) {
            this.pos = pos;
            this.motion = motion;
            this.size = size;
            this.life = 0.0F;
            this.maxLife = maxLife;
            this.rotation = (float) ThreadLocalRandom.current().nextDouble(0, 360);
            this.rotSpeed = (float) ThreadLocalRandom.current().nextDouble(-180, 180);

            this.pitch = (float) ThreadLocalRandom.current().nextDouble(0, 360);
            this.yaw = (float) ThreadLocalRandom.current().nextDouble(0, 360);
            this.roll = (float) ThreadLocalRandom.current().nextDouble(0, 360);
            this.rotPitchSpeed = (float) ThreadLocalRandom.current().nextDouble(-180, 180);
            this.rotYawSpeed = (float) ThreadLocalRandom.current().nextDouble(-180, 180);
            this.rotRollSpeed = (float) ThreadLocalRandom.current().nextDouble(-180, 180);

            this.color = color;
            this.texture = texture;
        }

        public boolean update(float dt, boolean useGravity) {
            this.life += dt;
            this.rotation += this.rotSpeed * dt;

            this.pitch += this.rotPitchSpeed * dt;
            this.yaw += this.rotYawSpeed * dt;
            this.roll += this.rotRollSpeed * dt;

            double scaleFactor = dt * 20.0;

            if (useGravity) {
                this.motion = this.motion.subtract(0, 0.015 * scaleFactor, 0);
                this.motion = this.motion.scale(Math.pow(0.96, scaleFactor));
            }

            Vec3 nextPos = this.pos.add(this.motion.scale(scaleFactor));

            if (mc.level != null && mc.player != null) {
                BlockHitResult hit = mc.level.clip(new ClipContext(
                        this.pos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player
                ));

                if (hit.getType() != HitResult.Type.MISS) {
                    Direction side = hit.getDirection();
                    Vec3 hitPos = hit.getLocation();

                    switch (side.getAxis()) {
                        case X -> {
                            this.motion = new Vec3(-this.motion.x * 0.7, this.motion.y * 0.8, this.motion.z * 0.8);
                            this.pos = new Vec3(hitPos.x + side.getStepX() * 0.05, hitPos.y, hitPos.z);
                        }
                        case Y -> {
                            this.motion = new Vec3(this.motion.x * 0.8, -this.motion.y * 0.7, this.motion.z * 0.8);
                            this.pos = new Vec3(hitPos.x, hitPos.y + side.getStepY() * 0.05, hitPos.z);
                        }
                        case Z -> {
                            this.motion = new Vec3(this.motion.x * 0.8, this.motion.y * 0.8, -this.motion.z * 0.7);
                            this.pos = new Vec3(hitPos.x, hitPos.y, hitPos.z + side.getStepZ() * 0.05);
                        }
                    }
                } else {
                    this.pos = nextPos;
                }
            } else {
                this.pos = nextPos;
            }

            return this.life >= this.maxLife;
        }
    }

    private Identifier getSelectedTexture() {
        String name = this.texture.getValue().toLowerCase();
        if (name.equals("cubeblast")) name = "cubeblast1";
        return Identifier.fromNamespaceAndPath("mentality", "images/world/pt/" + name + ".png");
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (!isEnabled() || !triggers.isEnabled("Тотем") || mc.level == null) return;

        if (event.getPacket() instanceof ClientboundEntityEventPacket packet) {
            if (packet.getEventId() == 35) {
                Entity entity = packet.getEntity(mc.level);
                if (entity instanceof LivingEntity living) {
                    spawnTotemParticles(living);
                }
            }
        }
    }

    private void spawnTotemParticles(LivingEntity target) {
        Vec3 center = target.position().add(0, target.getBbHeight() * 0.5, 0);
        int total = (int) (count.getValue() * 1.5);
        float baseSpread = this.spread.getValue();
        float baseSpeed = this.speed.getValue();
        float pSize = this.size.getValue();
        float pLife = this.lifetime.getValue();
        Identifier tex = isCube() ? null : getSelectedTexture();

        for (int i = 0; i < total; i++) {
            double u = ThreadLocalRandom.current().nextDouble();
            double v = ThreadLocalRandom.current().nextDouble();
            double theta = u * 2.0 * Math.PI;
            double phi = Math.acos(2.0 * v - 1.0);
            double spd = (0.05 + ThreadLocalRandom.current().nextDouble() * 0.08) * baseSpread * baseSpeed;

            double vx = Math.sin(phi) * Math.cos(theta) * spd;
            double vy = Math.cos(phi) * spd;
            double vz = Math.sin(phi) * Math.sin(theta) * spd;

            boolean isGreen = ThreadLocalRandom.current().nextBoolean();
            int color = isGreen ? ColorUtil.rgba(85, 255, 110, 255) : ColorUtil.rgba(255, 225, 60, 255);
            if (particles.size() < MAX_PARTICLES) {
                particles.add(new ParticleInstance(
                        center.add((ThreadLocalRandom.current().nextDouble() - 0.5) * 0.3,
                                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.3,
                                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.3),
                        new Vec3(vx, vy, vz),
                        pSize * (0.85F + ThreadLocalRandom.current().nextFloat() * 0.4F),
                        pLife * (0.9F + ThreadLocalRandom.current().nextFloat() * 0.4F),
                        color,
                        tex
                ));
            }
        }
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (!isEnabled() || !triggers.isEnabled("Атака") || event.getTarget() == null) return;

        Entity target = event.getTarget();
        Vec3 center = target.position().add(0, target.getBbHeight() * 0.5, 0);
        int spawnCount = this.count.getValue().intValue();
        float baseSpread = this.spread.getValue();
        float baseSpeed = this.speed.getValue();
        float pSize = this.size.getValue();
        float pLife = this.lifetime.getValue();
        Identifier tex = isCube() ? null : getSelectedTexture();

        for (int i = 0; i < spawnCount; i++) {
            double u = ThreadLocalRandom.current().nextDouble();
            double v = ThreadLocalRandom.current().nextDouble();
            double theta = u * 2.0 * Math.PI;
            double phi = Math.acos(2.0 * v - 1.0);
            double spd = (0.06 + ThreadLocalRandom.current().nextDouble() * 0.08) * baseSpread * baseSpeed;

            double vx = Math.sin(phi) * Math.cos(theta) * spd;
            double vy = Math.cos(phi) * spd;
            double vz = Math.sin(phi) * Math.sin(theta) * spd;
            if (particles.size() < MAX_PARTICLES) {
                particles.add(new ParticleInstance(
                        center.add((ThreadLocalRandom.current().nextDouble() - 0.5) * 0.3,
                                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.3,
                                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.3),
                        new Vec3(vx, vy, vz),
                        pSize * (0.8F + ThreadLocalRandom.current().nextFloat() * 0.4F),
                        pLife * (0.85F + ThreadLocalRandom.current().nextFloat() * 0.3F),
                        getParticleColor(),
                        tex
                ));
            }
        }
    }

    @EventTarget
    public void onTick(GameTickEvent event) {
        if (!isEnabled() || mc.player == null || mc.level == null) return;

        Identifier tex = isCube() ? null : getSelectedTexture();
        float baseSpread = this.spread.getValue();
        float baseSpeed = this.speed.getValue();
        float pSize = this.size.getValue();
        float pLife = this.lifetime.getValue();

        if (triggers.isEnabled("Ходьба")) {
            Vec3 curPos = mc.player.position();
            if (lastPlayerPos != null) {
                double dist = curPos.distanceTo(lastPlayerPos);
                if (dist > 0.05) {
                    int spawnAmount = this.countWalk.getValue().intValue();
                    for (int i = 0; i < spawnAmount; i++) {
                        double spawnY = curPos.y + (ThreadLocalRandom.current().nextDouble() * mc.player.getBbHeight());
                        Vec3 spawnPos = new Vec3(
                                curPos.x + (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.45 * baseSpread,
                                spawnY,
                                curPos.z + (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.45 * baseSpread
                        );

                        double pSpd = baseSpeed * 0.025;
                        Vec3 motion = new Vec3(
                                (ThreadLocalRandom.current().nextDouble() - 0.5) * pSpd,
                                (ThreadLocalRandom.current().nextDouble() - 0.5) * pSpd,
                                (ThreadLocalRandom.current().nextDouble() - 0.5) * pSpd
                        );
                        if (particles.size() < MAX_PARTICLES) {
                            particles.add(new ParticleInstance(spawnPos, motion, pSize * 0.75F, pLife * 0.75F, getParticleColor(), tex));
                        }
                    }
                }
            }
            lastPlayerPos = curPos;
        }

        if (triggers.isEnabled("Снаряды")) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof Projectile projectile && !projectile.onGround() && projectile.isAlive()) {
                    Vec3 projPos = projectile.position();
                    Vec3 delta = projectile.getDeltaMovement();

                    if (delta.lengthSqr() > 0.01) {
                        int projBurst = Math.max(2, (int) (count.getValue() / 10));
                        for (int i = 0; i < projBurst; i++) {
                            double u = ThreadLocalRandom.current().nextDouble();
                            double v = ThreadLocalRandom.current().nextDouble();
                            double theta = u * 2.0 * Math.PI;
                            double phi = Math.acos(2.0 * v - 1.0);
                            double spd = (0.04 + ThreadLocalRandom.current().nextDouble() * 0.06) * baseSpread * baseSpeed;

                            double vx = Math.sin(phi) * Math.cos(theta) * spd - delta.x * 0.05;
                            double vy = Math.cos(phi) * spd - delta.y * 0.05;
                            double vz = Math.sin(phi) * Math.sin(theta) * spd - delta.z * 0.05;

                            float quickLife = (0.4F + ThreadLocalRandom.current().nextFloat() * 0.25F);
                            if (particles.size() < MAX_PARTICLES) {
                                particles.add(new ParticleInstance(
                                        projPos.add((ThreadLocalRandom.current().nextDouble() - 0.5) * 0.2,
                                                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.2,
                                                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.2),
                                        new Vec3(vx, vy, vz),
                                        pSize * 0.65F,
                                        quickLife,
                                        getParticleColor(),
                                        tex
                                ));
                            }
                        }
                    }
                }
            }
        }
    }

    @EventTarget
    public void onRender3D(Render3DEvent event) {
        if (!isEnabled() || !isCube() || particles.isEmpty()) return;

        if (mc.player == null || mc.level == null || mc.gameRenderer == null) return;

        float dt = event.getDeltaTracker() != null ? event.getDeltaTracker().getGameTimeDeltaTicks() : 1.0F;
        float actualDt = Math.max(0.001F, Math.min(0.05F, dt * 0.05F));
        boolean useGravity = this.physics.getValue();

        particles.removeIf(p -> p.update(actualDt, useGravity));
        if (particles.isEmpty()) return;

        var target = mc.gameRenderer.mainRenderTarget();
        if (target == null || target.getColorTextureView() == null || target.getDepthTextureView() == null) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cameraPos = camera.position();
        Matrix4f viewPose = Render3DUtil.cameraViewPose(camera);

        boolean isGlow = !this.glowMode.is("Выкл");
        boolean cornerOnly = this.corner.getValue();
        float cornerRatio = cornerOnly ? 0.3F : 1.0F;

        float glowBoost = isGlow ? 1.45F : 1.0F;
        float faceAlphaMultiplier = isGlow ? 1.4F : 1.0F;
        float lineWidth = isGlow ? 0.0028F : 0.0022F;

        BufferBuilder builder = new BufferBuilder(
                this.byteBufferBuilder,
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int drawnVertices = 0;
        Matrix4f rotMatrix = new Matrix4f();
        Vector4f[] v = new Vector4f[8];
        for (int i = 0; i < 8; i++) {
            v[i] = new Vector4f();
        }

        for (ParticleInstance p : particles) {
            float progress = p.life / p.maxLife;
            if (progress >= 1.0F) continue;

            float alpha = (float) Math.sin((1.0F - progress) * Math.PI * 0.5);
            if (alpha <= 0.005F) continue;

            float baseSize = p.size * 0.0065F;
            float h = baseSize * (0.4F + alpha * 0.6F) * 0.5F;

            rotMatrix.identity().rotateXYZ(
                    (float) Math.toRadians(p.pitch),
                    (float) Math.toRadians(p.yaw),
                    (float) Math.toRadians(p.roll)
            );

            transformVertex(v[0], -h, -h, -h, rotMatrix, p.pos, cameraPos, viewPose);
            transformVertex(v[1],  h, -h, -h, rotMatrix, p.pos, cameraPos, viewPose);
            transformVertex(v[2],  h,  h, -h, rotMatrix, p.pos, cameraPos, viewPose);
            transformVertex(v[3], -h,  h, -h, rotMatrix, p.pos, cameraPos, viewPose);
            transformVertex(v[4], -h, -h,  h, rotMatrix, p.pos, cameraPos, viewPose);
            transformVertex(v[5],  h, -h,  h, rotMatrix, p.pos, cameraPos, viewPose);
            transformVertex(v[6],  h,  h,  h, rotMatrix, p.pos, cameraPos, viewPose);
            transformVertex(v[7], -h,  h,  h, rotMatrix, p.pos, cameraPos, viewPose);

            int pColor = p.color;
            float mainAlpha = (ColorUtil.alpha(pColor) / 255.0F) * alpha;

            int cTop = applyShade(pColor, 1.2F * glowBoost, mainAlpha * 0.3F * faceAlphaMultiplier);
            int cSide = applyShade(pColor, 0.9F * glowBoost, mainAlpha * 0.24F * faceAlphaMultiplier);
            int cBottom = applyShade(pColor, 0.65F * glowBoost, mainAlpha * 0.2F * faceAlphaMultiplier);

            addQuad(builder, v[0], v[3], v[2], v[1], cSide);
            addQuad(builder, v[5], v[6], v[7], v[4], cSide);
            addQuad(builder, v[3], v[7], v[6], v[2], cTop);
            addQuad(builder, v[4], v[0], v[1], v[5], cBottom);
            addQuad(builder, v[4], v[7], v[3], v[0], cSide);
            addQuad(builder, v[1], v[2], v[6], v[5], cSide);
            drawnVertices += 36;

            int cEdge = applyShade(pColor, 1.55F * glowBoost, Math.min(1.0F, mainAlpha * (isGlow ? 1.3F : 0.95F)));

            drawnVertices += renderEdgeSegment(builder, v[0], v[1], cornerRatio, cEdge, lineWidth);
            drawnVertices += renderEdgeSegment(builder, v[1], v[2], cornerRatio, cEdge, lineWidth);
            drawnVertices += renderEdgeSegment(builder, v[2], v[3], cornerRatio, cEdge, lineWidth);
            drawnVertices += renderEdgeSegment(builder, v[3], v[0], cornerRatio, cEdge, lineWidth);

            drawnVertices += renderEdgeSegment(builder, v[4], v[5], cornerRatio, cEdge, lineWidth);
            drawnVertices += renderEdgeSegment(builder, v[5], v[6], cornerRatio, cEdge, lineWidth);
            drawnVertices += renderEdgeSegment(builder, v[6], v[7], cornerRatio, cEdge, lineWidth);
            drawnVertices += renderEdgeSegment(builder, v[7], v[4], cornerRatio, cEdge, lineWidth);

            drawnVertices += renderEdgeSegment(builder, v[0], v[4], cornerRatio, cEdge, lineWidth);
            drawnVertices += renderEdgeSegment(builder, v[1], v[5], cornerRatio, cEdge, lineWidth);
            drawnVertices += renderEdgeSegment(builder, v[2], v[6], cornerRatio, cEdge, lineWidth);
            drawnVertices += renderEdgeSegment(builder, v[3], v[7], cornerRatio, cEdge, lineWidth);
        }

        if (drawnVertices == 0) return;

        MeshData meshData = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = meshData.vertexBuffer();
            int remainingBytes = vertexData.remaining();
            ensureVertexCapacity(remainingBytes);
            device.createCommandEncoder().writeToBuffer(this.vertexBuffer.slice(0, remainingBytes), vertexData);

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality Particles Cubes",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(isGlow ? ADDITIVE_PIPELINE : TRANSLUCENT_PIPELINE);
                pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                pass.setVertexBuffer(0, this.vertexBuffer.slice(0, remainingBytes));
                pass.draw(drawnVertices, 1, 0, 0);
            }
        } finally {
            meshData.close();
        }
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        Minecraft mc = event.getClient();
        if (mc == null || mc.level == null || mc.player == null || particles.isEmpty()) return;

        var extractor = event.getGuiGraphicsExtractor();
        if (extractor == null) return;

        float dt = event.getDeltaTracker().getGameTimeDeltaTicks();
        float actualDt = Math.max(0.001F, Math.min(0.05F, dt * 0.05F));
        boolean useGravity = this.physics.getValue();
        boolean isCubeType = isCube();

        GlowUtil.GlowMode glow = GlowUtil.GlowMode.fromString(this.glowMode.getValue());
        Matrix3x2fStack pose = extractor.pose();

        Iterator<ParticleInstance> it = particles.iterator();
        while (it.hasNext()) {
            ParticleInstance p = it.next();

            if (!isCubeType) {
                if (p.update(actualDt, useGravity)) {
                    it.remove();
                    continue;
                }
            }

            Render3DUtil.ScreenPoint screenPos = Render3DUtil.projectToScreen(mc, p.pos);
            if (screenPos == null) continue;

            double dist = mc.player.getEyePosition().distanceTo(p.pos);
            if (dist <= 0.2) continue;

            float distanceFactor = (float) Math.max(0.25, Math.min(2.5, 6.0 / dist));
            float renderSize = p.size * distanceFactor;
            float halfSize = renderSize / 2.0F;

            float progress = p.life / p.maxLife;
            float alpha = (float) Math.sin((1.0F - progress) * Math.PI * 0.5);

            pose.pushMatrix();
            pose.translate(screenPos.x(), screenPos.y());
            pose.rotate((float) Math.toRadians(p.rotation));

            GlowUtil.renderGlow(pose, renderSize, p.color, alpha, glow, isCubeType);

            if (!isCubeType && p.texture != null) {
                int color = ColorUtil.multiplyAlpha(p.color, alpha);
                Render2D.drawTexture(p.texture, -halfSize, -halfSize, renderSize, renderSize, 0.0F, color);
            }

            pose.popMatrix();
        }
    }

    private static int renderEdgeSegment(BufferBuilder builder, Vector4f a, Vector4f b, float ratio, int color, float width) {
        if (ratio >= 0.99F) {
            return addLine(builder, a, b, width, color);
        }
        Vector4f aEnd = new Vector4f(
                a.x + (b.x - a.x) * ratio,
                a.y + (b.y - a.y) * ratio,
                a.z + (b.z - a.z) * ratio,
                1.0F
        );
        Vector4f bStart = new Vector4f(
                b.x + (a.x - b.x) * ratio,
                b.y + (a.y - b.y) * ratio,
                b.z + (a.z - b.z) * ratio,
                1.0F
        );
        return addLine(builder, a, aEnd, width, color) + addLine(builder, bStart, b, width, color);
    }

    private static int addLine(BufferBuilder builder, Vector4f a, Vector4f b, float width, int color) {
        float dx = b.x - a.x;
        float dy = b.y - a.y;
        float len = (float) Math.hypot(dx, dy);
        float nx = len > 0.0001F ? -dy / len * width : width;
        float ny = len > 0.0001F ? dx / len * width : 0.0F;

        builder.addVertex(a.x + nx, a.y + ny, a.z).setColor(color);
        builder.addVertex(a.x - nx, a.y - ny, a.z).setColor(color);
        builder.addVertex(b.x - nx, b.y - ny, b.z).setColor(color);
        builder.addVertex(a.x + nx, a.y + ny, a.z).setColor(color);
        builder.addVertex(b.x - nx, b.y - ny, b.z).setColor(color);
        builder.addVertex(b.x + nx, b.y + ny, b.z).setColor(color);
        return 6;
    }

    private static void transformVertex(Vector4f out, float lx, float ly, float lz, Matrix4f rot, Vec3 center, Vec3 cameraPos, Matrix4f viewPose) {
        out.set(lx, ly, lz, 1.0F);
        rot.transform(out);
        Vec3 world = center.add(out.x, out.y, out.z);
        Vector4f view = Render3DUtil.toViewSpace(world, cameraPos, viewPose);
        out.set(view.x, view.y, view.z, 1.0F);
    }

    private static void addQuad(BufferBuilder builder, Vector4f v1, Vector4f v2, Vector4f v3, Vector4f v4, int color) {
        builder.addVertex(v1.x, v1.y, v1.z).setColor(color);
        builder.addVertex(v2.x, v2.y, v2.z).setColor(color);
        builder.addVertex(v3.x, v3.y, v3.z).setColor(color);
        builder.addVertex(v1.x, v1.y, v1.z).setColor(color);
        builder.addVertex(v3.x, v3.y, v3.z).setColor(color);
        builder.addVertex(v4.x, v4.y, v4.z).setColor(color);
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
                () -> "Particles Cube Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                capacity
        );
    }
}