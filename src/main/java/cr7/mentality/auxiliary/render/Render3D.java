package cr7.mentality.auxiliary.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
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
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.awt.Color;
import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.ConcurrentLinkedQueue;

import static cr7.mentality.IMinecraft.mc;

public final class Render3D {

    private static final int TRANSFORM_SIZE = new Std140SizeCalculator().putMat4f().get();
    private static GpuBuffer transformUniform;
    private static GpuBuffer vertexGpuBuffer;

    public static final RenderPipeline PIPELINE_FILL_DEPTH = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world3d/fill_depth"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline PIPELINE_FILL_THROUGH = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world3d/fill_through"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    public static final RenderPipeline PIPELINE_GLOW_DEPTH = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world3d/glow_depth"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline PIPELINE_GLOW_THROUGH = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world3d/glow_through"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    public static final RenderPipeline PIPELINE_OUTLINE_DEPTH = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world3d/outline_depth"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline PIPELINE_OUTLINE_THROUGH = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world3d/outline_through"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private Render3D() {}


    public static void drawSmoothBox(BlockPos pos, Color color, boolean throughWalls) {
        drawSmoothBox(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1.0F, 1.0F, color, throughWalls);
    }

    public static void drawSmoothBox(BlockPos pos, float scale, float alpha, Color color, boolean throughWalls) {
        drawSmoothBox(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, scale, alpha, color, throughWalls);
    }

    public static void drawSmoothBox(AABB box, float scale, float alpha, Color color, boolean throughWalls) {
        double cx = (box.minX + box.maxX) * 0.5;
        double cy = (box.minY + box.maxY) * 0.5;
        double cz = (box.minZ + box.maxZ) * 0.5;
        drawSmoothBox(cx, cy, cz, scale, alpha, color, throughWalls);
    }
    public static int addViewLine(BufferBuilder builder, Vector4f a, Vector4f b, float baseWidth, int color) {
        float wA = baseWidth * Math.max(1.0F, -a.z * 0.16F);
        float wB = baseWidth * Math.max(1.0F, -b.z * 0.16F);

        float dx = b.x - a.x;
        float dy = b.y - a.y;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.0001F) return 0;

        float nxA = -dy / len * wA;
        float nyA =  dx / len * wA;
        float nxB = -dy / len * wB;
        float nyB =  dx / len * wB;

        builder.addVertex(a.x + nxA, a.y + nyA, a.z).setColor(color);
        builder.addVertex(a.x - nxA, a.y - nyA, a.z).setColor(color);
        builder.addVertex(b.x - nxB, b.y - nyB, b.z).setColor(color);
        builder.addVertex(a.x + nxA, a.y + nyA, a.z).setColor(color);
        builder.addVertex(b.x - nxB, b.y - nyB, b.z).setColor(color);
        builder.addVertex(b.x + nxB, b.y + nyB, b.z).setColor(color);
        return 6;
    }

    public static void drawTrajectory(java.util.List<Vec3> points, int argb, float lineWidth, boolean throughWalls) {
        if (points == null || points.size() < 2 || (argb >>> 24) == 0 || mc.gameRenderer == null) return;

        var target = mc.gameRenderer.mainRenderTarget();
        Matrix4f proj = Render3DUtil.levelProjectionCopy();
        if (target == null || target.getColorTextureView() == null || proj == null) return;

        Vector4f[] viewPoints = new Vector4f[points.size()];
        for (int i = 0; i < points.size(); i++) {
            Vector4f v = Render3DUtil.worldToViewSpace(points.get(i));
            if (v == null) return;
            viewPoints[i] = v;
        }

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder((points.size() - 1) * 6 * DefaultVertexFormat.POSITION_COLOR.getVertexSize()),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int a = (argb >>> 24);
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        int totalVertices = 0;

        for (int i = 0; i < viewPoints.length - 1; i++) {
            Vector4f p1 = viewPoints[i];
            Vector4f p2 = viewPoints[i + 1];

            float prog = (float) i / (viewPoints.length - 1);
            int curAlpha = Math.max(25, (int) (a * (1.0F - prog * 0.75F)));
            int col = (curAlpha << 24) | (r << 16) | (g << 8) | b;

            totalVertices += addViewLine(builder, p1, p2, lineWidth, col);
        }

        if (totalVertices == 0) return;

        MeshData mesh = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = mesh.vertexBuffer();
            int remaining = vertexData.remaining();
            ensureVertexCapacity(remaining);
            device.createCommandEncoder().writeToBuffer(vertexGpuBuffer.slice(0, remaining), vertexData);

            ensureUniformCapacity();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer projData = Std140Builder.onStack(stack, TRANSFORM_SIZE).putMat4f(proj).get();
                device.createCommandEncoder().writeToBuffer(transformUniform.slice(), projData);
            }

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality Trajectory Line",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(throughWalls ? PIPELINE_OUTLINE_THROUGH : PIPELINE_OUTLINE_DEPTH);
                pass.setUniform("Projection", transformUniform);
                pass.setVertexBuffer(0, vertexGpuBuffer.slice(0, remaining));
                pass.draw(totalVertices, 1, 0, 0);
            }
        } finally {
            mesh.close();
        }
    }
    public static void drawSmoothBox(double cx, double cy, double cz, float scale, float alpha,
                                     Color color, boolean throughWalls) {
        if (color == null || alpha <= 0.01F || scale <= 0.01F) return;

        Matrix4f mvp = buildMVP(cx, cy, cz);
        if (mvp == null) return;

        float r = color.getRed() / 255.0F;
        float g = color.getGreen() / 255.0F;
        float b = color.getBlue() / 255.0F;
        float baseA = (color.getAlpha() / 255.0F) * alpha;

        float extent = 0.5F * scale;

        int fillCol = argb(baseA * 0.22F, r, g, b);
        int rimCol = argb(baseA * 0.85F, r, g, b);
        int coreCol = argb(0.0F, r, g, b);

        RenderPipeline pipeline = throughWalls ? PIPELINE_FILL_THROUGH : PIPELINE_FILL_DEPTH;

        dispatch(pipeline, PrimitiveTopology.TRIANGLES, 108, mvp, builder -> {
            emitFill(builder, extent, fillCol);
            emitShell(builder, extent, rimCol, coreCol);
        });
    }

    private static void emitFill(BufferBuilder b, float e, int fillCol) {
        quad(b, -e, -e, -e,  e, -e, -e,  e, -e,  e, -e, -e,  e, fillCol);
        quad(b, -e,  e, -e, -e,  e,  e,  e,  e,  e,  e,  e, -e, fillCol);
        quad(b, -e, -e, -e, -e,  e, -e,  e,  e, -e,  e, -e, -e, fillCol);
        quad(b, -e, -e,  e,  e, -e,  e,  e,  e,  e, -e,  e,  e, fillCol);
        quad(b, -e, -e, -e, -e, -e,  e, -e,  e,  e, -e,  e, -e, fillCol);
        quad(b,  e, -e, -e,  e,  e, -e,  e,  e,  e,  e, -e,  e, fillCol);
    }

    private static void emitShell(BufferBuilder b, float e, int rim, int core) {
        faceShell(b, -e, -e, -e,   e, -e, -e,   e, -e,  e,  -e, -e,  e,   0, -e,  0, rim, core);
        faceShell(b, -e,  e, -e,  -e,  e,  e,   e,  e,  e,   e,  e, -e,   0,  e,  0, rim, core);
        faceShell(b, -e, -e, -e,  -e,  e, -e,   e,  e, -e,   e, -e, -e,   0,  0, -e, rim, core);
        faceShell(b, -e, -e,  e,   e, -e,  e,   e,  e,  e,  -e,  e,  e,   0,  0,  e, rim, core);
        faceShell(b, -e, -e, -e,  -e, -e,  e,  -e,  e,  e,  -e,  e, -e,  -e,  0,  0, rim, core);
        faceShell(b,  e, -e, -e,   e,  e, -e,   e,  e,  e,   e, -e,  e,   e,  0,  0, rim, core);
    }

    private static void faceShell(BufferBuilder b,
                                  float x0, float y0, float z0,
                                  float x1, float y1, float z1,
                                  float x2, float y2, float z2,
                                  float x3, float y3, float z3,
                                  float mx, float my, float mz,
                                  int rim, int core) {
        tri(b, x0, y0, z0, rim,  x1, y1, z1, rim,  mx, my, mz, core);
        tri(b, x1, y1, z1, rim,  x2, y2, z2, rim,  mx, my, mz, core);
        tri(b, x2, y2, z2, rim,  x3, y3, z3, rim,  mx, my, mz, core);
        tri(b, x3, y3, z3, rim,  x0, y0, z0, rim,  mx, my, mz, core);
    }

    private static void tri(BufferBuilder b,
                            float x1, float y1, float z1, int c1,
                            float x2, float y2, float z2, int c2,
                            float x3, float y3, float z3, int c3) {
        b.addVertex(x1, y1, z1).setColor(c1);
        b.addVertex(x2, y2, z2).setColor(c2);
        b.addVertex(x3, y3, z3).setColor(c3);
    }


    public static void drawBox(BlockPos pos, Color fillCol, Color outCol, boolean fill, boolean outline) {
        drawBox(pos, fillCol, outCol, fill, outline, false);
    }

    public static void drawBox(BlockPos pos, Color fillCol, Color outCol, boolean fill, boolean outline, boolean throughWalls) {
        drawBox(pos.getX(), pos.getY(), pos.getZ(), 1.0, 1.0, 1.0, toArgb(fillCol), toArgb(outCol), fill, outline, throughWalls);
    }

    public static void drawBox(AABB box, Color fillCol, Color outCol, boolean fill, boolean outline) {
        drawBox(box, fillCol, outCol, fill, outline, false);
    }

    public static void drawBox(AABB box, Color fillCol, Color outCol, boolean fill, boolean outline, boolean throughWalls) {
        drawBox(box.minX, box.minY, box.minZ, box.maxX - box.minX, box.maxY - box.minY, box.maxZ - box.minZ,
                toArgb(fillCol), toArgb(outCol), fill, outline, throughWalls);
    }

    public static void drawTile(BlockPos pos, Color fillCol, Color outCol, boolean fill, boolean outline) {
        drawTile(pos, fillCol, outCol, fill, outline, false);
    }

    public static void drawTile(BlockPos pos, Color fillCol, Color outCol, boolean fill, boolean outline, boolean throughWalls) {
        drawTile(pos.getX(), pos.getY() + 0.005, pos.getZ(), 1.0, 1.0, toArgb(fillCol), toArgb(outCol), fill, outline, throughWalls);
    }

    public static void drawLine(Vec3 from, Vec3 to, Color color, boolean throughWalls) {
        if (color == null || color.getAlpha() == 0) return;
        int argb = toArgb(color);

        Matrix4f mvp = buildMVP(from.x, from.y, from.z);
        if (mvp == null) return;

        dispatch(throughWalls ? PIPELINE_OUTLINE_THROUGH : PIPELINE_OUTLINE_DEPTH, PrimitiveTopology.LINES, 2, mvp, builder -> {
            float dx = (float) (to.x - from.x);
            float dy = (float) (to.y - from.y);
            float dz = (float) (to.z - from.z);
            builder.addVertex(0, 0, 0).setColor(argb);
            builder.addVertex(dx, dy, dz).setColor(argb);
        });
    }

    private static void drawBox(double x, double y, double z, double sx, double sy, double sz, int fillCol, int outCol, boolean fill, boolean outline, boolean throughWalls) {
        Matrix4f mvp = buildMVP(x, y, z);
        if (mvp == null) return;

        float w = (float) sx, h = (float) sy, d = (float) sz;

        if (fill && (fillCol >>> 24) > 0) {
            dispatch(throughWalls ? PIPELINE_FILL_THROUGH : PIPELINE_FILL_DEPTH, PrimitiveTopology.TRIANGLES, 36, mvp, b -> {
                quad(b, 0, 0, 0,  w, 0, 0,  w, 0, d,  0, 0, d, fillCol);
                quad(b, 0, h, 0,  0, h, d,  w, h, d,  w, h, 0, fillCol);
                quad(b, 0, 0, 0,  0, h, 0,  w, h, 0,  w, 0, 0, fillCol);
                quad(b, 0, 0, d,  w, 0, d,  w, h, d,  0, h, d, fillCol);
                quad(b, 0, 0, 0,  0, 0, d,  0, h, d,  0, h, 0, fillCol);
                quad(b, w, 0, 0,  w, h, 0,  w, h, d,  w, 0, d, fillCol);
            });
        }

        if (outline && (outCol >>> 24) > 0) {
            dispatch(throughWalls ? PIPELINE_OUTLINE_THROUGH : PIPELINE_OUTLINE_DEPTH, PrimitiveTopology.LINES, 24, mvp, b -> {
                line(b, 0, 0, 0, w, 0, 0, outCol);
                line(b, w, 0, 0, w, 0, d, outCol);
                line(b, w, 0, d, 0, 0, d, outCol);
                line(b, 0, 0, d, 0, 0, 0, outCol);
                line(b, 0, h, 0, w, h, 0, outCol);
                line(b, w, h, 0, w, h, d, outCol);
                line(b, w, h, d, 0, h, d, outCol);
                line(b, 0, h, d, 0, h, 0, outCol);
                line(b, 0, 0, 0, 0, h, 0, outCol);
                line(b, w, 0, 0, w, h, 0, outCol);
                line(b, w, 0, d, w, h, d, outCol);
                line(b, 0, 0, d, 0, h, d, outCol);
            });
        }
    }

    private static void drawTile(double x, double y, double z, double sx, double sz, int fillCol, int outCol, boolean fill, boolean outline, boolean throughWalls) {
        Matrix4f mvp = buildMVP(x, y, z);
        if (mvp == null) return;
        float w = (float) sx, d = (float) sz;

        if (fill && (fillCol >>> 24) > 0) {
            dispatch(throughWalls ? PIPELINE_FILL_THROUGH : PIPELINE_FILL_DEPTH, PrimitiveTopology.TRIANGLES, 6, mvp, b -> {
                quad(b, 0, 0, 0, 0, 0, d, w, 0, d, w, 0, 0, fillCol);
            });
        }

        if (outline && (outCol >>> 24) > 0) {
            dispatch(throughWalls ? PIPELINE_OUTLINE_THROUGH : PIPELINE_OUTLINE_DEPTH, PrimitiveTopology.LINES, 8, mvp, b -> {
                line(b, 0, 0, 0, w, 0, 0, outCol);
                line(b, w, 0, 0, w, 0, d, outCol);
                line(b, w, 0, d, 0, 0, d, outCol);
                line(b, 0, 0, d, 0, 0, 0, outCol);
            });
        }
    }


    private static Matrix4f buildMVP(double worldX, double worldY, double worldZ) {
        Matrix4f projection = Render3DUtil.levelProjectionCopy();
        if (projection == null || mc.gameRenderer == null) {
            return null;
        }
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 camPos = camera.position();
        Matrix4f viewRotation = camera.getViewRotationMatrix(new Matrix4f());
        return new Matrix4f(projection).mul(viewRotation).translate((float) (worldX - camPos.x), (float) (worldY - camPos.y), (float) (worldZ - camPos.z));
    }

    private static void line(BufferBuilder b, float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        b.addVertex(x1, y1, z1).setColor(color);
        b.addVertex(x2, y2, z2).setColor(color);
    }

    private static void quad(BufferBuilder b, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, int color) {
        b.addVertex(x1, y1, z1).setColor(color);
        b.addVertex(x2, y2, z2).setColor(color);
        b.addVertex(x3, y3, z3).setColor(color);
        b.addVertex(x1, y1, z1).setColor(color);
        b.addVertex(x3, y3, z3).setColor(color);
        b.addVertex(x4, y4, z4).setColor(color);
    }

    public static int toArgb(Color color) {
        if (color == null) return 0;
        return (color.getAlpha() << 24) | (color.getRed() << 16) | (color.getGreen() << 8) | color.getBlue();
    }

    public static int argb(float alpha, float r, float g, float b) {
        int a = Math.clamp((int) (alpha * 255.0F), 0, 255);
        int red = Math.clamp((int) (r * 255.0F), 0, 255);
        int green = Math.clamp((int) (g * 255.0F), 0, 255);
        int blue = Math.clamp((int) (b * 255.0F), 0, 255);
        return (a << 24) | (red << 16) | (green << 8) | blue;
    }


    public static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    @FunctionalInterface
    private interface GeometryBuilder {
        void build(BufferBuilder builder);
    }

    private static void dispatch(RenderPipeline pipeline, PrimitiveTopology topology, int expectedVertices, Matrix4f mvp, GeometryBuilder geometryBuilder) {
        var target = mc.gameRenderer.mainRenderTarget();
        if (target == null || target.getColorTextureView() == null || target.getDepthTextureView() == null) return;
        BufferBuilder builder = new BufferBuilder(new ByteBufferBuilder(Math.max(expectedVertices * DefaultVertexFormat.POSITION_COLOR.getVertexSize(), 512)), topology, DefaultVertexFormat.POSITION_COLOR);
        geometryBuilder.build(builder);
        MeshData mesh = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = mesh.vertexBuffer();
            int remainingBytes = vertexData.remaining();
            int vertexCount = mesh.drawState().vertexCount();
            if (vertexCount == 0) return;
            ensureVertexCapacity(remainingBytes);
            device.createCommandEncoder().writeToBuffer(vertexGpuBuffer.slice(0, remainingBytes), vertexData);
            ensureUniformCapacity();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer transformData = Std140Builder.onStack(stack, TRANSFORM_SIZE).putMat4f(mvp).get();
                device.createCommandEncoder().writeToBuffer(transformUniform.slice(), transformData);
            }
            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality 3D World Render",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(pipeline);
                pass.setUniform("Projection", transformUniform);
                pass.setVertexBuffer(0, vertexGpuBuffer.slice(0, remainingBytes));
                pass.draw(vertexCount, 1, 0, 0);
            }
        } finally {
            mesh.close();
        }
    }

    private static void ensureUniformCapacity() {
        if (transformUniform != null) return;
        transformUniform = RenderSystem.getDevice().createBuffer(
                () -> "mentality World3D Transform UBO",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                TRANSFORM_SIZE
        );
    }

    private static void ensureVertexCapacity(int byteSize) {
        if (vertexGpuBuffer != null && vertexGpuBuffer.size() >= byteSize) return;
        if (vertexGpuBuffer != null) vertexGpuBuffer.close();
        vertexGpuBuffer = RenderSystem.getDevice().createBuffer(
                () -> "mentality World3D Vertex Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                Math.max(byteSize + 1024, 64 * 1024)
        );
    }

}