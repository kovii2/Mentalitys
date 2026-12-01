package cr7.mentality.enjoy.event.list;

import lombok.Getter;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.joml.Matrix4fc;
import cr7.mentality.enjoy.event.Event;


@Getter
public final class LevelRenderEvent extends Event {
    private LevelRenderer levelRenderer;
    private LevelRenderState levelRenderState;
    private CameraRenderState cameraRenderState;
    private DeltaTracker deltaTracker;
    private Matrix4fc projectionMatrix;

    public LevelRenderEvent set(LevelRenderer levelRenderer, LevelRenderState levelRenderState, CameraRenderState cameraRenderState, DeltaTracker deltaTracker, Matrix4fc projectionMatrix) {
        this.levelRenderer = levelRenderer;
        this.levelRenderState = levelRenderState;
        this.cameraRenderState = cameraRenderState;
        this.deltaTracker = deltaTracker;
        this.projectionMatrix = projectionMatrix;
        return this;
    }
    public float getPartialTicks() {
        return this.deltaTracker != null ? this.deltaTracker.getGameTimeDeltaPartialTick(false) : 1.0f;
    }
}