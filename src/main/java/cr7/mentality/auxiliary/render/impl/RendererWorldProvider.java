package cr7.mentality.auxiliary.render.impl;

import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;


public record RendererWorldProvider(LevelRenderState levelRenderState, CameraRenderState cameraRenderState, float tickDelta) { }