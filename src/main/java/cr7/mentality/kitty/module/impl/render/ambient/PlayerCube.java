package cr7.mentality.kitty.module.impl.render.ambient;

import com.mojang.blaze3d.vertex.BufferBuilder;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class PlayerCube extends Choice {

    public final SliderSetting radius = slider("Радиус", 3.2F, 1.5F, 5.5F, 0.2F);
    public final SliderSetting cubeSize = slider("Размер", 0.26F, 0.12F, 0.45F, 0.01F);
    public final SliderSetting gap = slider("Пробелы", 0.03F, 0.01F, 0.08F, 0.005F);
    public final SliderSetting sinkDepth = slider("Вниз под me", 0.24F, 0.00F, 0.50F, 0.02F);
    public final SliderSetting waveSpeed = slider("Скорость вилни", 2.2F, 0.5F, 5.0F, 0.2F);
    public final SliderSetting waveHeight = slider("Высота вилни", 0.14F, 0.02F, 0.35F, 0.01F);
    public final CheckBox edgesOnly = checkbox("Грани", false);

    private final Vector4f[] v = new Vector4f[8];
    private final Long2DoubleOpenHashMap groundCache = new Long2DoubleOpenHashMap();
    private long lastCacheClear = 0;

    public PlayerCube() {
        super("TestCube");
        for (int i = 0; i < 8; i++) {
            v[i] = new Vector4f();
        }
    }

    public void reset() {
        this.groundCache.clear();
    }

    public int render(BufferBuilder builder, float dt, float tickDelta, Player player, Vec3 playerPos, Vec3 camPos, Matrix4f viewPose, int baseColor) {
        if (mc.level == null || player == null) return 0;

        float maxRadius = this.radius.getValue();
        float cSize = this.cubeSize.getValue();
        float spacing = this.gap.getValue();
        float step = cSize + spacing;

        float maxSink = this.sinkDepth.getValue();
        float speed = this.waveSpeed.getValue();
        float amp = this.waveHeight.getValue();
        boolean wireframe = this.edgesOnly.getValue();

        long now = System.currentTimeMillis();
        if (now - lastCacheClear > 2000) {
            groundCache.clear();
            lastCacheClear = now;
        }

        double timeSec = (now / 1000.0) * speed;

        Vec3 vel = player.getDeltaMovement();
        double moveSpeed = Math.hypot(vel.x, vel.z);
        boolean isMoving = moveSpeed > 0.02;
        double moveDirX = isMoving ? vel.x / moveSpeed : 0.0;
        double moveDirZ = isMoving ? vel.z / moveSpeed : 0.0;

        int minGridX = (int) Math.floor((playerPos.x - maxRadius) / step);
        int maxGridX = (int) Math.ceil((playerPos.x + maxRadius) / step);
        int minGridZ = (int) Math.floor((playerPos.z - maxRadius) / step);
        int maxGridZ = (int) Math.ceil((playerPos.z + maxRadius) / step);

        int drawnVertices = 0;

        for (int gx = minGridX; gx <= maxGridX; gx++) {
            for (int gz = minGridZ; gz <= maxGridZ; gz++) {
                double worldX = (gx * step) + (step * 0.5);
                double worldZ = (gz * step) + (step * 0.5);

                double dx = worldX - playerPos.x;
                double dz = worldZ - playerPos.z;
                double dist = Math.hypot(dx, dz);

                if (dist > maxRadius) continue;

                float pressRadius = 1.25F;
                float stepSink = 0.0F;
                if (dist < pressRadius) {
                    float p = 1.0F - (float) (dist / pressRadius);
                    stepSink = p * p * maxSink;
                }

                double dot = dx * moveDirX + dz * moveDirZ;
                float behindSink = 0.0F;
                float behindAlpha = 1.0F;

                if (isMoving && dot < -0.2) {
                    float behindRatio = (float) Math.min(1.0, (-dot - 0.2) / 1.5);
                    behindSink = behindRatio * (maxSink * 0.65F);
                    behindAlpha = 1.0F - (behindRatio * 0.80F);
                }

                float waveWeight = (float) Math.min(1.0, Math.pow(dist / 1.5, 2.2));
                double wave1 = Math.sin((worldX * 0.85 + worldZ * 0.70) - timeSec * 1.8);
                double wave2 = Math.cos((worldX * 0.50 - worldZ * 0.85) + timeSec * 1.4);
                double worldWave = (wave1 + wave2 * 0.6) * 0.5 * amp * waveWeight;

                float edgeFade = (float) Math.max(0.0, 1.0 - Math.pow(dist / maxRadius, 2.5));
                float finalAlpha = edgeFade * behindAlpha;
                if (finalAlpha <= 0.02F) continue;

                float currentScale = Math.min(1.0F, finalAlpha * 1.25F);

                double groundY = getGroundY(mc.level, gx, gz, worldX, worldZ, playerPos.y);

                double baseHover = groundY + (cSize * 0.5) + 0.015;
                double finalY = baseHover + worldWave - (stepSink + behindSink);

                if (finalAlpha < 0.08F && (stepSink + behindSink) > 0.15) continue;

                Vec3 cubePos = new Vec3(worldX, finalY, worldZ);
                float h = (cSize * currentScale) * 0.5F;

                buildBoxVertices(v, cubePos, camPos, viewPose, h);

                int faceColor = ColorUtil.multiplyAlpha(baseColor, finalAlpha * (wireframe ? 0.06F : 0.32F));
                int edgeColor = ColorUtil.multiplyAlpha(baseColor, finalAlpha * 0.95F);

                if (!wireframe) {
                    addQuad(builder, v[0], v[3], v[2], v[1], faceColor);
                    addQuad(builder, v[5], v[6], v[7], v[4], faceColor);
                    addQuad(builder, v[3], v[7], v[6], v[2], faceColor);
                    addQuad(builder, v[4], v[0], v[1], v[5], faceColor);
                    addQuad(builder, v[4], v[7], v[3], v[0], faceColor);
                    addQuad(builder, v[1], v[2], v[6], v[5], faceColor);
                    drawnVertices += 36;
                }

                float lWidth = 0.0016F;
                drawnVertices += addLine(builder, v[0], v[1], lWidth, edgeColor);
                drawnVertices += addLine(builder, v[1], v[2], lWidth, edgeColor);
                drawnVertices += addLine(builder, v[2], v[3], lWidth, edgeColor);
                drawnVertices += addLine(builder, v[3], v[0], lWidth, edgeColor);

                drawnVertices += addLine(builder, v[4], v[5], lWidth, edgeColor);
                drawnVertices += addLine(builder, v[5], v[6], lWidth, edgeColor);
                drawnVertices += addLine(builder, v[6], v[7], lWidth, edgeColor);
                drawnVertices += addLine(builder, v[7], v[4], lWidth, edgeColor);

                drawnVertices += addLine(builder, v[0], v[4], lWidth, edgeColor);
                drawnVertices += addLine(builder, v[1], v[5], lWidth, edgeColor);
                drawnVertices += addLine(builder, v[2], v[6], lWidth, edgeColor);
                drawnVertices += addLine(builder, v[3], v[7], lWidth, edgeColor);
            }
        }

        return drawnVertices;
    }

    private double getGroundY(Level level, int gx, int gz, double wx, double wz, double playerY) {
        long key = (((long) gx) << 32) ^ (gz & 0xFFFFFFFFL);
        if (groundCache.containsKey(key)) {
            return groundCache.get(key);
        }

        int blockX = (int) Math.floor(wx);
        int blockZ = (int) Math.floor(wz);
        int startY = (int) Math.floor(playerY + 1.2);
        double foundY = playerY;

        for (int y = startY; y >= startY - 4; y--) {
            BlockPos bp = new BlockPos(blockX, y, blockZ);
            BlockState state = level.getBlockState(bp);

            if (state.isAir() || !state.getFluidState().isEmpty()) continue;

            if (state.canBeReplaced()) continue;

            VoxelShape shape = state.getCollisionShape(level, bp);
            if (shape.isEmpty()) continue;

            foundY = y + shape.max(Direction.Axis.Y);
            break;
        }

        groundCache.put(key, foundY);
        return foundY;
    }

    private void buildBoxVertices(Vector4f[] out, Vec3 center, Vec3 cameraPos, Matrix4f viewPose, float h) {
        setTransformedVertex(out[0], center.x - h, center.y - h, center.z - h, cameraPos, viewPose);
        setTransformedVertex(out[1], center.x + h, center.y - h, center.z - h, cameraPos, viewPose);
        setTransformedVertex(out[2], center.x + h, center.y + h, center.z - h, cameraPos, viewPose);
        setTransformedVertex(out[3], center.x - h, center.y + h, center.z - h, cameraPos, viewPose);
        setTransformedVertex(out[4], center.x - h, center.y - h, center.z + h, cameraPos, viewPose);
        setTransformedVertex(out[5], center.x + h, center.y - h, center.z + h, cameraPos, viewPose);
        setTransformedVertex(out[6], center.x + h, center.y + h, center.z + h, cameraPos, viewPose);
        setTransformedVertex(out[7], center.x - h, center.y + h, center.z + h, cameraPos, viewPose);
    }

    private void setTransformedVertex(Vector4f target, double wx, double wy, double wz, Vec3 cameraPos, Matrix4f viewPose) {
        Vec3 world = new Vec3(wx, wy, wz);
        Vector4f view = Render3DUtil.toViewSpace(world, cameraPos, viewPose);
        target.set(view.x, view.y, view.z, 1.0F);
    }

    private static void addQuad(BufferBuilder b, Vector4f v1, Vector4f v2, Vector4f v3, Vector4f v4, int color) {
        b.addVertex(v1.x, v1.y, v1.z).setColor(color);
        b.addVertex(v2.x, v2.y, v2.z).setColor(color);
        b.addVertex(v3.x, v3.y, v3.z).setColor(color);
        b.addVertex(v1.x, v1.y, v1.z).setColor(color);
        b.addVertex(v3.x, v3.y, v3.z).setColor(color);
        b.addVertex(v4.x, v4.y, v4.z).setColor(color);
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
}