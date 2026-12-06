package cr7.mentality.auxiliary.render.impl.snow;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;


public final class SnowCover {
    public static final int MATERIAL_TOP = 255;
    private static final float SURFACE_LIFT = 0.006F;

    private int radius = -1;
    private int originX = Integer.MIN_VALUE;
    private int originZ = Integer.MIN_VALUE;
    private int span = 0;
    private long lastScanMs = 0L;

    private float[] surface = new float[0];
    private float[] light = new float[0];
    private byte[] flags = new byte[0];
    private float[] driftGrid = new float[0];

    public void reset() {
        this.radius = -1;
        this.originX = Integer.MIN_VALUE;
        this.originZ = Integer.MIN_VALUE;
        this.span = 0;
        this.lastScanMs = 0L;
    }

    public boolean ready() {
        return this.span > 0 && this.radius > 0;
    }

    public void scan(Level level, double camX, double camZ, int rad) {
        int ox = Mth.floor(camX);
        int oz = Mth.floor(camZ);
        long now = System.currentTimeMillis();
        long interval = rad >= 52 ? 300L : (rad >= 40 ? 400L : 500L);

        if (rad == this.radius && Math.abs(ox - this.originX) < 2 && Math.abs(oz - this.originZ) < 2
                && now - this.lastScanMs < interval) {
            return;
        }

        this.radius = rad;
        this.originX = ox;
        this.originZ = oz;
        this.lastScanMs = now;
        this.span = rad * 2 + 1;

        int total = this.span * this.span;
        int vSpan = this.span + 1;
        int vTotal = vSpan * vSpan;

        if (this.surface.length < total) {
            this.surface = new float[total];
            this.light = new float[total];
            this.flags = new byte[total];
        }
        if (this.driftGrid.length < vTotal) {
            this.driftGrid = new float[vTotal];
        }

        Arrays.fill(this.surface, 0, total, Float.NaN);
        Arrays.fill(this.flags, 0, total, (byte) 0);

        for (int vx = 0; vx <= this.span; vx++) {
            float wx = (ox - rad) + vx;
            int row = vx * vSpan;
            for (int vz = 0; vz <= this.span; vz++) {
                this.driftGrid[row + vz] = cornerDrift(wx, (oz - rad) + vz);
            }
        }

        int minY = level.getMinY();
        int radSq = rad * rad;
        float skyFactor = Mth.clamp(1.0F - (level.getSkyDarken() / 15.0F), 0.40F, 1.0F);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = -rad; dx <= rad; dx++) {
            int colX = ox + dx;
            int lx = dx + rad;
            for (int dz = -rad; dz <= rad; dz++) {
                int distSq = dx * dx + dz * dz;
                if (distSq > radSq) {
                    continue;
                }
                int colZ = oz + dz;
                int lz = dz + rad;

                int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, colX, colZ);
                if (topY <= minY) {
                    continue;
                }

                pos.set(colX, topY - 1, colZ);
                BlockState state = level.getBlockState(pos);
                if (!state.getFluidState().isEmpty() || state.isAir()) {
                    continue;
                }

                VoxelShape shape = state.getCollisionShape(level, pos);
                if (shape.isEmpty()) {
                    continue;
                }

                AABB box = shape.bounds();
                if (box.minX > 0.02D || box.maxX < 0.98D || box.minZ > 0.02D || box.maxZ < 0.98D || box.maxY <= 0.02D) {
                    continue;
                }

                pos.set(colX, topY, colZ);
                int sky = level.getBrightness(LightLayer.SKY, pos);
                if (sky <= 0) {
                    continue;
                }

                int block = level.getBrightness(LightLayer.BLOCK, pos);
                float lightValue = Mth.clamp(Math.max(block, sky * skyFactor) / 15.0F, 0.0F, 1.0F);

                int idx = lx * this.span + lz;
                this.surface[idx] = (topY - 1) + (float) box.maxY;
                this.light[idx] = lightValue;
                this.flags[idx] = 1;
            }
        }
    }

    public boolean hasSnowAt(double wx, double wz, double expectedY) {
        if (!ready()) {
            return false;
        }
        int lx = Mth.floor(wx) - this.originX + this.radius;
        int lz = Mth.floor(wz) - this.originZ + this.radius;
        if (lx < 0 || lx >= this.span || lz < 0 || lz >= this.span) {
            return false;
        }
        int idx = lx * this.span + lz;
        return (this.flags[idx] & 1) != 0 && Math.abs(this.surface[idx] - expectedY) < 1.25D;
    }

    public float snowTopAt(double wx, double wz, double expectedY, float progress, float maxDepth) {
        float build = Mth.clamp((progress - 0.16F) / 0.84F, 0.0F, 1.0F);
        float buildup = maxDepth * build * build * (3.0F - 2.0F * build);
        float drift = cornerDrift((float) wx, (float) wz);

        if (ready()) {
            int lx = Mth.floor(wx) - this.originX + this.radius;
            int lz = Mth.floor(wz) - this.originZ + this.radius;
            if (lx >= 0 && lx < this.span && lz >= 0 && lz < this.span) {
                int idx = lx * this.span + lz;
                if ((this.flags[idx] & 1) != 0 && Math.abs(this.surface[idx] - expectedY) < 1.25D) {
                    return this.surface[idx] + SURFACE_LIFT + buildup * drift;
                }
            }
        }
        return (float) expectedY + SURFACE_LIFT + buildup * drift * 0.75F;
    }


    public int render(BufferBuilder builder, float camX, float camY, float camZ,
                      float progress, float maxDepth, float opacity,
                      float fwdX, float fwdZ) {
        if (!ready() || progress <= 0.001F) {
            return 0;
        }

        float build = Mth.clamp((progress - 0.16F) / 0.84F, 0.0F, 1.0F);
        float buildup = maxDepth * build * build * (3.0F - 2.0F * build);
        int globalProg = Mth.clamp(Math.round(progress * 255.0F), 0, 255);

        float fadeStart = this.radius * 0.66F;
        float fadeRange = Math.max(1.0F, this.radius - fadeStart);
        float detailSq = 30.0F * 30.0F;
        float radSq = this.radius * (float) this.radius;
        boolean doConeCull = (fwdX * fwdX + fwdZ * fwdZ) > 0.04F;
        int vSpan = this.span + 1;
        int vertices = 0;

        for (int dx = -this.radius; dx <= this.radius; dx++) {
            int lx = dx + this.radius;
            int colX = this.originX + dx;
            float baseX1 = colX - camX;

            for (int dz = -this.radius; dz <= this.radius; dz++) {
                int lz = dz + this.radius;
                int idx = lx * this.span + lz;
                if ((this.flags[idx] & 1) == 0) {
                    continue;
                }

                int colZ = this.originZ + dz;
                float baseZ1 = colZ - camZ;
                float midX = baseX1 + 0.5F;
                float midZ = baseZ1 + 0.5F;
                float distSq = midX * midX + midZ * midZ;
                if (distSq > radSq) {
                    continue;
                }
                if (doConeCull && distSq > 25.0F) {
                    float dot = midX * fwdX + midZ * fwdZ;
                    if (dot < 0.0F && dot * dot > distSq * 0.14F) {
                        continue;
                    }
                }

                float dist = Mth.sqrt(distSq);
                float edgeFade = 1.0F - Mth.clamp((dist - fadeStart) / fadeRange, 0.0F, 1.0F);
                int alpha = Mth.clamp(Math.round(opacity * edgeFade * 255.0F), 0, 255);
                if (alpha <= 2) {
                    continue;
                }

                int lightValue = Mth.clamp(Math.round(this.light[idx] * 255.0F), 0, 255);
                float surfY = this.surface[idx] + SURFACE_LIFT - camY;

                float dNW = this.driftGrid[lx * vSpan + lz];
                float dSW = this.driftGrid[lx * vSpan + lz + 1];
                float dSE = this.driftGrid[(lx + 1) * vSpan + lz + 1];
                float dNE = this.driftGrid[(lx + 1) * vSpan + lz];

                float yNW = surfY + buildup * dNW;
                float ySW = surfY + buildup * dSW;
                float ySE = surfY + buildup * dSE;
                float yNE = surfY + buildup * dNE;

                float x1 = baseX1;
                float x2 = baseX1 + 1.0F;
                float z1 = baseZ1;
                float z2 = baseZ1 + 1.0F;

                boolean openW = !sameLevel(lx - 1, lz, this.surface[idx]);
                boolean openE = !sameLevel(lx + 1, lz, this.surface[idx]);
                boolean openN = !sameLevel(lx, lz - 1, this.surface[idx]);
                boolean openS = !sameLevel(lx, lz + 1, this.surface[idx]);

                boolean bevels = progress >= 0.20F && buildup > 0.008F && distSq <= detailSq;
                float inset = bevels ? Math.min(0.16F, buildup * 0.9F) : 0.0F;
                float hug = bevels ? Math.min(0.024F, buildup * 0.15F) : 0.0F;

                float tx1 = openW ? x1 + inset : x1;
                float tx2 = openE ? x2 - inset : x2;
                float tz1 = openN ? z1 + inset : z1;
                float tz2 = openS ? z2 - inset : z2;

                vertices += quad(builder,
                        tx1, yNW, tz1, tx1 + camX, tz1 + camZ,
                        tx1, ySW, tz2, tx1 + camX, tz2 + camZ,
                        tx2, ySE, tz2, tx2 + camX, tz2 + camZ,
                        tx2, yNE, tz1, tx2 + camX, tz1 + camZ,
                        lightValue, globalProg, MATERIAL_TOP, alpha);

                if (bevels && (openW || openE || openN || openS)) {
                    float ox1 = openW ? x1 - hug : x1;
                    float ox2 = openE ? x2 + hug : x2;
                    float oz1 = openN ? z1 - hug : z1;
                    float oz2 = openS ? z2 + hug : z2;

                    if (openW) {
                        vertices += bevel(builder, tx1, tz1, tx1, tz2, ox1, oz1, ox1, oz2,
                                yNW, ySW, surfY, progress, colZ, colZ + 1.0F, lightValue, lightValue, globalProg, alpha);
                    }
                    if (openE) {
                        vertices += bevel(builder, tx2, tz2, tx2, tz1, ox2, oz2, ox2, oz1,
                                ySE, yNE, surfY, progress, colZ + 1.0F, colZ, lightValue, lightValue, globalProg, alpha);
                    }
                    if (openN) {
                        vertices += bevel(builder, tx2, tz1, tx1, tz1, ox2, oz1, ox1, oz1,
                                yNE, yNW, surfY, progress, colX + 1.0F, colX, lightValue, lightValue, globalProg, alpha);
                    }
                    if (openS) {
                        vertices += bevel(builder, tx1, tz2, tx2, tz2, ox1, oz2, ox2, oz2,
                                ySW, ySE, surfY, progress, colX, colX + 1.0F, lightValue, lightValue, globalProg, alpha);
                    }
                }
            }
        }

        return vertices;
    }

    private int bevel(BufferBuilder builder,
                      float tx1, float tz1, float tx2, float tz2,
                      float ox1, float oz1, float ox2, float oz2,
                      float ty1, float ty2, float baseY, float progress,
                      float u1, float u2,
                      int light1, int light2, int prog, int alpha) {
        final float[] horizontal = {0.00F, 0.50F, 0.866F, 1.00F};
        final float[] drop = {0.00F, 0.134F, 0.50F, 1.00F};
        final float[] curveV = {0.00F, 0.18F, 0.48F, 0.82F};

        float prevX1 = tx1;
        float prevZ1 = tz1;
        float prevX2 = tx2;
        float prevZ2 = tz2;
        float prevY1 = ty1;
        float prevY2 = ty2;
        float prevV = curveV[0];
        int vertices = 0;

        for (int step = 1; step < 4; step++) {
            float h = horizontal[step];
            float d = drop[step];
            float nx1 = Mth.lerp(h, tx1, ox1);
            float nz1 = Mth.lerp(h, tz1, oz1);
            float nx2 = Mth.lerp(h, tx2, ox2);
            float nz2 = Mth.lerp(h, tz2, oz2);
            float ny1 = Mth.lerp(d, ty1, baseY);
            float ny2 = Mth.lerp(d, ty2, baseY);
            float nv = curveV[step];

            vertex(builder, nx1, ny1, nz1, u1, nv, light1, prog, 232, alpha);
            vertex(builder, prevX1, prevY1, prevZ1, u1, prevV, light1, prog, 232, alpha);
            vertex(builder, prevX2, prevY2, prevZ2, u2, prevV, light2, prog, 232, alpha);
            vertex(builder, nx1, ny1, nz1, u1, nv, light1, prog, 232, alpha);
            vertex(builder, prevX2, prevY2, prevZ2, u2, prevV, light2, prog, 232, alpha);
            vertex(builder, nx2, ny2, nz2, u2, nv, light2, prog, 232, alpha);
            vertices += 6;

            prevX1 = nx1;
            prevZ1 = nz1;
            prevX2 = nx2;
            prevZ2 = nz2;
            prevY1 = ny1;
            prevY2 = ny2;
            prevV = nv;
        }

        return vertices;
    }

    private static int quad(BufferBuilder builder,
                            float ax, float ay, float az, float au, float av,
                            float bx, float by, float bz, float bu, float bv,
                            float cx, float cy, float cz, float cu, float cv,
                            float dx, float dy, float dz, float du, float dv,
                            int light, int progress, int material, int alpha) {
        vertex(builder, ax, ay, az, au, av, light, progress, material, alpha);
        vertex(builder, bx, by, bz, bu, bv, light, progress, material, alpha);
        vertex(builder, cx, cy, cz, cu, cv, light, progress, material, alpha);
        vertex(builder, ax, ay, az, au, av, light, progress, material, alpha);
        vertex(builder, cx, cy, cz, cu, cv, light, progress, material, alpha);
        vertex(builder, dx, dy, dz, du, dv, light, progress, material, alpha);
        return 6;
    }

    private static void vertex(BufferBuilder builder, float x, float y, float z,
                               float u, float v, int light, int progress, int material, int alpha) {
        int color = (alpha << 24) | (light << 16) | (progress << 8) | material;
        builder.addVertex(x, y, z).setUv(u, v).setColor(color);
    }

    private boolean sameLevel(int lx, int lz, float selfSurface) {
        if (lx < 0 || lx >= this.span || lz < 0 || lz >= this.span) {
            return false;
        }
        int idx = lx * this.span + lz;
        return (this.flags[idx] & 1) != 0 && Math.abs(this.surface[idx] - selfSurface) < 0.08F;
    }

    private static float cornerDrift(float wx, float wz) {
        return 0.65F + 0.65F * smoothNoise(wx * 0.18F, wz * 0.18F);
    }

    private static float smoothNoise(float x, float z) {
        int ix = Mth.floor(x);
        int iz = Mth.floor(z);
        float fx = x - ix;
        float fz = z - iz;
        float ux = fx * fx * (3.0F - 2.0F * fx);
        float uz = fz * fz * (3.0F - 2.0F * fz);
        float n00 = lattice(ix, iz);
        float n10 = lattice(ix + 1, iz);
        float n01 = lattice(ix, iz + 1);
        float n11 = lattice(ix + 1, iz + 1);
        return Mth.lerp(uz, Mth.lerp(ux, n00, n10), Mth.lerp(ux, n01, n11));
    }

    private static float lattice(int x, int z) {
        int h = x * 668265261 ^ z * 374761393;
        h ^= h >>> 15;
        h *= -2048144789;
        h ^= h >>> 13;
        return (h & 0xFFFFFF) * 5.960465E-8F;
    }
}
