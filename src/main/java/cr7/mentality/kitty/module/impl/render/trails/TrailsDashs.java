package cr7.mentality.kitty.module.impl.render.trails;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.kitty.module.impl.render.Trails;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;


public class TrailsDashs extends Choice {

    public final ModeSetting dashStyle = mode("Стиль Dash", "Icons", "Icons", "Crystals");
    public final ModeSetting iconShape = mode("Иконка", "Random", "Random", "Star", "Rubiki", "Sparkle", "Heart")
            .visible(() -> dashStyle.getValue().equalsIgnoreCase("Icons"));
    public final SliderSetting crystalAlpha = slider("Яркость кристаллов", 0.28F, 0.05F, 0.8F, 0.05F)
            .visible(() -> dashStyle.getValue().equalsIgnoreCase("Crystals"));

    public final CheckBox randomColors = checkbox("Рандомные цвета", false)
            .visible(() -> Trails.INSTANCE != null && !Trails.INSTANCE.themeColor.getValue());

    public final SliderSetting clusterRadius = slider("Радиус разброса", 0.32F, 0.1F, 0.75F, 0.02F);
    public final SliderSetting particleScale = slider("Размер частиц", 0.18F, 0.06F, 0.5F, 0.02F);
    public final SliderSetting dashLifetime = slider("Время жизни", 0.85F, 0.3F, 2.5F, 0.1F);
    public final SliderSetting spawnRate = slider("Частота", 2.0F, 1.0F, 6.0F, 1.0F);
    public final CheckBox sparks = checkbox("Искры", true);

    private final List<DashParticle> particles = new ArrayList<>();
    private final List<DashSpark> sparkList = new ArrayList<>();

    public TrailsDashs() {
        super("ROfl");
    }

    @Override
    public void onDisabled() {
        this.particles.clear();
        this.sparkList.clear();
    }

    @Override
    public void onEvent(Event event) {
        if (!(event instanceof LevelRenderEvent levelRender)) return;

        if (mc.player == null) return;

        float dt = levelRender.getDeltaTracker() != null ? levelRender.getDeltaTracker().getGameTimeDeltaTicks() : 1.0F;
        float actualDt = Math.max(0.001F, Math.min(0.05F, dt * 0.05F));

        boolean isMoving = Math.abs(mc.player.getX() - mc.player.xOld) > 0.005 ||
                Math.abs(mc.player.getY() - mc.player.yOld) > 0.005 ||
                Math.abs(mc.player.getZ() - mc.player.zOld) > 0.005;

        if (isMoving) {
            float bodyYaw = (float) Math.toRadians(mc.player.yBodyRot);

            Vec3 backOffset = new Vec3(Math.sin(bodyYaw) * 0.25, 0, -Math.cos(bodyYaw) * 0.25);
            Vec3 spineCenter = mc.player.position().add(backOffset).add(0, mc.player.getBbHeight() * 0.46, 0);

            Vec3 rightAxis = new Vec3(Math.cos(bodyYaw), 0, Math.sin(bodyYaw));
            Vec3 upAxis = new Vec3(0, 1, 0);
            Vec3 backAxis = new Vec3(Math.sin(bodyYaw), 0, -Math.cos(bodyYaw));

            int toSpawn =  this.spawnRate.getValue().intValue();
            float baseRadius = this.clusterRadius.getValue();
            boolean isRandom = !Trails.INSTANCE.themeColor.getValue() && this.randomColors.getValue();

            for (int i = 0; i < toSpawn; i++) {
                double theta = ThreadLocalRandom.current().nextDouble() * Math.PI * 2.0;
                double r = baseRadius * Math.sqrt(ThreadLocalRandom.current().nextDouble());

                double depthJitter = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.22;

                Vec3 spawnPos = spineCenter
                        .add(rightAxis.scale(Math.cos(theta) * r))
                        .add(upAxis.scale(Math.sin(theta) * r * 1.15))
                        .add(backAxis.scale(depthJitter));

                Vec3 vel = new Vec3(
                        (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.006,
                        ThreadLocalRandom.current().nextDouble() * 0.008 + 0.003,
                        (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.006
                );

                String shape = this.iconShape.getValue();
                if (shape.equalsIgnoreCase("Random")) {
                    String[] shapes = {"Star", "Rubiki", "Sparkle", "Heart"};
                    shape = shapes[ThreadLocalRandom.current().nextInt(shapes.length)];
                }

                int partColor;
                if (isRandom) {
                    float hue = ThreadLocalRandom.current().nextFloat();
                    partColor = Color.HSBtoRGB(hue, 0.75F, 1.0F);
                } else {
                    partColor = Trails.getColor();
                }

                this.particles.add(new DashParticle(
                        spawnPos, vel, this.particleScale.getValue(), this.dashLifetime.getValue(), shape, partColor
                ));

                if (this.sparks.getValue() && ThreadLocalRandom.current().nextFloat() < 0.60F) {
                    this.sparkList.add(new DashSpark(spawnPos, partColor));
                }
            }
        }

        this.particles.removeIf(p -> p.update(actualDt));
        this.sparkList.removeIf(s -> s.update(actualDt));

        if (this.particles.isEmpty() && this.sparkList.isEmpty()) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cameraPos = camera.position();
        Matrix4f viewPose = Render3DUtil.cameraViewPose(camera);

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(32768),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int drawn = 0;
        boolean useCrystals = this.dashStyle.getValue().equalsIgnoreCase("Crystals");
        float crystalOpacity = this.crystalAlpha.getValue();

        for (DashParticle p : this.particles) {
            float fade = 1.0F - p.getProgress();
            if (fade <= 0.01F) continue;

            if (useCrystals) {
                drawn += renderCrystal(builder, p, cameraPos, viewPose, p.color, fade, crystalOpacity);
            } else {
                drawn += renderIcon(builder, p, cameraPos, viewPose, p.color, fade);
            }
        }

        if (this.sparks.getValue()) {
            for (DashSpark s : this.sparkList) {
                drawn += renderSpark(builder, s, cameraPos, viewPose);
            }
        }

        Trails.drawMesh(builder, drawn);
    }

    private int renderCrystal(BufferBuilder builder, DashParticle p, Vec3 cameraPos, Matrix4f viewPose, int baseCol, float fade, float opacity) {
        float s = p.getScale();
        float alpha = fade * opacity;

        int cFace = Trails.applyShade(baseCol, 1.05F, alpha * 0.40F);
        int cEdge = Trails.applyShade(0xFFFFFF, 1.2F, alpha * 0.65F);

        Matrix4f rotMat = new Matrix4f().rotateXYZ(p.pitch, p.yaw, p.roll);

        Vector4f top = transformPoint(p.pos, 0, s * 1.35f, 0, rotMat, cameraPos, viewPose);
        Vector4f bot = transformPoint(p.pos, 0, -s * 1.35f, 0, rotMat, cameraPos, viewPose);
        Vector4f pA = transformPoint(p.pos, s, 0, 0, rotMat, cameraPos, viewPose);
        Vector4f pB = transformPoint(p.pos, 0, 0, s, rotMat, cameraPos, viewPose);
        Vector4f pC = transformPoint(p.pos, -s, 0, 0, rotMat, cameraPos, viewPose);
        Vector4f pD = transformPoint(p.pos, 0, 0, -s, rotMat, cameraPos, viewPose);

        int d = 0;
        d += addTri(builder, top, pA, pB, cEdge, cFace, cFace);
        d += addTri(builder, top, pB, pC, cEdge, cFace, cFace);
        d += addTri(builder, top, pC, pD, cEdge, cFace, cFace);
        d += addTri(builder, top, pD, pA, cEdge, cFace, cFace);

        d += addTri(builder, bot, pB, pA, cEdge, cFace, cFace);
        d += addTri(builder, bot, pC, pB, cEdge, cFace, cFace);
        d += addTri(builder, bot, pD, pC, cEdge, cFace, cFace);
        d += addTri(builder, bot, pA, pD, cEdge, cFace, cFace);
        return d;
    }

    private static Vector4f transformPoint(Vec3 center, float lx, float ly, float lz, Matrix4f rot, Vec3 cameraPos, Matrix4f viewPose) {
        Vector4f local = new Vector4f(lx, ly, lz, 1.0F);
        rot.transform(local);
        Vec3 world = center.add(local.x, local.y, local.z);
        return Render3DUtil.toViewSpace(world, cameraPos, viewPose);
    }

    private int renderIcon(BufferBuilder builder, DashParticle p, Vec3 cameraPos, Matrix4f viewPose, int baseCol, float fade) {
        Vector4f center = Render3DUtil.toViewSpace(p.pos, cameraPos, viewPose);
        float s = p.getScale();

        float cosA = (float) Math.cos(p.yaw);
        float sinA = (float) Math.sin(p.yaw);

        int coreCol = Trails.applyShade(0xFFFFFF, 1.0F, fade * 0.95F);
        int edgeCol = Trails.applyShade(baseCol, 1.25F, fade * 0.75F);
        int fadeCol = Trails.applyShade(baseCol, 0.9F, fade * 0.20F);

        int d = 0;
        switch (p.shape) {
            case "Star" -> {
                Vector4f tipU = offset(center, 0, s * 1.35F, cosA, sinA);
                Vector4f tipD = offset(center, 0, -s * 1.35F, cosA, sinA);
                Vector4f tipR = offset(center, s * 1.35F, 0, cosA, sinA);
                Vector4f tipL = offset(center, -s * 1.35F, 0, cosA, sinA);

                Vector4f cUR = offset(center, s * 0.28F, s * 0.28F, cosA, sinA);
                Vector4f cUL = offset(center, -s * 0.28F, s * 0.28F, cosA, sinA);
                Vector4f cDL = offset(center, -s * 0.28F, -s * 0.28F, cosA, sinA);
                Vector4f cDR = offset(center, s * 0.28F, -s * 0.28F, cosA, sinA);

                d += addTri(builder, center, tipU, cUR, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, cUR, tipR, coreCol, edgeCol, fadeCol);
                d += addTri(builder, center, tipR, cDR, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, cDR, tipD, coreCol, edgeCol, fadeCol);

                d += addTri(builder, center, tipD, cDL, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, cDL, tipL, coreCol, edgeCol, fadeCol);
                d += addTri(builder, center, tipL, cUL, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, cUL, tipU, coreCol, edgeCol, fadeCol);
            }
            case "Rubiki" -> {
                Vector4f top = offset(center, 0, s * 1.2F, cosA, sinA);
                Vector4f bot = offset(center, 0, -s * 1.2F, cosA, sinA);
                Vector4f right = offset(center, s * 0.85F, 0, cosA, sinA);
                Vector4f left = offset(center, -s * 0.85F, 0, cosA, sinA);

                d += addTri(builder, center, top, right, coreCol, edgeCol, edgeCol);
                d += addTri(builder, center, right, bot, coreCol, edgeCol, edgeCol);
                d += addTri(builder, center, bot, left, coreCol, edgeCol, edgeCol);
                d += addTri(builder, center, left, top, coreCol, edgeCol, edgeCol);
            }
            case "Sparkle" -> {
                float w = s * 0.18F;
                float l = s * 1.3F;
                Vector4f t = offset(center, 0, l, cosA, sinA);
                Vector4f b = offset(center, 0, -l, cosA, sinA);
                Vector4f r = offset(center, l, 0, cosA, sinA);
                Vector4f le = offset(center, -l, 0, cosA, sinA);

                Vector4f tR = offset(center, w, 0, cosA, sinA);
                Vector4f tL = offset(center, -w, 0, cosA, sinA);
                Vector4f tU = offset(center, 0, w, cosA, sinA);
                Vector4f tD = offset(center, 0, -w, cosA, sinA);

                d += addTri(builder, center, t, tR, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, tL, t, coreCol, edgeCol, fadeCol);
                d += addTri(builder, center, r, tD, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, tU, r, coreCol, edgeCol, fadeCol);

                d += addTri(builder, center, b, tL, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, tR, b, coreCol, edgeCol, fadeCol);
                d += addTri(builder, center, le, tU, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, tD, le, coreCol, edgeCol, fadeCol);
            }
            case "Heart" -> {
                Vector4f tipB = offset(center, 0, -s * 0.95F, cosA, sinA);
                Vector4f notch = offset(center, 0, s * 0.25F, cosA, sinA);
                Vector4f lobeL = offset(center, -s * 0.65F, s * 0.85F, cosA, sinA);
                Vector4f lobeR = offset(center, s * 0.65F, s * 0.85F, cosA, sinA);
                Vector4f flankL = offset(center, -s * 0.9F, s * 0.15F, cosA, sinA);
                Vector4f flankR = offset(center, s * 0.9F, s * 0.15F, cosA, sinA);

                d += addTri(builder, center, lobeL, notch, coreCol, edgeCol, edgeCol);
                d += addTri(builder, center, notch, lobeR, coreCol, edgeCol, edgeCol);
                d += addTri(builder, center, lobeL, flankL, coreCol, edgeCol, fadeCol);
                d += addTri(builder, center, flankR, lobeR, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, flankL, tipB, coreCol, fadeCol, edgeCol);
                d += addTri(builder, center, tipB, flankR, coreCol, edgeCol, fadeCol);
            }
        }
        return d;
    }

    private int renderSpark(BufferBuilder builder, DashSpark s, Vec3 cameraPos, Matrix4f viewPose) {
        Vector4f center = Render3DUtil.toViewSpace(s.pos, cameraPos, viewPose);
        float fade = 1.0F - s.getProgress();
        float len = s.length * fade;

        float cos = (float) Math.cos(s.angle);
        float sin = (float) Math.sin(s.angle);

        Vector4f pTip = offset(center, cos * len, sin * len, 1, 0);
        Vector4f pTail = offset(center, -cos * len, -sin * len, 1, 0);
        Vector4f pSide1 = offset(center, -sin * (len * 0.16F), cos * (len * 0.16F), 1, 0);
        Vector4f pSide2 = offset(center, sin * (len * 0.16F), -cos * (len * 0.16F), 1, 0);

        int sparkCore = Trails.applyShade(0xFFFFFF, 1.0F, fade * 0.9F);
        int sparkEnd = Trails.applyShade(s.color, 1.0F, 0.0F);

        int d = 0;
        d += addTri(builder, center, pTip, pSide1, sparkCore, sparkEnd, sparkCore);
        d += addTri(builder, center, pSide1, pTail, sparkCore, sparkCore, sparkEnd);
        d += addTri(builder, center, pTail, pSide2, sparkCore, sparkEnd, sparkCore);
        d += addTri(builder, center, pSide2, pTip, sparkCore, sparkCore, sparkEnd);
        return d;
    }

    private static Vector4f offset(Vector4f c, float rx, float ry, float cosA, float sinA) {
        float nx = rx * cosA - ry * sinA;
        float ny = rx * sinA + ry * cosA;
        return new Vector4f(c.x + nx, c.y + ny, c.z, 1.0F);
    }

    private static int addTri(BufferBuilder b, Vector4f v1, Vector4f v2, Vector4f v3, int c1, int c2, int c3) {
        b.addVertex(v1.x, v1.y, v1.z).setColor(c1);
        b.addVertex(v2.x, v2.y, v2.z).setColor(c2);
        b.addVertex(v3.x, v3.y, v3.z).setColor(c3);
        return 3;
    }

    private static class DashParticle {
        Vec3 pos;
        Vec3 velocity;
        final float maxScale;
        final float maxAge;
        final String shape;
        final int color;
        float age = 0.0F;

        float pitch, yaw, roll;
        final float rotSpeedX, rotSpeedY, rotSpeedZ;

        DashParticle(Vec3 pos, Vec3 vel, float scale, float maxAge, String shape, int color) {
            this.pos = pos;
            this.velocity = vel;
            this.maxScale = scale;
            this.maxAge = maxAge;
            this.shape = shape;
            this.color = color;

            this.pitch = (float) (ThreadLocalRandom.current().nextDouble() * Math.PI * 2);
            this.yaw = (float) (ThreadLocalRandom.current().nextDouble() * Math.PI * 2);
            this.roll = (float) (ThreadLocalRandom.current().nextDouble() * Math.PI * 2);

            this.rotSpeedX = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 0.12F;
            this.rotSpeedY = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 0.12F;
            this.rotSpeedZ = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 0.12F;
        }

        boolean update(float dt) {
            this.pos = this.pos.add(this.velocity);
            this.velocity = this.velocity.scale(0.92);

            this.pitch += this.rotSpeedX;
            this.yaw += this.rotSpeedY;
            this.roll += this.rotSpeedZ;

            this.age += dt;
            return this.age >= this.maxAge;
        }

        float getProgress() {
            return Math.min(1.0F, this.age / this.maxAge);
        }

        float getScale() {
            float p = getProgress();
            if (p < 0.22F) {
                return Mth.lerp(p / 0.22F, 0.02F, maxScale);
            }
            return Mth.lerp((p - 0.22F) / 0.78F, maxScale, 0.02F);
        }
    }

    private static class DashSpark {
        Vec3 pos;
        final int color;
        final float maxAge;
        final float angle;
        final float length;
        float age = 0.0F;

        DashSpark(Vec3 pos, int color) {
            this.pos = pos;
            this.color = color;
            this.maxAge = 0.35F + ThreadLocalRandom.current().nextFloat() * 0.25F;
            this.angle = (float) (ThreadLocalRandom.current().nextDouble() * Math.PI * 2.0);
            this.length = 0.06F + ThreadLocalRandom.current().nextFloat() * 0.09F;
        }

        boolean update(float dt) {
            this.pos = this.pos.add(0, 0.003, 0);
            this.age += dt;
            return this.age >= this.maxAge;
        }

        float getProgress() {
            return Math.min(1.0F, this.age / this.maxAge);
        }
    }
}