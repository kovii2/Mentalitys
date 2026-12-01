package cr7.mentality.auxiliary.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

import static cr7.mentality.IMinecraft.mc;

public final class Render3DUtil {
    private static final Matrix4f LEVEL_PROJECTION = new Matrix4f();
    private static boolean levelProjectionCaptured;

    private Render3DUtil() {
    }

    public static Vec3 interpolatedPosition(Entity entity, float tickDelta) {
        return new Vec3(
                Mth.lerp(tickDelta, entity.xOld, entity.getX()),
                Mth.lerp(tickDelta, entity.yOld, entity.getY()),
                Mth.lerp(tickDelta, entity.zOld, entity.getZ())
        );
    }

    public static AABB interpolatedBoundingBox(Entity entity, float tickDelta) {
        if (entity == null) return new AABB(0, 0, 0, 0, 0, 0);
        Vec3 pos = interpolatedPosition(entity, tickDelta);
        double halfW = entity.getBbWidth() / 2.0;
        double height = entity.getBbHeight();
        return new AABB(
                pos.x - halfW, pos.y, pos.z - halfW,
                pos.x + halfW, pos.y + height, pos.z + halfW
        );
    }

    public static Matrix4f buildBillboardPose(Camera camera, Vec3 worldPos, double offsetY, float zRotationDegrees) {
        Vec3 cameraPos = camera.position();
        PoseStack poseStack = new PoseStack();
        poseStack.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
        poseStack.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
        poseStack.translate(
                worldPos.x - cameraPos.x,
                worldPos.y - cameraPos.y + offsetY,
                worldPos.z - cameraPos.z
        );
        poseStack.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
        poseStack.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
        if (zRotationDegrees != 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(zRotationDegrees));
        }
        return new Matrix4f(poseStack.last().pose());
    }

    public static Matrix4f cameraViewPose(Camera camera) {
        return camera.getViewRotationMatrix(new Matrix4f());
    }

    public static CameraRenderState getCameraState() {
        if (mc.gameRenderer == null) return null;
        CameraRenderState state = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        return (state != null && state.initialized) ? state : null;
    }

    public static Vector4f worldToViewSpace(Vec3 worldPos) {
        if (worldPos == null || mc.gameRenderer == null) return null;
        CameraRenderState cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        if (!cameraState.initialized) return null;

        Vector4f view = new Vector4f(
                (float) (worldPos.x - cameraState.pos.x()),
                (float) (worldPos.y - cameraState.pos.y()),
                (float) (worldPos.z - cameraState.pos.z()),
                1.0F
        );
        cameraState.viewRotationMatrix.transform(view);
        return view;
    }

    public static Vector4f worldToViewSpace(double x, double y, double z) {
        return worldToViewSpace(new Vec3(x, y, z));
    }

    public static Vector4f toViewSpace(double x, double y, double z, Vec3 cameraPos, Matrix4f pose, Vector4f out) {
        out.set(
                (float) (x - cameraPos.x),
                (float) (y - cameraPos.y),
                (float) (z - cameraPos.z),
                1.0F
        );
        return pose.transform(out);
    }

    public static Vector4f toViewSpace(Vec3 point, Vec3 cameraPos, Matrix4f pose) {
        Vector4f vec = new Vector4f(
                (float) (point.x - cameraPos.x),
                (float) (point.y - cameraPos.y),
                (float) (point.z - cameraPos.z),
                1.0F
        );
        return pose.transform(vec);
    }

    public static void captureLevelProjection(Matrix4fc projection) {
        LEVEL_PROJECTION.set(projection);
        levelProjectionCaptured = true;
    }

    public static Matrix4f levelProjectionCopy() {
        return levelProjectionCaptured ? new Matrix4f(LEVEL_PROJECTION) : null;
    }

    public static ScreenPoint projectToScreen(Minecraft mc, Vec3 pos) {
        if (pos == null || mc.getWindow() == null || mc.gameRenderer == null || !levelProjectionCaptured) {
            return null;
        }

        CameraRenderState cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        if (!cameraState.initialized) {
            return null;
        }

        int guiWidth = mc.getWindow().getGuiScaledWidth();
        int guiHeight = mc.getWindow().getGuiScaledHeight();
        if (guiWidth <= 0 || guiHeight <= 0) {
            return null;
        }

        Vector4f clip = new Vector4f(
                (float) (pos.x - cameraState.pos.x()),
                (float) (pos.y - cameraState.pos.y()),
                (float) (pos.z - cameraState.pos.z()),
                1.0F
        );
        cameraState.viewRotationMatrix.transform(clip);
        LEVEL_PROJECTION.transform(clip);
        if (clip.w <= 1.0E-4F) {
            return null;
        }

        float ndcX = clip.x / clip.w;
        float ndcY = clip.y / clip.w;
        if (Math.abs(ndcX) > 2.0F || Math.abs(ndcY) > 2.0F) {
            return null;
        }

        float screenX = (ndcX + 1.0F) * 0.5F * guiWidth;
        float screenY = (1.0F - ndcY) * 0.5F * guiHeight;
        return new ScreenPoint(screenX, screenY);
    }

    public static ScreenPoint projectToScreen(Vec3 pos) {
        return projectToScreen(mc, pos);
    }

    public static boolean projectToScreen(Vec3 worldPos, double[] screenPos) {
        if (worldPos == null || screenPos == null || screenPos.length < 2) return false;
        ScreenPoint sp = projectToScreen(mc, worldPos);
        if (sp == null) return false;
        screenPos[0] = sp.x();
        screenPos[1] = sp.y();
        return true;
    }

    public record ScreenPoint(float x, float y) {
        public double getX() { return x; }
        public double getY() { return y; }
    }

    public record ScreenBounds(float minX, float minY, float maxX, float maxY) {
        public float width() {
            return maxX - minX;
        }

        public float height() {
            return maxY - minY;
        }
    }
}