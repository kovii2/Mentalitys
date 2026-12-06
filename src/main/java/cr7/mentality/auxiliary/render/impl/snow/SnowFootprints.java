package cr7.mentality.auxiliary.render.impl.snow;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import static cr7.mentality.IMinecraft.mc;


public final class SnowFootprints {
    private static final int MAX_PRINTS = 160;
    private static final float MIN_PROGRESS = 0.32F;
    private static final float STEP_DIST = 0.60F;
    private static final float FADE_IN = 0.22F;
    private static final float PRINT_W = 0.30F;
    private static final float PRINT_L = 0.38F;
    private static final float PRINT_LIFT = 0.002F;
    private static final double TRACK_RADIUS = 36.0D;

    private final Deque<Print> prints = new ArrayDeque<>();
    private final Map<Integer, Tracker> trackers = new HashMap<>();

    private static final class Tracker {
        float lastX = Float.NaN;
        float lastZ = Float.NaN;
        boolean leftFoot = true;
        long lastSeenTick = 0L;
    }

    private static final class Print {
        final float x;
        final float groundY;
        final float z;
        final float yaw;
        final float light;
        float age;

        Print(float x, float groundY, float z, float yaw, float light) {
            this.x = x;
            this.groundY = groundY;
            this.z = z;
            this.yaw = yaw;
            this.light = light;
            this.age = 0.0F;
        }
    }

    public void clear() {
        this.prints.clear();
        this.trackers.clear();
    }

    public void update(SnowCover cover, float progress, float dt, float lifeSeconds) {
        if (mc.level == null || mc.player == null) {
            clear();
            return;
        }

        float life = Math.max(1.5F, lifeSeconds);
        Iterator<Print> iterator = this.prints.iterator();
        while (iterator.hasNext()) {
            Print print = iterator.next();
            print.age += dt;
            if (print.age > life) {
                iterator.remove();
            }
        }

        if (progress < MIN_PROGRESS) {
            if (progress < 0.10F && !this.prints.isEmpty()) {
                this.prints.clear();
            }
            return;
        }

        long nowTick = mc.player.tickCount;
        float skyFactor = Mth.clamp(1.0F - (mc.level.getSkyDarken() / 15.0F), 0.40F, 1.0F);

        for (Player player : mc.level.players()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            if (player != mc.player && player.distanceToSqr(mc.player) > TRACK_RADIUS * TRACK_RADIUS) {
                continue;
            }

            Tracker tracker = this.trackers.computeIfAbsent(player.getId(), id -> new Tracker());
            tracker.lastSeenTick = nowTick;

            if (!player.onGround() || player.isPassenger() || player.isFallFlying() || player.isInWater()) {
                continue;
            }

            float px = (float) player.getX();
            float pz = (float) player.getZ();

            float dist = Float.isNaN(tracker.lastX)
                    ? STEP_DIST + 1.0F
                    : Mth.sqrt((px - tracker.lastX) * (px - tracker.lastX) + (pz - tracker.lastZ) * (pz - tracker.lastZ));
            if (dist < STEP_DIST) {
                continue;
            }
            if (Float.isNaN(tracker.lastX) || dist > 6.0F) {
                tracker.lastX = px;
                tracker.lastZ = pz;
                continue;
            }

            tracker.lastX = px;
            tracker.lastZ = pz;

            if (!cover.hasSnowAt(px, pz, player.getY())) {
                continue;
            }

            BlockPos below = player.blockPosition().below();
            if (!mc.level.getFluidState(below).isEmpty() || !mc.level.getFluidState(below.above()).isEmpty()) {
                continue;
            }

            BlockPos above = player.blockPosition();
            int sky = mc.level.getBrightness(LightLayer.SKY, above);
            if (sky <= 0) {
                continue;
            }
            int block = mc.level.getBrightness(LightLayer.BLOCK, above);
            float lightValue = Mth.clamp(Math.max(block, sky * skyFactor) / 15.0F, 0.0F, 1.0F);

            float yawRad = (float) Math.toRadians(player.getYRot());
            float sideDir = tracker.leftFoot ? -1.0F : 1.0F;
            tracker.leftFoot = !tracker.leftFoot;

            float sideX = Mth.cos(yawRad) * 0.16F * sideDir;
            float sideZ = Mth.sin(yawRad) * 0.16F * sideDir;

            while (this.prints.size() >= MAX_PRINTS) {
                this.prints.pollFirst();
            }
            this.prints.addLast(new Print(px + sideX, (float) player.getY(), pz + sideZ, player.getYRot(), lightValue));
        }

        if (nowTick % 40 == 0) {
            Iterator<Map.Entry<Integer, Tracker>> entryIterator = this.trackers.entrySet().iterator();
            while (entryIterator.hasNext()) {
                if (nowTick - entryIterator.next().getValue().lastSeenTick > 100L) {
                    entryIterator.remove();
                }
            }
        }
    }

    public int render(BufferBuilder builder, float camX, float camY, float camZ,
                      SnowCover cover, float progress, float maxDepth, float opacity, float lifeSeconds) {
        if (this.prints.isEmpty() || progress < MIN_PROGRESS) {
            return 0;
        }

        float life = Math.max(1.5F, lifeSeconds);
        int vertices = 0;

        for (Print print : this.prints) {
            if (!cover.hasSnowAt(print.x, print.z, print.groundY)) {
                continue;
            }

            float t = print.age / life;
            float fadeIn = Mth.clamp(print.age / FADE_IN, 0.0F, 1.0F);
            float fadeOut = 1.0F - t * t;
            float alpha = fadeIn * fadeOut * opacity;
            if (alpha < 0.015F) {
                continue;
            }

            float dxCam = print.x - camX;
            float dzCam = print.z - camZ;
            if (dxCam * dxCam + dzCam * dzCam > TRACK_RADIUS * TRACK_RADIUS) {
                continue;
            }

            int aAlpha = Mth.clamp(Math.round(alpha * 255.0F), 0, 255);
            int rLight = Mth.clamp(Math.round(print.light * 255.0F), 0, 255);
            int gProg = Mth.clamp(Math.round(progress * 255.0F), 0, 255);

            float wrappedYaw = ((print.yaw % 360.0F) + 360.0F) % 360.0F;
            int material = 120 + Math.round((wrappedYaw / 360.0F) * 54.0F);

            float topY = cover.snowTopAt(print.x, print.z, print.groundY, progress, maxDepth);
            float fy = topY + PRINT_LIFT - camY;

            float yawRad = (float) Math.toRadians(print.yaw);
            float fwdX = -Mth.sin(yawRad);
            float fwdZ = Mth.cos(yawRad);
            float rightX = -fwdZ;
            float rightZ = fwdX;

            float halfL = PRINT_L * 0.5F;
            float halfW = PRINT_W * 0.5F;

            float ax = print.x + fwdX * halfL - rightX * halfW - camX;
            float az = print.z + fwdZ * halfL - rightZ * halfW - camZ;
            float bx = print.x + fwdX * halfL + rightX * halfW - camX;
            float bz = print.z + fwdZ * halfL + rightZ * halfW - camZ;
            float cx = print.x - fwdX * halfL + rightX * halfW - camX;
            float cz = print.z - fwdZ * halfL + rightZ * halfW - camZ;
            float ex = print.x - fwdX * halfL - rightX * halfW - camX;
            float ez = print.z - fwdZ * halfL - rightZ * halfW - camZ;

            vertex(builder, ax, fy, az, 0.0F, 0.0F, rLight, gProg, material, aAlpha);
            vertex(builder, bx, fy, bz, 1.0F, 0.0F, rLight, gProg, material, aAlpha);
            vertex(builder, cx, fy, cz, 1.0F, 1.0F, rLight, gProg, material, aAlpha);
            vertex(builder, ax, fy, az, 0.0F, 0.0F, rLight, gProg, material, aAlpha);
            vertex(builder, cx, fy, cz, 1.0F, 1.0F, rLight, gProg, material, aAlpha);
            vertex(builder, ex, fy, ez, 0.0F, 1.0F, rLight, gProg, material, aAlpha);
            vertices += 6;
        }

        return vertices;
    }

    private static void vertex(BufferBuilder builder, float x, float y, float z, float u, float v,
                               int light, int progress, int material, int alpha) {
        int color = (alpha << 24) | (light << 16) | (progress << 8) | material;
        builder.addVertex(x, y, z).setUv(u, v).setColor(color);
    }
}
