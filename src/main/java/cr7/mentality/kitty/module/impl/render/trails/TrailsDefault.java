package cr7.mentality.kitty.module.impl.render.trails;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.kitty.module.impl.render.Trails;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;

import java.util.ArrayList;
import java.util.List;


public class TrailsDefault extends Choice {

    public final SliderSetting ribbonLifetime = slider("Время жизни", 1.2F, 0.3F, 3.0F, 0.1F);
    public final SliderSetting edgeBrightness = slider("Яркость краев", 0.95F, 0.2F, 1.0F, 0.05F);
    public final SliderSetting fillAlpha = slider("Насыщенность середины", 0.70F, 0.1F, 1.0F, 0.05F);

    private final List<RibbonPoint> points = new ArrayList<>();
    private Vec3 lastRecordedPos = null;

    public TrailsDefault() {
        super("Default");
    }

    @Override
    public void onDisabled() {
        this.points.clear();
        this.lastRecordedPos = null;
    }

    @Override
    public void onEvent(Event event) {
        if (!(event instanceof LevelRenderEvent levelRender)) return;

        if (mc.player == null) return;

        float dt = levelRender.getDeltaTracker() != null ? levelRender.getDeltaTracker().getGameTimeDeltaTicks() : 1.0F;
        float actualDt = Math.max(0.001F, Math.min(0.05F, dt * 0.05F));
        float partialTick = levelRender.getDeltaTracker() != null ? levelRender.getDeltaTracker().getGameTimeDeltaPartialTick(false) : 1.0F;

        double interpX = Mth.lerp(partialTick, mc.player.xOld, mc.player.getX());
        double interpY = Mth.lerp(partialTick, mc.player.yOld, mc.player.getY());
        double interpZ = Mth.lerp(partialTick, mc.player.zOld, mc.player.getZ());
        float bodyYaw = Mth.rotLerp(partialTick, mc.player.yBodyRotO, mc.player.yBodyRot);
        float bodyYawRad = (float) Math.toRadians(bodyYaw);

        Vec3 backOffset = new Vec3(
                Math.sin(bodyYawRad) * 0.20,
                0.0,
                -Math.cos(bodyYawRad) * 0.20
        );

        Vec3 curPos = new Vec3(interpX, interpY, interpZ).add(backOffset);
        float h = mc.player.getBbHeight();

        if (this.lastRecordedPos == null || curPos.distanceToSqr(this.lastRecordedPos) > 0.0036) {
            if (this.lastRecordedPos != null && curPos.distanceToSqr(this.lastRecordedPos) > 25.0) {
                this.points.clear();
            }
            this.points.add(new RibbonPoint(curPos, h, this.ribbonLifetime.getValue()));
            this.lastRecordedPos = curPos;
        }

        this.points.removeIf(p -> p.update(actualDt));

        List<RibbonPoint> renderList = new ArrayList<>(this.points);
        if (this.lastRecordedPos != null && curPos.distanceToSqr(this.lastRecordedPos) > 0.0004) {
            renderList.add(new RibbonPoint(curPos, h, this.ribbonLifetime.getValue()));
        }

        if (renderList.size() < 2) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cameraPos = camera.position();
        Matrix4f viewPose = Render3DUtil.cameraViewPose(camera);

        BufferBuilder builder = new BufferBuilder(
                new ByteBufferBuilder(32768),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR
        );

        int baseCol = Trails.getColor();
        int drawn = 0;
        float edgeMult = this.edgeBrightness.getValue();
        float bodyMult = this.fillAlpha.getValue();

        for (int i = 0; i < renderList.size() - 1; i++) {
            RibbonPoint p1 = renderList.get(i);
            RibbonPoint p2 = renderList.get(i + 1);

            float life1 = 1.0F - p1.getProgress();
            float life2 = 1.0F - p2.getProgress();

            int cEdge1 = Trails.applyShade(baseCol, 1.45F, life1 * edgeMult);
            int cBody1 = Trails.applyShade(baseCol, 1.25F, life1 * bodyMult);

            int cEdge2 = Trails.applyShade(baseCol, 1.45F, life2 * edgeMult);
            int cBody2 = Trails.applyShade(baseCol, 1.25F, life2 * bodyMult);

            double yFoot1 = p1.pos.y;
            double yH1 = p1.height;
            Vector4f b0_1 = Render3DUtil.toViewSpace(new Vec3(p1.pos.x, yFoot1, p1.pos.z), cameraPos, viewPose);
            Vector4f b1_1 = Render3DUtil.toViewSpace(new Vec3(p1.pos.x, yFoot1 + yH1 * 0.12, p1.pos.z), cameraPos, viewPose);
            Vector4f t1_1 = Render3DUtil.toViewSpace(new Vec3(p1.pos.x, yFoot1 + yH1 * 0.88, p1.pos.z), cameraPos, viewPose);
            Vector4f t0_1 = Render3DUtil.toViewSpace(new Vec3(p1.pos.x, yFoot1 + yH1, p1.pos.z), cameraPos, viewPose);

            double yFoot2 = p2.pos.y;
            double yH2 = p2.height;
            Vector4f b0_2 = Render3DUtil.toViewSpace(new Vec3(p2.pos.x, yFoot2, p2.pos.z), cameraPos, viewPose);
            Vector4f b1_2 = Render3DUtil.toViewSpace(new Vec3(p2.pos.x, yFoot2 + yH2 * 0.12, p2.pos.z), cameraPos, viewPose);
            Vector4f t1_2 = Render3DUtil.toViewSpace(new Vec3(p2.pos.x, yFoot2 + yH2 * 0.88, p2.pos.z), cameraPos, viewPose);
            Vector4f t0_2 = Render3DUtil.toViewSpace(new Vec3(p2.pos.x, yFoot2 + yH2, p2.pos.z), cameraPos, viewPose);
            drawn += addQuadColored(builder, b0_1, b1_1, b1_2, b0_2, cEdge1, cBody1, cBody2, cEdge2);
            drawn += addQuadColored(builder, b1_1, t1_1, t1_2, b1_2, cBody1, cBody1, cBody2, cBody2);
            drawn += addQuadColored(builder, t1_1, t0_1, t0_2, t1_2, cBody1, cEdge1, cEdge2, cBody2);
        }

        Trails.drawMesh(builder, drawn);
    }

    private static int addQuadColored(BufferBuilder b, Vector4f v1, Vector4f v2, Vector4f v3, Vector4f v4,
                                      int c1, int c2, int c3, int c4) {
        b.addVertex(v1.x, v1.y, v1.z).setColor(c1);
        b.addVertex(v2.x, v2.y, v2.z).setColor(c2);
        b.addVertex(v3.x, v3.y, v3.z).setColor(c3);

        b.addVertex(v1.x, v1.y, v1.z).setColor(c1);
        b.addVertex(v3.x, v3.y, v3.z).setColor(c3);
        b.addVertex(v4.x, v4.y, v4.z).setColor(c4);
        return 6;
    }

    private static class RibbonPoint {
        final Vec3 pos;
        final float height;
        final float maxAge;
        float age = 0.0F;

        RibbonPoint(Vec3 pos, float height, float maxAge) {
            this.pos = pos;
            this.height = height;
            this.maxAge = maxAge;
        }

        boolean update(float dt) {
            this.age += dt;
            return this.age >= this.maxAge;
        }

        float getProgress() {
            return Math.min(1.0F, this.age / this.maxAge);
        }
    }
}