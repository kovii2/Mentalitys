package cr7.mentality.enjoy.event.list;

import cr7.mentality.enjoy.event.Event;
import net.minecraft.world.phys.Vec3;
import static cr7.mentality.IMinecraft.mc;

public final class LevelRenderPostEvent extends Event {
    public Vec3 getCameraPos() {
        if (mc.gameRenderer != null && mc.gameRenderer.gameRenderState() != null
                && mc.gameRenderer.gameRenderState().levelRenderState != null
                && mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState != null) {
            return mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.pos;
        }
        return mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null
                ? mc.gameRenderer.mainCamera().position()
                : Vec3.ZERO;
    }
}