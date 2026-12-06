package cr7.mentality.auxiliary.render.impl.module;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.kitty.render.util.FullscreenQuad;
import cr7.mentality.auxiliary.render.impl.PiplinePost;
import cr7.mentality.auxiliary.render.impl.snow.SnowCover;
import cr7.mentality.auxiliary.render.impl.snow.SnowFootprints;
import cr7.mentality.kitty.module.impl.render.Ambience;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Random;


public class WinterRenderer implements IMinecraft {
    private static final int MAX_FLAKES = 9000;
    private static final float FLAKE_RADIUS = 0.016F;
    private static final float FLAKE_MIN_ANGULAR_RADIUS = 0.0011F;
    private static final float FALL_SPEED_BASE = 1.7F;
    private static final float FADE_IN_SECONDS = 0.45F;
    private static final float FOOTPRINT_LIFE = 14.0F;

    private static final int SNOW_UNIFORM_SIZE = new Std140SizeCalculator().putMat4f().get();
    private static final int FOG_UNIFORM_SIZE = new Std140SizeCalculator()
            .putMat4f()
            .putMat4f()
            .putVec4()
            .putVec4()
            .putVec4()
            .putVec4()
            .get();

    private final SnowCover cover = new SnowCover();
    private final SnowFootprints footprints = new SnowFootprints();
    private final Random random = new Random();

    private final float[] flakeX = new float[MAX_FLAKES];
    private final float[] flakeY = new float[MAX_FLAKES];
    private final float[] flakeZ = new float[MAX_FLAKES];
    private final float[] flakeSize = new float[MAX_FLAKES];
    private final float[] flakeAlpha = new float[MAX_FLAKES];
    private final float[] flakePhase = new float[MAX_FLAKES];
    private final float[] flakeRate = new float[MAX_FLAKES];
    private final float[] flakeFall = new float[MAX_FLAKES];
    private final float[] flakeAge = new float[MAX_FLAKES];
    private int flakeCount;

    private final GpuBuffer snowUniforms = uniformBuffer("ambience snow ubo", SNOW_UNIFORM_SIZE);
    private final GpuBuffer fogUniforms = uniformBuffer("ambience winter fog ubo", FOG_UNIFORM_SIZE);
    private final ByteBufferBuilder snowVertices = new ByteBufferBuilder(16 * 1024 * 1024);
    private final ByteBufferBuilder flakeVertices = new ByteBufferBuilder(4 * 1024 * 1024);
    private GpuBuffer vertexBuffer;

    private float coverProgress;
    private float seconds;
    private long lastFrameNanos;
    private double windX;
    private double windZ;
    private Object levelRef;

    public void render(Ambience module, CameraRenderState cameraState) {
        if (module == null || !module.isState() || !module.usesWinter()) {
            clearVisuals();
            return;
        }

        if (cameraState == null || !cameraState.initialized || mc.level == null || mc.player == null || mc.gameRenderer == null) {
            clearVisuals();
            return;
        }

        if (this.levelRef != mc.level) {
            this.levelRef = mc.level;
            this.flakeCount = 0;
            this.coverProgress = 0.0F;
            this.cover.reset();
            this.footprints.clear();
        }

        float dt = frameDelta();
        this.seconds += dt;

        int weather = module.winterWeatherIndex();
        int quality = module.winterQualityLevel();
        float strength = Math.max(0.05F, module.getWinterStrength());
        float speedSetting = Math.max(0.1F, module.getWinterSpeed());
        float depth = Math.max(0.02F, module.getWinterHeight());

        float coverRate = (0.55F + strength) / 9.0F * (weather == 2 ? 1.7F : (weather == 1 ? 1.25F : 1.0F));
        this.coverProgress = Mth.clamp(this.coverProgress + dt * coverRate, 0.0F, 1.0F);

        float camX = (float) cameraState.pos.x;
        float camY = (float) cameraState.pos.y;
        float camZ = (float) cameraState.pos.z;

        int coverRadius = quality == 0 ? 32 : (quality == 2 ? 56 : 44);
        this.cover.scan(mc.level, camX, camZ, coverRadius);

        updateWind(weather, strength);

        float footprintLife = weather == 2
                ? FOOTPRINT_LIFE / (1.0F + 8.0F * strength)
                : (weather == 1 ? FOOTPRINT_LIFE / (1.0F + 2.0F * strength) : FOOTPRINT_LIFE);
        this.footprints.update(this.cover, this.coverProgress, dt, footprintLife);

        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        if (!valid(target)) {
            return;
        }

        Matrix4f projection = Render3DUtil.levelProjectionCopy();
        if (projection == null) {
            return;
        }
        Matrix4f mvp = new Matrix4f(projection).mul(cameraState.viewRotationMatrix);

        Camera camera = mc.gameRenderer.mainCamera();
        float yawRad = (float) Math.toRadians(camera.yRot());
        float fwdX = -Mth.sin(yawRad);
        float fwdZ = Mth.cos(yawRad);

        if (this.coverProgress > 0.001F) {
            this.snowVertices.clear();
            BufferBuilder builder = new BufferBuilder(this.snowVertices, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
            int vertices = this.cover.render(builder, camX, camY, camZ, this.coverProgress, depth, 1.0F, fwdX, fwdZ);
            vertices += this.footprints.render(builder, camX, camY, camZ, this.cover, this.coverProgress, depth, 1.0F, footprintLife);
            if (vertices > 0) {
                draw(builder, vertices, PiplinePost.WORLD_SNOW, target, mvp, this.snowVertices);
            }
        }

        simulateFlakes(cameraState, dt, weather, strength, speedSetting, quality);
        drawFlakes(target, mvp, cameraState);

        renderFog(cameraState, weather, strength, target);
    }

    private void updateWind(int weather, float strength) {
        double turn = this.seconds * 0.02 + Math.sin(this.seconds * 0.45) * 0.35;
        double gust = 1.0 + Math.sin(this.seconds * 0.9) * 0.35 + Math.sin(this.seconds * 2.3) * 0.15;
        double base = weather == 2 ? 16.0 : 2.6;
        double speed = strength * base * gust;
        this.windX = Math.cos(turn) * speed;
        this.windZ = Math.sin(turn) * speed;
    }

    private void simulateFlakes(CameraRenderState cameraState, float dt, int weather,
                                float strength, float speedSetting, int quality) {
        float radius = 8.0F + quality * 3.0F + strength * 4.0F;
        float qualityDensity = quality == 0 ? 0.7F : (quality == 2 ? 1.6F : 1.0F);
        double area = Math.PI * radius * radius;
        int target = (int) Mth.clamp(area * qualityDensity * 9.0D * strength, 0.0D, MAX_FLAKES);

        float camX = (float) cameraState.pos.x;
        float camY = (float) cameraState.pos.y;
        float camZ = (float) cameraState.pos.z;
        float turbulence = 0.55F * strength;
        float fallBase = FALL_SPEED_BASE * speedSetting * (weather == 2 ? 2.4F : 1.0F);
        double maxDistSq = radius * 1.25D * radius * 1.25D;

        for (int i = this.flakeCount - 1; i >= 0; i--) {
            float phase = this.flakePhase[i];
            float rate = this.flakeRate[i];
            float turbX = Mth.sin(this.seconds * rate + phase) * turbulence;
            float turbZ = Mth.cos(this.seconds * rate * 0.83F + phase * 1.7F) * turbulence;

            float vx = (float) this.windX + turbX;
            float vy = -fallBase * this.flakeFall[i];
            float vz = (float) this.windZ + turbZ;

            this.flakeX[i] += vx * dt;
            this.flakeY[i] += vy * dt;
            this.flakeZ[i] += vz * dt;

            float dx = this.flakeX[i] - camX;
            float dz = this.flakeZ[i] - camZ;

            boolean dead = this.flakeY[i] <= camY - 6.0F
                    || this.flakeY[i] > camY + 17.0F
                    || dx * dx + dz * dz > maxDistSq;

            if (dead) {
                if (i < target) {
                    spawnFlake(i, camX, camY, camZ, radius);
                } else {
                    this.flakeCount--;
                    moveFlake(this.flakeCount, i);
                }
                continue;
            }

            this.flakeAge[i] += dt;
        }

        while (this.flakeCount < target && this.flakeCount < MAX_FLAKES) {
            spawnFlake(this.flakeCount, camX, camY, camZ, radius);
            this.flakeCount++;
        }
    }

    private void moveFlake(int from, int to) {
        if (from == to) {
            return;
        }
        this.flakeX[to] = this.flakeX[from];
        this.flakeY[to] = this.flakeY[from];
        this.flakeZ[to] = this.flakeZ[from];
        this.flakeSize[to] = this.flakeSize[from];
        this.flakeAlpha[to] = this.flakeAlpha[from];
        this.flakePhase[to] = this.flakePhase[from];
        this.flakeRate[to] = this.flakeRate[from];
        this.flakeFall[to] = this.flakeFall[from];
        this.flakeAge[to] = this.flakeAge[from];
    }

    private void spawnFlake(int index, float camX, float camY, float camZ, float radius) {
        double angle = this.random.nextDouble() * Math.PI * 2.0D;
        double distance = radius * Math.sqrt(this.random.nextDouble());

        this.flakeX[index] = camX + (float) (Math.cos(angle) * distance);
        this.flakeZ[index] = camZ + (float) (Math.sin(angle) * distance);
        this.flakeY[index] = camY + 0.5F + this.random.nextFloat() * 8.0F;
        this.flakeSize[index] = 0.55F + this.random.nextFloat() * 0.9F;
        this.flakeAlpha[index] = 0.45F + this.random.nextFloat() * 0.55F;
        this.flakePhase[index] = this.random.nextFloat() * 6.2831855F;
        this.flakeRate[index] = 1.2F + this.random.nextFloat() * 2.2F;
        this.flakeFall[index] = 0.6F + this.random.nextFloat() * 0.9F;
        this.flakeAge[index] = 0.0F;
    }

    private void drawFlakes(RenderTarget target, Matrix4f mvp, CameraRenderState cameraState) {
        if (this.flakeCount <= 0) {
            return;
        }

        Camera camera = mc.gameRenderer.mainCamera();
        float yawRad = (float) Math.toRadians(camera.yRot());
        float pitchRad = (float) Math.toRadians(camera.xRot());
        float cosYaw = Mth.cos(yawRad);
        float sinYaw = Mth.sin(yawRad);
        float cosPitch = Mth.cos(pitchRad);
        float sinPitch = Mth.sin(pitchRad);

        float fwdX = -sinYaw * cosPitch;
        float fwdY = -sinPitch;
        float fwdZ = cosYaw * cosPitch;

        float camX = (float) cameraState.pos.x;
        float camY = (float) cameraState.pos.y;
        float camZ = (float) cameraState.pos.z;

        float rightX = -cosYaw;
        float rightY = 0.0F;
        float rightZ = -sinYaw;
        float upX = rightY * fwdZ - rightZ * fwdY;
        float upY = rightZ * fwdX - rightX * fwdZ;
        float upZ = rightX * fwdY - rightY * fwdX;

        float lightNorm = Mth.clamp(1.0F - (mc.level.getSkyDarken() / 15.0F), 0.40F, 1.0F);
        float effLight = 0.08F + 0.92F * (float) Math.pow(lightNorm, 1.10F);
        int baseRed = Mth.clamp(Math.round(255.0F * Mth.lerp(lightNorm, 0.64F, 1.0F) * effLight), 0, 255);
        int baseGreen = Mth.clamp(Math.round(255.0F * Mth.lerp(lightNorm, 0.72F, 1.0F) * effLight), 0, 255);
        int baseBlue = Mth.clamp(Math.round(255.0F * Mth.lerp(lightNorm, 0.96F, 1.0F) * effLight), 0, 255);
        int tint = (baseRed << 16) | (baseGreen << 8) | baseBlue;

        float baseRadius = FLAKE_RADIUS;
        this.flakeVertices.clear();
        BufferBuilder builder = new BufferBuilder(this.flakeVertices, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
        int vertices = 0;

        for (int i = 0; i < this.flakeCount; i++) {
            float px = this.flakeX[i] - camX;
            float py = this.flakeY[i] - camY;
            float pz = this.flakeZ[i] - camZ;
            float dist = Mth.sqrt(px * px + py * py + pz * pz);
            if (dist <= 0.001F) {
                continue;
            }

            float dirX = px / dist;
            float dirY = py / dist;
            float dirZ = pz / dist;

            if (dist > 3.0F && (dirX * fwdX + dirY * fwdY + dirZ * fwdZ < -0.35F)) {
                continue;
            }

            float nearFade = Mth.clamp((dist - 0.25F) / 0.65F, 0.0F, 1.0F) * Math.min(this.flakeAge[i] / FADE_IN_SECONDS, 1.0F);
            if (nearFade <= 0.0F) {
                continue;
            }

            float flakeRadiusValue = Math.max(baseRadius * this.flakeSize[i], dist * FLAKE_MIN_ANGULAR_RADIUS);
            int color = withAlpha(tint, Math.min(1.0F, this.flakeAlpha[i] * nearFade));

            float ax = px - rightX * flakeRadiusValue - upX * flakeRadiusValue;
            float ay = py - rightY * flakeRadiusValue - upY * flakeRadiusValue;
            float az = pz - rightZ * flakeRadiusValue - upZ * flakeRadiusValue;
            float bx = px + rightX * flakeRadiusValue - upX * flakeRadiusValue;
            float by = py + rightY * flakeRadiusValue - upY * flakeRadiusValue;
            float bz = pz + rightZ * flakeRadiusValue - upZ * flakeRadiusValue;
            float cx = px + rightX * flakeRadiusValue + upX * flakeRadiusValue;
            float cy = py + rightY * flakeRadiusValue + upY * flakeRadiusValue;
            float cz = pz + rightZ * flakeRadiusValue + upZ * flakeRadiusValue;
            float dx = px - rightX * flakeRadiusValue + upX * flakeRadiusValue;
            float dy = py - rightY * flakeRadiusValue + upY * flakeRadiusValue;
            float dz = pz - rightZ * flakeRadiusValue + upZ * flakeRadiusValue;

            vertex(builder, ax, ay, az, 0.0F, 0.0F, color);
            vertex(builder, bx, by, bz, 1.0F, 0.0F, color);
            vertex(builder, cx, cy, cz, 1.0F, 1.0F, color);
            vertex(builder, ax, ay, az, 0.0F, 0.0F, color);
            vertex(builder, cx, cy, cz, 1.0F, 1.0F, color);
            vertex(builder, dx, dy, dz, 0.0F, 1.0F, color);
            vertices += 6;
        }

        if (vertices <= 0) {
            return;
        }

        draw(builder, vertices, PiplinePost.WORLD_SNOW_FLAKE, target, mvp, this.flakeVertices);
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Mth.clamp(Math.round(alpha * 255.0F), 0, 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static void vertex(BufferBuilder builder, float x, float y, float z, float u, float v, int color) {
        builder.addVertex(x, y, z).setUv(u, v).setColor(color);
    }

    private void clearVisuals() {
        this.flakeCount = 0;
        this.coverProgress = 0.0F;
        this.levelRef = null;
        this.cover.reset();
        this.footprints.clear();
    }

    private void draw(BufferBuilder builder, int vertices, RenderPipeline pipeline, RenderTarget target,
                      Matrix4f mvp, ByteBufferBuilder source) {
        MeshData mesh = builder.build();
        if (mesh == null) {
            return;
        }

        try {
            ByteBuffer data = mesh.vertexBuffer();
            int bytes = data.remaining();
            if (bytes <= 0) {
                return;
            }
            ensureVertexCapacity(bytes);

            var device = RenderSystem.getDevice();
            device.createCommandEncoder().writeToBuffer(this.vertexBuffer.slice(0, bytes), data);

            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer uniforms = Std140Builder.onStack(stack, SNOW_UNIFORM_SIZE).putMat4f(mvp).get();
                device.createCommandEncoder().writeToBuffer(this.snowUniforms.slice(), uniforms);
            }

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "ambience snow",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(pipeline);
                pass.setUniform("SnowUniforms", this.snowUniforms);
                pass.setVertexBuffer(0, this.vertexBuffer.slice(0, bytes));
                pass.draw(vertices, 1, 0, 0);
            }
        } finally {
            mesh.close();
        }
    }

    private void renderFog(CameraRenderState cameraState, int weather, float strength, RenderTarget target) {
        float density;
        float far;
        float red;
        float green;
        float blue;

        if (weather == 2) {
            density = strength * 0.090F;
            far = 26.0F;
            red = 0.085F;
            green = 0.100F;
            blue = 0.140F;
        } else if (weather == 1) {
            density = strength * 0.0085F;
            far = 70.0F;
            red = 0.60F;
            green = 0.66F;
            blue = 0.77F;
        } else {
            return;
        }

        Matrix4f projection = Render3DUtil.levelProjectionCopy();
        if (projection == null) {
            return;
        }

        Matrix4f inverseProjection = new Matrix4f(projection).invert();
        Matrix4f inverseView = new Matrix4f(cameraState.viewRotationMatrix).invert();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, FOG_UNIFORM_SIZE)
                    .putMat4f(inverseProjection)
                    .putMat4f(inverseView)
                    .putVec4(
                            (float) cameraState.pos.x,
                            (float) cameraState.pos.y,
                            (float) cameraState.pos.z,
                            RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 1.0F : 0.0F
                    )
                    .putVec4(1.0F / target.width, 1.0F / target.height, this.seconds, 0.0F)
                    .putVec4(weather, strength, far, 0.0F)
                    .putVec4(red, green, blue, density)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.fogUniforms.slice(), data);
        }

        GpuSampler depthSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "ambience winter fog",
                target.getColorTextureView(),
                Optional.empty()
        )) {
            pass.setPipeline(PiplinePost.WORLD_WINTER);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("WinterFogUniforms", this.fogUniforms);
            pass.bindTexture("DepthSampler", target.getDepthTextureView(), depthSampler);
            pass.setVertexBuffer(0, FullscreenQuad.buffer().slice());
            pass.draw(FullscreenQuad.vertexCount(), 1, 0, 0);
        }
    }

    private void ensureVertexCapacity(int bytes) {
        if (this.vertexBuffer != null && this.vertexBuffer.size() >= bytes) {
            return;
        }
        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
        }
        int capacity = Math.max(bytes + bytes / 2, 256 * 1024);
        this.vertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "ambience snow vertices",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                capacity
        );
    }

    private float frameDelta() {
        long now = System.nanoTime();
        if (this.lastFrameNanos == 0L) {
            this.lastFrameNanos = now;
            return 0.016F;
        }
        float dt = (float) ((now - this.lastFrameNanos) / 1_000_000_000.0D);
        this.lastFrameNanos = now;
        return Mth.clamp(dt, 0.001F, 0.05F);
    }

    private static boolean valid(RenderTarget target) {
        return target != null && target.width > 0 && target.height > 0
                && target.getColorTextureView() != null
                && target.getDepthTexture() != null
                && target.getDepthTextureView() != null;
    }

    private static GpuBuffer uniformBuffer(String label, int size) {
        return RenderSystem.getDevice().createBuffer(
                () -> label,
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                size
        );
    }

    public void release() {
        this.flakeCount = 0;
        this.coverProgress = 0.0F;
        this.levelRef = null;
        this.lastFrameNanos = 0L;
        this.cover.reset();
        this.footprints.clear();
        this.snowVertices.clear();
        this.flakeVertices.clear();
        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }
        this.snowUniforms.close();
        this.fogUniforms.close();
    }
}
