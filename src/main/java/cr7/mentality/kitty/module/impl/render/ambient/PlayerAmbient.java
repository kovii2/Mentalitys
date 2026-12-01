package cr7.mentality.kitty.module.impl.render.ambient;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.kitty.module.impl.render.PlayerParticle;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;

import java.util.ArrayList;
import java.util.List;


public class PlayerAmbient extends Choice {

    public final SliderSetting sphereCount = slider("Sphere Count", 5.0F, 2.0F, 10.0F, 1.0F);
    public final SliderSetting proximityRadius = slider("Proximity Radius", 1.15F, 0.6F, 2.2F, 0.05F);
    public final SliderSetting sphereSize = slider("Sphere Size", 0.18F, 0.08F, 0.40F, 0.02F);
    public final SliderSetting floatSpeed = slider("Float Speed", 1.6F, 0.5F, 3.5F, 0.1F);
    public final SliderSetting floatHeight = slider("Float Height", 0.35F, 0.1F, 0.8F, 0.05F);
    public final SliderSetting trailLength = slider("Trail Segments", 26.0F, 10.0F, 50.0F, 2.0F);

    private static class FloatingSphere {
        final int id;
        final double baseAngle;
        final double heightRatio;
        final double waveSpeed;
        final double wavePhase;
        final double radiusMult;

        final List<Vec3> history = new ArrayList<>();
        Vec3 currentPos = null;
        float sampleTimer = 0.0f;

        FloatingSphere(int id, int total) {
            this.id = id;
            this.baseAngle = (id * Math.PI * 2.0) / total;
            this.heightRatio = 0.22 + (id % 4) * 0.18;
            this.waveSpeed = 1.6 + (id % 3) * 0.40;
            this.wavePhase = id * 1.57;
            this.radiusMult = 0.90 + (id % 3) * 0.15;
        }

        void update(float dt, Vec3 playerPos, float playerHeight, float baseRadius, float speedMult, float amp, int maxHistory) {
            long now = System.currentTimeMillis();
            double timeSec = (now / 1000.0) * speedMult;

            double angle = baseAngle + timeSec * 0.40;
            double r = baseRadius * radiusMult;

            double waveY = Math.sin(timeSec * waveSpeed + wavePhase) * amp;

            double targetX = playerPos.x + Math.cos(angle) * r;
            double targetY = playerPos.y + (playerHeight * heightRatio) + waveY;
            double targetZ = playerPos.z + Math.sin(angle) * r;

            Vec3 targetPos = new Vec3(targetX, targetY, targetZ);

            if (currentPos == null) {
                currentPos = targetPos;
                for (int i = 0; i < maxHistory; i++) {
                    history.add(currentPos);
                }
            } else {
                double smooth = 1.0 - Math.exp(-14.0 * dt);
                currentPos = currentPos.lerp(targetPos, smooth);
            }

            sampleTimer += dt;
            if (sampleTimer >= 0.022f) {
                sampleTimer = 0.0f;
                history.add(0, currentPos);
                while (history.size() > maxHistory) {
                    history.remove(history.size() - 1);
                }
            }
        }
    }

    private final List<FloatingSphere> spheres = new ArrayList<>();

    public PlayerAmbient() {
        super("Spheres");
    }

    public void reset() {
        this.spheres.clear();
    }

    public int render(BufferBuilder builder, float dt, float tickDelta, Player player, Vec3 playerPos, Vec3 camPos, Matrix4f viewPose, int baseColor) {
        int targetCount =  this.sphereCount.getValue().intValue();
        if (targetCount < 2) targetCount = 2;

        if (this.spheres.size() != targetCount) {
            this.spheres.clear();
            for (int i = 0; i < targetCount; i++) {
                this.spheres.add(new FloatingSphere(i, targetCount));
            }
        }

        float pHeight = player.getBbHeight();
        float bRadius = this.proximityRadius.getValue();
        float fSpeed = this.floatSpeed.getValue();
        float fHeight = this.floatHeight.getValue();
        int maxSegments = this.trailLength.getValue().intValue();
        float sSize = this.sphereSize.getValue();

        for (FloatingSphere sphere : spheres) {
            sphere.update(dt, playerPos, pHeight, bRadius, fSpeed, fHeight, maxSegments);
        }

        int drawnVertices = 0;

        for (FloatingSphere s : spheres) {
            List<Vec3> hist = s.history;
            int hSize = hist.size();
            if (hSize < 2) continue;

            for (int p = 0; p < hSize; p++) {
                Vec3 pPos = hist.get(p);
                float progress = (float) p / (float) hSize;

                float tailFade = 1.0F - progress;
                float alpha = (float) Math.pow(tailFade, 1.45) * 0.85F;
                float trailDiscSize = sSize * (0.25F + tailFade * 0.65F);

                if (alpha <= 0.01F || trailDiscSize <= 0.005F) continue;

                drawnVertices += PlayerParticle.addSoftDisc(
                        builder, pPos,
                        trailDiscSize * 1.6F,
                        ColorUtil.multiplyAlpha(baseColor, alpha * 0.28F),
                        ColorUtil.multiplyAlpha(baseColor, 0.0F),
                        camPos, viewPose
                );

                drawnVertices += PlayerParticle.addSoftDisc(
                        builder, pPos,
                        trailDiscSize * 0.7F,
                        ColorUtil.multiplyAlpha(0xFFFFFFFF, alpha * 0.70F),
                        ColorUtil.multiplyAlpha(baseColor, 0.0F),
                        camPos, viewPose
                );
            }
        }

        for (FloatingSphere s : spheres) {
            if (s.currentPos == null) continue;
            Vec3 pos = s.currentPos;

            drawnVertices += PlayerParticle.addSoftDisc(
                    builder, pos,
                    sSize * 1.55F,
                    ColorUtil.multiplyAlpha(baseColor, 0.30F),
                    ColorUtil.multiplyAlpha(baseColor, 0.0F),
                    camPos, viewPose
            );

            drawnVertices += PlayerParticle.addSoftDisc(
                    builder, pos,
                    sSize * 0.75F,
                    ColorUtil.multiplyAlpha(baseColor, 0.75F),
                    ColorUtil.multiplyAlpha(baseColor, 0.0F),
                    camPos, viewPose
            );

            drawnVertices += PlayerParticle.addSoftDisc(
                    builder, pos,
                    sSize * 0.28F,
                    ColorUtil.multiplyAlpha(0xFFFFFFFF, 0.98F),
                    ColorUtil.multiplyAlpha(0xFFFFFFFF, 0.0F),
                    camPos, viewPose
            );
        }

        return drawnVertices;
    }
}