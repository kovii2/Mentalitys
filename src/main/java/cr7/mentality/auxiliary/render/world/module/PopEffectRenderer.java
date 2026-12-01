package cr7.mentality.auxiliary.render.world.module;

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
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.auxiliary.render.world.particles.ParticlesWorldRenderer;
import cr7.mentality.kitty.module.impl.render.PopEffect;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.ThreadLocalRandom;

import static cr7.mentality.IMinecraft.mc;

public final class PopEffectRenderer {

    private final ParticlesWorldRenderer particleRenderer = new ParticlesWorldRenderer();
    private final List<ParticlesWorldRenderer.Sprite> spriteBatch = new ArrayList<>();
    private final List<PopParticle> particles = new ArrayList<>();
    private final List<GlowBeam> beams = new ArrayList<>();

    private long lastFrameTime = System.currentTimeMillis();
    private GpuBuffer vertexBuffer;

    private static final RenderPipeline GLOW_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/pop_glow_beam"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private static final RenderPipeline GLOW_PIPELINE_THROUGH_WALLS = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/pop_glow_beam_esp"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static class GlowBeam {
        public final Vec3 pos;
        public final long spawnTime;
        public final long strikeDelayMs;
        public final long durationMs;
        public final int color;
        public final float width;
        public final float height;
        public final boolean isMini;

        public GlowBeam(Vec3 pos, long strikeDelayMs, long durationMs, int color, float width, float height, boolean isMini) {
            this.pos = pos;
            this.spawnTime = System.currentTimeMillis();
            this.strikeDelayMs = strikeDelayMs;
            this.durationMs = durationMs;
            this.color = color;
            this.width = width;
            this.height = height;
            this.isMini = isMini;
        }

        public float getLifeProgress() {
            long elapsed = System.currentTimeMillis() - (this.spawnTime + this.strikeDelayMs);
            if (elapsed < 0) return -1.0F;
            return Math.min(1.0F, elapsed / (float) this.durationMs);
        }

        public boolean isDead() {
            return (System.currentTimeMillis() - (this.spawnTime + this.strikeDelayMs)) >= this.durationMs;
        }
    }

    public static class PopParticle {
        Vec3 pos;
        Vec3 velocity;
        Entity target;
        long startTime;
        long durationMs;
        float baseSize;
        int color;
        boolean isHelix;
        boolean isSelfFirstPerson;
        double helixAngle;
        double initialRadius;
        double initialHeight;
        double helixSpeed;

        public PopParticle(Vec3 pos, Vec3 velocity, Entity target, long durationMs, float baseSize, int color, boolean isSelfFirstPerson) {
            this.pos = pos;
            this.velocity = velocity;
            this.target = target;
            this.startTime = System.currentTimeMillis();
            this.durationMs = durationMs;
            this.baseSize = baseSize;
            this.color = color;
            this.isHelix = false;
            this.isSelfFirstPerson = isSelfFirstPerson;
        }

        public static PopParticle createHelix(Entity target, double startAngle, double radius, double height, double speed, long durationMs, float size, int color, boolean isFirstPerson) {
            PopParticle p = new PopParticle(target.position().add(0, height, 0), Vec3.ZERO, target, durationMs, size, color, isFirstPerson);
            p.isHelix = true;
            p.helixAngle = startAngle;
            p.initialRadius = radius;
            p.initialHeight = height;
            p.helixSpeed = speed;
            return p;
        }

        public float getProgress() {
            return Math.min(1.0F, (System.currentTimeMillis() - this.startTime) / (float) this.durationMs);
        }

        public boolean isDead() {
            return getProgress() >= 1.0F;
        }

        public void update(float dt, float speedScale) {
            float progress = getProgress();

            Vec3 targetCenter;
            if (this.isSelfFirstPerson && mc.player != null) {
                Vec3 look = mc.player.getViewVector(1.0F);
                targetCenter = mc.gameRenderer.mainCamera().position().add(look.scale(1.2));
            } else if (this.target != null && this.target.isAlive()) {
                targetCenter = this.target.position().add(0, this.target.getBbHeight() * 0.5, 0);
            } else {
                targetCenter = this.pos;
            }

            if (this.isHelix) {
                this.helixAngle += this.helixSpeed * dt * 7.5 * speedScale;

                double currentRadius = this.initialRadius;
                double currentHeight = this.initialHeight;

                if (progress > 0.2F) {
                    float pull = (progress - 0.2F) / 0.8F;
                    float ease = pull * pull * (3.0F - 2.0F * pull);
                    currentRadius = this.initialRadius * (1.0 - ease * 0.95);
                    currentHeight = this.initialHeight * (1.0 - ease * 0.9);
                }

                if (this.isSelfFirstPerson && mc.player != null) {
                    Vec3 camPos = mc.gameRenderer.mainCamera().position();
                    Vec3 look = mc.player.getViewVector(1.0F);
                    Vec3 up = new Vec3(0, 1, 0);
                    Vec3 right = look.cross(up).normalize();
                    Vec3 actualUp = right.cross(look).normalize();

                    double xOffset = Math.cos(this.helixAngle) * currentRadius;
                    double yOffset = Math.sin(this.helixAngle) * currentRadius;

                    this.pos = camPos.add(look.scale(1.0 + currentHeight * 0.1))
                            .add(right.scale(xOffset))
                            .add(actualUp.scale(yOffset));
                } else {
                    double curX = targetCenter.x + Math.cos(this.helixAngle) * currentRadius;
                    double curY = (this.target != null ? this.target.getY() : targetCenter.y) + currentHeight;
                    double curZ = targetCenter.z + Math.sin(this.helixAngle) * currentRadius;
                    this.pos = new Vec3(curX, curY, curZ);
                }

            } else if (this.target != null) {
                if (progress > 0.2F) {
                    Vec3 toTarget = targetCenter.subtract(this.pos);
                    if (toTarget.length() > 0.1) {
                        Vec3 desiredVel = toTarget.normalize().scale((4.0 + progress * 8.0) * speedScale);
                        this.velocity = this.velocity.lerp(desiredVel, Math.min(1.0, dt * 7.0 * speedScale));
                    }
                } else {
                    this.velocity = this.velocity.scale(Math.pow(0.35, dt));
                }
                this.pos = this.pos.add(this.velocity.scale(dt * 20.0 * speedScale));
            } else {
                this.velocity = this.velocity.scale(Math.pow(0.5, dt)).add(0, -0.65 * dt, 0);
                this.pos = this.pos.add(this.velocity.scale(dt * 20.0 * speedScale));
            }
        }
    }

    public synchronized boolean hasActive() {
        return !this.particles.isEmpty() || !this.beams.isEmpty();
    }


    public synchronized void spawnGlowCluster(Vec3 centerPos, int primaryColor, int secondaryColor, PopEffect module) {
        long dur = (long) (module.lifetime.getValue() * 1000.0F);

        this.beams.add(new GlowBeam(centerPos, 0, dur, primaryColor, 1.85F, 42.0F, false));

        int miniCount = 3;
        double baseRadius = 0.95;
        for (int i = 0; i < miniCount; i++) {
            double angle = (i * (Math.PI * 2.0 / miniCount)) + ThreadLocalRandom.current().nextDouble(-0.35, 0.35);
            double dist = baseRadius + ThreadLocalRandom.current().nextDouble(-0.25, 0.45);
            Vec3 miniPos = centerPos.add(Math.cos(angle) * dist, 0, Math.sin(angle) * dist);

            long delay = ThreadLocalRandom.current().nextLong(30, 95);
            long miniDur = (long) (dur * 0.75F);
            int col = (i % 2 == 0) ? secondaryColor : primaryColor;

            this.beams.add(new GlowBeam(miniPos, delay, miniDur, col, 0.65F, 28.0F, true));
        }
    }

    public synchronized void spawnTotemBeam(Entity target, PopEffect module) {
        boolean isSelf1stPerson = (target == mc.player && mc.options.getCameraType().isFirstPerson());
        Vec3 pos = target.position();

        int gold = ColorUtil.rgba(255, 215, 45, 255);
        int green = ColorUtil.rgba(45, 245, 140, 255);

        spawnGlowCluster(pos, gold, green, module);

        long dur = (long) (module.lifetime.getValue() * 1000.0F);
        int totalParticles = (int) module.count.getValue().floatValue();
        for (int i = 0; i < totalParticles; i++) {
            int arm = i % 3;
            double baseAngle = (arm * (Math.PI * 2.0 / 3.0)) + ThreadLocalRandom.current().nextDouble(0.4);
            double height = isSelf1stPerson ? ThreadLocalRandom.current().nextDouble() * 2.0 : ThreadLocalRandom.current().nextDouble() * 14.0;
            double radius = isSelf1stPerson ? 0.6 + ThreadLocalRandom.current().nextDouble(0.8) : 1.0 + (height / 14.0) * 1.8;
            double rotSpeed = 0.8 + ThreadLocalRandom.current().nextDouble(0.4);
            int col = (i % 2 == 0) ? gold : green;

            this.particles.add(PopParticle.createHelix(target, baseAngle, radius, height, rotSpeed, dur, module.size.getValue() * 0.85F, col, isSelf1stPerson));
        }
    }

    public synchronized void spawnTotemExplosion(Entity target, PopEffect module) {
        boolean isSelf1stPerson = (target == mc.player && mc.options.getCameraType().isFirstPerson());
        int particleCount = (int) module.count.getValue().floatValue();
        float baseSize = module.size.getValue();

        Vec3 startPos;
        if (isSelf1stPerson && mc.player != null) {
            Vec3 look = mc.player.getViewVector(1.0F);
            startPos = mc.gameRenderer.mainCamera().position().add(look.scale(0.8));
        } else {
            startPos = target.position().add(0, target.getBbHeight() * 0.5, 0);
        }

        long dur = (long) (module.lifetime.getValue() * 1000.0F);
        int gold = ColorUtil.rgba(255, 215, 30, 255);
        int green = ColorUtil.rgba(40, 245, 120, 255);

        for (int i = 0; i < particleCount; i++) {
            Vec3 vel = randomSphereVector().scale(0.5 + ThreadLocalRandom.current().nextDouble(0.65));
            int col = ThreadLocalRandom.current().nextBoolean() ? gold : green;
            this.particles.add(new PopParticle(startPos, vel, target, dur, baseSize, col, isSelf1stPerson));
        }
    }

    public synchronized void spawnKillBeam(Vec3 pos, PopEffect module) {
        int col = module.getEffectColor();
        int whiteAccent = ColorUtil.rgba(255, 255, 255, 255);

        spawnGlowCluster(pos, col, whiteAccent, module);

        long dur = (long) (module.lifetime.getValue() * 1000.0F);
        for (int i = 0; i < 35; i++) {
            Vec3 vel = new Vec3((ThreadLocalRandom.current().nextDouble() - 0.5) * 0.5, 0.2 + ThreadLocalRandom.current().nextDouble(0.45), (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.5);
            this.particles.add(new PopParticle(pos.add(0, 0.2, 0), vel, null, dur / 2, module.size.getValue() * 0.85F, col, false));
        }
    }

    public synchronized void spawnKillExplosion(Vec3 pos, PopEffect module) {
        int count = (int) module.count.getValue().floatValue();
        int col = module.getEffectColor();
        long dur = (long) (module.lifetime.getValue() * 1000.0F);

        for (int i = 0; i < count; i++) {
            Vec3 vel = randomSphereVector().scale(0.45 + ThreadLocalRandom.current().nextDouble(0.6));
            this.particles.add(new PopParticle(pos, vel, null, dur, module.size.getValue(), col, false));
        }
    }

    public synchronized void render(PopEffect module, float tickDelta) {
        if (mc.level == null || mc.gameRenderer == null) return;

        long now = System.currentTimeMillis();
        float dt = Math.min(0.1F, (now - this.lastFrameTime) / 1000.0F);
        this.lastFrameTime = now;

        float speedScale = module.speed.getValue();
        float brightness = module.brightness.getValue();
        boolean throughWalls = module.throughWalls.getValue();

        this.beams.removeIf(GlowBeam::isDead);

        Iterator<PopParticle> pIt = this.particles.iterator();
        while (pIt.hasNext()) {
            PopParticle p = pIt.next();
            if (p.isDead()) {
                pIt.remove();
                continue;
            }
            p.update(dt, speedScale);
        }

        if (!this.beams.isEmpty()) {
            renderGlowBeams(module, throughWalls);
        }

        this.spriteBatch.clear();
        for (PopParticle p : this.particles) {
            float progress = p.getProgress();
            float alphaFactor = (float) Math.sin((1.0F - progress) * (Math.PI * 0.5));
            int pAlpha = (int) (ColorUtil.alpha(p.color) * alphaFactor);
            int drawColor = ColorUtil.withAlpha(p.color, pAlpha);

            float currentSize = p.baseSize * (0.5F + 0.5F * alphaFactor);
            this.spriteBatch.add(new ParticlesWorldRenderer.Sprite(p.pos, currentSize, drawColor));
        }

        if (!this.spriteBatch.isEmpty()) {
            this.particleRenderer.render(this.spriteBatch, brightness, throughWalls, true);
        }
    }

    private void renderGlowBeams(PopEffect module, boolean throughWalls) {
        var targetRT = mc.gameRenderer.mainRenderTarget();
        if (targetRT == null || targetRT.getColorTextureView() == null || targetRT.getDepthTextureView() == null) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 camPos = camera.position();
        Matrix4f viewPose = Render3DUtil.cameraViewPose(camera);

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(128 * 1024),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int totalVertices = 0;

        for (GlowBeam beam : this.beams) {
            float progress = beam.getLifeProgress();
            if (progress < 0.0F || progress >= 1.0F) continue;

            float strikeDrop = Math.min(1.0F, progress / 0.08F);
            float currentHeight = beam.height * strikeDrop;

            float alphaFactor;
            if (progress < 0.12F) {
                alphaFactor = progress / 0.12F;
            } else {
                alphaFactor = (float) Math.pow(1.0F - (progress - 0.12F) / 0.88F, 1.8);
            }
            if (alphaFactor <= 0.001F) continue;

            int beamColor = beam.color;
            float w = beam.width;

            double dx = camPos.x - beam.pos.x;
            double dz = camPos.z - beam.pos.z;
            double distXZ = Math.sqrt(dx * dx + dz * dz);
            if (distXZ < 0.001) continue;

            double sideX = -dz / distXZ;
            double sideZ = dx / distXZ;

            totalVertices += addGlowRibbon(builder, beam.pos, currentHeight, sideX, sideZ,
                    w * 0.15F,
                    ColorUtil.rgba(255, 255, 255, (int) (255 * alphaFactor)),
                    ColorUtil.rgba(255, 255, 255, 0),
                    camPos, viewPose);
            int midCol = ColorUtil.multiplyAlpha(beamColor, 0.85F * alphaFactor);
            int midColTop = ColorUtil.multiplyAlpha(beamColor, 0.0F);
            totalVertices += addGlowRibbon(builder, beam.pos, currentHeight, sideX, sideZ,
                    w * 0.45F,
                    midCol,
                    midColTop,
                    camPos, viewPose);

            int haloCol = ColorUtil.multiplyAlpha(beamColor, 0.30F * alphaFactor);
            int haloColTop = ColorUtil.multiplyAlpha(beamColor, 0.0F);
            totalVertices += addGlowRibbon(builder, beam.pos, currentHeight, sideX, sideZ,
                    w * 1.55F,
                    haloCol,
                    haloColTop,
                    camPos, viewPose);

            Vec3 groundPos = beam.pos.add(0, 0.02, 0);
            totalVertices += addSoftDisc(builder, groundPos, w * 0.85F,
                    ColorUtil.multiplyAlpha(0xFFFFFFFF, 0.9F * alphaFactor),
                    ColorUtil.multiplyAlpha(beamColor, 0.0F),
                    camPos, viewPose);

            float shockProgress = Math.min(1.0F, progress * 3.0F);
            float shockRadius = (w * 0.3F) + shockProgress * (w * 1.4F);
            float shockAlpha = (1.0F - shockProgress) * alphaFactor * 0.7F;
            if (shockAlpha > 0.01F) {
                totalVertices += addSoftDisc(builder, groundPos, shockRadius,
                        ColorUtil.multiplyAlpha(beamColor, shockAlpha),
                        ColorUtil.multiplyAlpha(beamColor, 0.0F),
                        camPos, viewPose);
            }
        }

        if (totalVertices <= 0) return;

        MeshData meshData = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = meshData.vertexBuffer();
            int remainingBytes = vertexData.remaining();
            ensureVertexCapacity(remainingBytes);
            device.createCommandEncoder().writeToBuffer(this.vertexBuffer.slice(0, remainingBytes), vertexData);

            RenderPipeline pipeline = throughWalls ? GLOW_PIPELINE_THROUGH_WALLS : GLOW_PIPELINE;

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "PopEffect Glow Strike Pass",
                    targetRT.getColorTextureView(),
                    Optional.empty(),
                    targetRT.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(pipeline);
                pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                pass.setVertexBuffer(0, this.vertexBuffer.slice(0, remainingBytes));
                pass.draw(totalVertices, 1, 0, 0);
            }
        } finally {
            meshData.close();
        }
    }


    private static int addGlowRibbon(BufferBuilder b, Vec3 basePos, float height, double sideX, double sideZ,
                                     float halfWidth, int centerBottomColor, int centerTopColor,
                                     Vec3 camPos, Matrix4f viewPose) {

        int zeroBottomColor = ColorUtil.multiplyAlpha(centerBottomColor, 0.0F);
        int zeroTopColor = ColorUtil.multiplyAlpha(centerTopColor, 0.0F);

        Vector4f vBottomLeft = Render3DUtil.toViewSpace(new Vec3(basePos.x - sideX * halfWidth, basePos.y, basePos.z - sideZ * halfWidth), camPos, viewPose);
        Vector4f vBottomCenter = Render3DUtil.toViewSpace(basePos, camPos, viewPose);
        Vector4f vBottomRight = Render3DUtil.toViewSpace(new Vec3(basePos.x + sideX * halfWidth, basePos.y, basePos.z + sideZ * halfWidth), camPos, viewPose);

        Vector4f vTopLeft = Render3DUtil.toViewSpace(new Vec3(basePos.x - sideX * halfWidth, basePos.y + height, basePos.z - sideZ * halfWidth), camPos, viewPose);
        Vector4f vTopCenter = Render3DUtil.toViewSpace(basePos.add(0, height, 0), camPos, viewPose);
        Vector4f vTopRight = Render3DUtil.toViewSpace(new Vec3(basePos.x + sideX * halfWidth, basePos.y + height, basePos.z + sideZ * halfWidth), camPos, viewPose);

        b.addVertex(vBottomLeft.x, vBottomLeft.y, vBottomLeft.z).setColor(zeroBottomColor);
        b.addVertex(vBottomCenter.x, vBottomCenter.y, vBottomCenter.z).setColor(centerBottomColor);
        b.addVertex(vTopCenter.x, vTopCenter.y, vTopCenter.z).setColor(centerTopColor);

        b.addVertex(vBottomLeft.x, vBottomLeft.y, vBottomLeft.z).setColor(zeroBottomColor);
        b.addVertex(vTopCenter.x, vTopCenter.y, vTopCenter.z).setColor(centerTopColor);
        b.addVertex(vTopLeft.x, vTopLeft.y, vTopLeft.z).setColor(zeroTopColor);

        b.addVertex(vBottomCenter.x, vBottomCenter.y, vBottomCenter.z).setColor(centerBottomColor);
        b.addVertex(vBottomRight.x, vBottomRight.y, vBottomRight.z).setColor(zeroBottomColor);
        b.addVertex(vTopRight.x, vTopRight.y, vTopRight.z).setColor(zeroTopColor);

        b.addVertex(vBottomCenter.x, vBottomCenter.y, vBottomCenter.z).setColor(centerBottomColor);
        b.addVertex(vTopRight.x, vTopRight.y, vTopRight.z).setColor(zeroTopColor);
        b.addVertex(vTopCenter.x, vTopCenter.y, vTopCenter.z).setColor(centerTopColor);

        return 12;
    }


    private static int addSoftDisc(BufferBuilder b, Vec3 center, float radius, int innerColor, int outerColor,
                                   Vec3 camPos, Matrix4f viewPose) {
        Vector4f centerV = Render3DUtil.toViewSpace(center, camPos, viewPose);
        int segments = 18;
        double step = (Math.PI * 2.0) / segments;

        for (int i = 0; i < segments; i++) {
            double a1 = i * step;
            double a2 = (i + 1) * step;

            Vector4f v1 = Render3DUtil.toViewSpace(new Vec3(center.x + Math.cos(a1) * radius, center.y, center.z + Math.sin(a1) * radius), camPos, viewPose);
            Vector4f v2 = Render3DUtil.toViewSpace(new Vec3(center.x + Math.cos(a2) * radius, center.y, center.z + Math.sin(a2) * radius), camPos, viewPose);

            b.addVertex(centerV.x, centerV.y, centerV.z).setColor(innerColor);
            b.addVertex(v1.x, v1.y, v1.z).setColor(outerColor);
            b.addVertex(v2.x, v2.y, v2.z).setColor(outerColor);
        }
        return segments * 3;
    }

    private void ensureVertexCapacity(int byteSize) {
        if (this.vertexBuffer != null && this.vertexBuffer.size() >= byteSize) return;
        if (this.vertexBuffer != null) this.vertexBuffer.close();
        int capacity = Math.max(byteSize + byteSize / 2, 64 * 1024);
        this.vertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "PopEffect Glow Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                capacity
        );
    }

    public static void release(PopEffectRenderer renderer) {
        if (renderer != null) {
            renderer.clear();
        }
    }

    public synchronized void clear() {
        this.particles.clear();
        this.beams.clear();
        this.spriteBatch.clear();
        this.particleRenderer.release();
        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }
    }

    private static Vec3 randomSphereVector() {
        double theta = ThreadLocalRandom.current().nextDouble() * Math.PI * 2.0;
        double phi = Math.acos(ThreadLocalRandom.current().nextDouble() * 2.0 - 1.0);
        double sinPhi = Math.sin(phi);
        return new Vec3(sinPhi * Math.cos(theta), Math.cos(phi), sinPhi * Math.sin(theta));
    }
}