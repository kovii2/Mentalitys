package cr7.mentality.kitty.module.impl.render.ambient;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.kitty.module.impl.render.PlayerParticle;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class ConstellationPlayer extends Choice {

    public final SliderSetting starCount = slider("Star кол-во", 7.0F, 3.0F, 12.0F, 1.0F);
    public final SliderSetting orbitRadius = slider("Радиус", 1.25F, 0.6F, 2.5F, 0.05F);
    public final SliderSetting orbitSpeed = slider("Скорость", 1.2F, 0.3F, 3.0F, 0.1F);
    public final SliderSetting starSize = slider("Размер блума", 0.30F, 0.12F, 0.60F, 0.02F);
    public final SliderSetting heightSpread = slider("Высота разброса", 0.75F, 0.2F, 1.6F, 0.05F);
    public final CheckBox connectLines = checkbox("Линии", true);

    private float clock = 0.0f;

    private static final float[] ALTITUDE_OFFSETS = {
            0.70f, 0.15f, -0.45f, 0.45f, -0.20f, 0.85f,
            -0.60f, 0.05f, 0.35f, -0.35f, 0.55f, -0.15f
    };

    private static final float[] RADIUS_FACTORS = {
            1.05f, 0.88f, 1.18f, 0.94f, 1.22f, 0.85f,
            1.12f, 0.98f, 1.15f, 0.90f, 1.20f, 1.00f
    };

    public ConstellationPlayer() {
        super("Constellation");
    }

    public void reset() {
        this.clock = 0.0f;
    }

    public int render(BufferBuilder builder, float dt, float tickDelta, Player player, Vec3 playerPos, Vec3 camPos, Matrix4f viewPose, int baseColor) {
        int count = this.starCount.getValue().intValue();
        if (count < 3) count = 3;

        this.clock += dt * this.orbitSpeed.getValue();

        float pHeight = player.getBbHeight();
        float baseR = this.orbitRadius.getValue();
        float bSize = this.starSize.getValue();
        float hSpread = this.heightSpread.getValue();

        Vec3[] starPositions = new Vec3[count];
        int drawnVertices = 0;

        for (int i = 0; i < count; i++) {
            float phase = (float) (i * Math.PI * 2.0 / count);
            float speedVariation = 0.88f + (i % 3) * 0.12f;
            float angle = this.clock * speedVariation + phase;

            float rFactor = RADIUS_FACTORS[i % RADIUS_FACTORS.length];
            float r = baseR * rFactor;

            float altBase = ALTITUDE_OFFSETS[i % ALTITUDE_OFFSETS.length] * hSpread;
            float waveY = (float) Math.sin(this.clock * 1.8f + i * 1.6f) * (0.16f * hSpread);

            double sx = playerPos.x + Math.cos(angle) * r;
            double sy = playerPos.y + (pHeight * 0.52) + altBase + waveY;
            double sz = playerPos.z + Math.sin(angle) * r;

            starPositions[i] = new Vec3(sx, sy, sz);
        }

        if (this.connectLines.getValue()) {
            for (int i = 0; i < count; i++) {
                Vec3 p1 = starPositions[i];
                Vec3 p2 = starPositions[(i + 1) % count];

                int glowCol = ColorUtil.multiplyAlpha(baseColor, 0.35f);
                drawnVertices += PlayerParticle.addRibbonSegment(builder, p1, p2, 0.016f, 0.016f, glowCol, glowCol, camPos, viewPose);

                int coreCol = ColorUtil.multiplyAlpha(0xFFFFFFFF, 0.75f);
                drawnVertices += PlayerParticle.addRibbonSegment(builder, p1, p2, 0.004f, 0.004f, coreCol, coreCol, camPos, viewPose);

                if (count >= 5 && i % 2 == 0) {
                    Vec3 cross = starPositions[(i + 2) % count];
                    if (p1.distanceTo(cross) < baseR * 1.85) {
                        int crossGlow = ColorUtil.multiplyAlpha(baseColor, 0.22f);
                        drawnVertices += PlayerParticle.addRibbonSegment(builder, p1, cross, 0.012f, 0.012f, crossGlow, crossGlow, camPos, viewPose);
                    }
                }
            }
        }

        for (int i = 0; i < count; i++) {
            Vec3 pos = starPositions[i];
            float twinkle = (float) (0.85 + 0.15 * Math.sin(this.clock * 3.5 + i * 2.1));

            drawnVertices += PlayerParticle.addSoftDisc(
                    builder, pos,
                    bSize * 1.60f * twinkle,
                    ColorUtil.multiplyAlpha(baseColor, 0.25f * twinkle),
                    ColorUtil.multiplyAlpha(baseColor, 0.0f),
                    camPos, viewPose
            );

            drawnVertices += PlayerParticle.addSoftDisc(
                    builder, pos,
                    bSize * 0.70f * twinkle,
                    ColorUtil.multiplyAlpha(baseColor, 0.70f * twinkle),
                    ColorUtil.multiplyAlpha(baseColor, 0.0f),
                    camPos, viewPose
            );

            drawnVertices += PlayerParticle.addSoftDisc(
                    builder, pos,
                    bSize * 0.24f * twinkle,
                    ColorUtil.multiplyAlpha(0xFFFFFFFF, 0.98f * twinkle),
                    ColorUtil.multiplyAlpha(0xFFFFFFFF, 0.0f),
                    camPos, viewPose
            );
        }

        return drawnVertices;
    }
}