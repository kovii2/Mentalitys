package cr7.mentality.kitty.module.impl.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.platform.NativeImage;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.ThreadLocalRandom;


public final class HitBubble extends Module {

    private static final Identifier PRIMARY_TEXTURE = Identifier.fromNamespaceAndPath("mentality", "images/world/htbuble/bubble.png");

    private static NativeImage cachedImage = null;
    private static boolean imageChecked = false;

    private static final RenderPipeline GLASS_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/hit_bubble_glass"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public final CheckBox themeColor = checkbox("Color From Theme", true);
    public final ColorSetting color = color("Color", ColorUtil.rgba(160, 195, 255, 255)).visible(() -> !themeColor.getValue());
    public final SliderSetting size = slider("Размер", 1.8F, 0.8F, 4.0F, 0.1F);
    public final SliderSetting duration = slider("Длительность ", 1.3F, 0.6F, 3.0F, 0.1F);
    public final SliderSetting spread = slider("Разлет", 0.45F, 0.15F, 1.2F, 0.05F);

    private final List<BubbleInstance> bubbles = new ArrayList<>();
    private GpuBuffer vertexBuffer;

    public HitBubble() {
        super("HitBubble", "Стеклы", Category.RENDER);sub("World");
    }

    public int getColor() {
        return this.themeColor.getValue() ? Theme.getAccentColor() : this.color.getValue();
    }

    private static NativeImage getImage() {
        if (imageChecked) return cachedImage;
        imageChecked = true;
        try {
            var rm = mc.getResourceManager();
            var res = rm.getResource(PRIMARY_TEXTURE);

            if (res.isPresent()) {
                try (InputStream is = res.get().open()) {
                    cachedImage = NativeImage.read(is);
                }
            }
        } catch (Exception ignored) {}
        return cachedImage;
    }

    private static float sampleBrightness(NativeImage img, float u, float v) {
        if (img == null) {
            float dx = u - 0.5f;
            float dy = v - 0.5f;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            return (d > 0.18f && d < 0.47f) ? 1.0f : 0.0f;
        }
        int x = Mth.clamp((int) (u * (img.getWidth() - 1)), 0, img.getWidth() - 1);
        int y = Mth.clamp((int) (v * (img.getHeight() - 1)), 0, img.getHeight() - 1);
        int pixel = img.getPixel(x, y);
        int r = pixel & 0xFF;
        int g = (pixel >> 8) & 0xFF;
        int b = (pixel >> 16) & 0xFF;
        return (r * 299 + g * 587 + b * 114) / (255.0f * 1000.0f);
    }

    @Override
    public void onDisable() {
        this.bubbles.clear();
        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (!isEnabled()) return;
        Entity target = event.getTarget();
        if (target == null) return;

        if (mc.player == null) return;

        Vec3 hitPos;
        if (mc.hitResult instanceof EntityHitResult entityHit && entityHit.getEntity() == target) {
            hitPos = entityHit.getLocation();
        } else {
            hitPos = target.position().add(0, target.getBbHeight() * 0.55D, 0);
        }

        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 dirToAttacker = eyePos.subtract(hitPos).normalize();
        Vec3 spawnPos = hitPos.add(dirToAttacker.scale(0.14D));

        this.bubbles.add(new BubbleInstance(
                spawnPos,
                dirToAttacker,
                this.size.getValue(),
                this.duration.getValue(),
                this.spread.getValue(),
                this.getColor()
        ));
    }

    @EventTarget
    public void onRender3D(LevelRenderEvent event) {
        if (!isEnabled() || this.bubbles.isEmpty()) return;

        if (mc.player == null || mc.gameRenderer == null) return;

        float dt = event.getDeltaTracker() != null ? event.getDeltaTracker().getGameTimeDeltaTicks() : 1.0F;
        float actualDt = Math.max(0.001F, Math.min(0.05F, dt * 0.05F));

        this.bubbles.removeIf(b -> b.update(actualDt));
        if (this.bubbles.isEmpty()) return;

        var target = mc.gameRenderer.mainRenderTarget();
        if (target == null || target.getColorTextureView() == null || target.getDepthTextureView() == null) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cameraPos = camera.position();
        Matrix4f viewPose = Render3DUtil.cameraViewPose(camera);

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(Math.max(this.bubbles.size() * 140 * 64 * DefaultVertexFormat.POSITION_COLOR.getVertexSize(), 8192)),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int drawnVertices = 0;
        Matrix4f rotMatrix = new Matrix4f();
        Vector4f[] p = new Vector4f[]{new Vector4f(), new Vector4f(), new Vector4f(), new Vector4f()};

        for (BubbleInstance bubble : this.bubbles) {
            float progress = bubble.getProgress();
            if (progress >= 1.0F) continue;


            float popScale = 1.0F;
            if (progress < 0.12F) {
                float popT = progress / 0.12F;
                popScale = (float) Math.sin(popT * Math.PI * 0.5F);
            }

            float alpha = 1.0F;
            if (progress > 0.78F) {
                alpha = 1.0F - ((progress - 0.78F) / 0.22F);
            }
            if (alpha <= 0.01F) continue;

            int baseCol = bubble.color;

            float crackIntensity = 0.0F;
            if (progress >= 0.22F) {
                crackIntensity = Math.min(1.0F, (progress - 0.22F) / 0.10F);
            }

            for (GlassPiece shard : bubble.shards) {
                float shardAlpha = alpha * shard.brightness;
                if (shardAlpha <= 0.02F) continue;

                int cFace = applyShade(baseCol, 1.15F, shardAlpha * 0.45F);
                int cEdge = applyShade(baseCol, 2.2F, shardAlpha * (0.15F + crackIntensity * 0.85F));
                float lineWidth = 0.0026F;

                rotMatrix.identity().rotateXYZ(
                        (float) Math.toRadians(shard.curPitch),
                        (float) Math.toRadians(shard.curYaw),
                        (float) Math.toRadians(shard.curRoll)
                );

                for (int i = 0; i < 4; i++) {
                    Vector3f corner = shard.localCorners[i];
                    if (popScale < 0.999F) {
                        corner = new Vector3f(corner).mul(popScale);
                    }
                    transformShardVertex(p[i], corner, rotMatrix, shard.curCenter, cameraPos, viewPose);
                }

                addQuad(builder, p[0], p[1], p[2], p[3], cFace);
                addQuad(builder, p[3], p[2], p[1], p[0], cFace);
                drawnVertices += 12;

                drawnVertices += addLine(builder, p[0], p[1], lineWidth, cEdge);
                drawnVertices += addLine(builder, p[1], p[2], lineWidth, cEdge);
                drawnVertices += addLine(builder, p[2], p[3], lineWidth, cEdge);
                drawnVertices += addLine(builder, p[3], p[0], lineWidth, cEdge);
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

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality HitBubble Glass Shatter",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(GLASS_PIPELINE);
                pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                pass.setVertexBuffer(0, this.vertexBuffer.slice(0, remainingBytes));
                pass.draw(drawnVertices, 1, 0, 0);
            }
        } finally {
            meshData.close();
        }
    }

    private static class GlassPiece {
        public final Vector3f[] localCorners = new Vector3f[4];
        public final Vec3 initialCenter;
        public final Vector3f flyOffset;
        public Vec3 curCenter;

        public final float targetPitch, targetYaw, targetRoll;
        public float curPitch, curYaw, curRoll;
        public final float brightness;

        public GlassPiece(Vec3 center, Vector3f[] cornersRelToCenter, Vector3f flyDir, float travelDist, float brightness) {
            this.initialCenter = center;
            this.curCenter = center;
            this.flyOffset = new Vector3f(flyDir).mul(travelDist);
            this.brightness = brightness;

            for (int i = 0; i < 4; i++) {
                this.localCorners[i] = cornersRelToCenter[i];
            }

            this.targetPitch = (float) ThreadLocalRandom.current().nextDouble(-24, 24);
            this.targetYaw = (float) ThreadLocalRandom.current().nextDouble(-24, 24);
            this.targetRoll = (float) ThreadLocalRandom.current().nextDouble(-24, 24);
        }

        public void update(float progress) {
            if (progress < 0.25F) {
                this.curCenter = this.initialCenter;
                this.curPitch = 0;
                this.curYaw = 0;
                this.curRoll = 0;
                return;
            }

            float shatterT = (progress - 0.25F) / 0.30F;
            float t = Math.min(1.0F, shatterT);
            float ease = 1.0F - (float) Math.pow(1.0F - t, 3.0);

            this.curCenter = this.initialCenter.add(
                    this.flyOffset.x * ease,
                    this.flyOffset.y * ease,
                    this.flyOffset.z * ease
            );

            this.curPitch = this.targetPitch * ease;
            this.curYaw = this.targetYaw * ease;
            this.curRoll = this.targetRoll * ease;
        }
    }

    private static class BubbleInstance {
        public final Vec3 pos;
        public final float maxLife;
        public final int color;
        public float life = 0.0F;
        public final List<GlassPiece> shards = new ArrayList<>();

        public BubbleInstance(Vec3 pos, Vec3 dirToAttacker, float radius, float duration, float spreadForce, int color) {
            this.pos = pos;
            this.maxLife = duration;
            this.color = color;

            Vector3f forward = new Vector3f((float) dirToAttacker.x, (float) dirToAttacker.y, (float) dirToAttacker.z).normalize();
            Vector3f tempUp = Math.abs(forward.y) > 0.9F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
            Vector3f right = new Vector3f(forward).cross(tempUp).normalize();
            Vector3f up = new Vector3f(right).cross(forward).normalize();

            NativeImage img = getImage();

            int rings = 4;
            int sectors = 22;

            float[][][] grid = new float[rings + 1][sectors + 1][2];

            for (int r = 0; r <= rings; r++) {
                float baseR = 0.16f + (r / (float) rings) * 0.32f;
                for (int s = 0; s < sectors; s++) {
                    float baseAngle = (float) ((s / (double) sectors) * Math.PI * 2.0);

                    float rJitter = (r == 0 || r == rings) ? 0.0f : (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.035f;
                    float aJitter = (ThreadLocalRandom.current().nextFloat() - 0.5f) * (float) (Math.PI / (sectors * 1.5f));

                    float curR = baseR + rJitter;
                    float curA = baseAngle + aJitter;

                    grid[r][s][0] = curR * (float) Math.cos(curA);
                    grid[r][s][1] = curR * (float) Math.sin(curA);
                }
                grid[r][sectors][0] = grid[r][0][0];
                grid[r][sectors][1] = grid[r][0][1];
            }

            for (int r = 0; r < rings; r++) {
                for (int s = 0; s < sectors; s++) {
                    float[] p0 = grid[r][s];
                    float[] p1 = grid[r + 1][s];
                    float[] p2 = grid[r + 1][s + 1];
                    float[] p3 = grid[r][s + 1];

                    float cx2D = (p0[0] + p1[0] + p2[0] + p3[0]) * 0.25f;
                    float cy2D = (p0[1] + p1[1] + p2[1] + p3[1]) * 0.25f;

                    float uMid = 0.5f + cx2D;
                    float vMid = 0.5f + cy2D;
                    float b = sampleBrightness(img, uMid, vMid);

                    if (b < 0.12f) continue;

                    float cx = cx2D * radius;
                    float cy = cy2D * radius;

                    Vec3 shardWorldCenter = pos.add(
                            right.x * cx + up.x * cy,
                            right.y * cx + up.y * cy,
                            right.z * cx + up.z * cy
                    );

                    float[][] corners2D = new float[][]{p0, p1, p2, p3};
                    Vector3f[] localCorners = new Vector3f[4];
                    for (int i = 0; i < 4; i++) {
                        float lx = corners2D[i][0] * radius - cx;
                        float ly = corners2D[i][1] * radius - cy;
                        localCorners[i] = new Vector3f(
                                right.x * lx + up.x * ly,
                                right.y * lx + up.y * ly,
                                right.z * lx + up.z * ly
                        );
                    }

                    Vector3f flyDir = new Vector3f(
                            right.x * cx + up.x * cy,
                            right.y * cx + up.y * cy,
                            right.z * cx + up.z * cy
                    ).normalize();

                    flyDir.add(
                            (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.35f,
                            (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.35f,
                            (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.45f
                    ).normalize();

                    float travelDist = (0.16f + ThreadLocalRandom.current().nextFloat() * 0.18f) * spreadForce;

                    this.shards.add(new GlassPiece(shardWorldCenter, localCorners, flyDir, travelDist, b));
                }
            }
        }

        public boolean update(float dt) {
            this.life += dt;
            float progress = getProgress();
            for (GlassPiece shard : this.shards) {
                shard.update(progress);
            }
            return this.life >= this.maxLife;
        }

        public float getProgress() {
            return Math.min(1.0F, this.life / this.maxLife);
        }
    }

    private static void transformShardVertex(Vector4f out, Vector3f local, Matrix4f rot, Vec3 shardCenter, Vec3 cameraPos, Matrix4f viewPose) {
        out.set(local.x, local.y, local.z, 1.0F);
        rot.transform(out);
        Vec3 world = shardCenter.add(out.x, out.y, out.z);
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
        int capacity = Math.max(byteSize + byteSize / 2, 32 * 1024);
        this.vertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "HitBubble Glass Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                capacity
        );
    }
}