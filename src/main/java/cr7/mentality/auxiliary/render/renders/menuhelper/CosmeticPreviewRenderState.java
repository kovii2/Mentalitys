package cr7.mentality.auxiliary.render.renders.menuhelper;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexConsumer;
import cr7.mentality.auxiliary.render.pipline.Pipelines;
import cr7.mentality.auxiliary.render.renders.MenuCompanionRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fc;

import java.util.List;

public final class CosmeticPreviewRenderState extends MenuCompanionRenderState {
    private final Identifier textureId;
    private final List<IsometricPlayerRenderState.Quad> quads;

    public CosmeticPreviewRenderState(
            Matrix3x2fc pose, Identifier textureId, List<IsometricPlayerRenderState.Quad> quads,
            float x, float y, float width, float height, ScreenRectangle scissor
    ) {
        super(pose, scissor, x, y, width, height);
        this.textureId = textureId;
        this.quads = quads;
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
        int packedSizeX = PacksApex.packSize(2000.0F);
        int packedSizeY = PacksApex.packSize(2000.0F);
        int packLocalZero = PacksApex.packSignedSize(0.0F);

        for (IsometricPlayerRenderState.Quad q : this.quads) {
            for (int i = 0; i < 4; i++) {
                vertexConsumer.addVertex(transformX(q.screenX[i], q.screenY[i]), transformY(q.screenX[i], q.screenY[i]), 0.0F)
                        .setColor(q.color)
                        .setUv(q.u[i], q.v[i])
                        .setUv1(packLocalZero, packLocalZero)
                        .setUv2(packedSizeX, packedSizeY)
                        .setNormal(0.0F, 0.0F, 1.0F)
                        .setLineWidth(0.0F);
            }
        }
    }

    @Override
    public RenderPipeline pipeline() {
        return Pipelines.TEXTURE;
    }

    @Override
    public TextureSetup textureSetup() {
        if (this.textureId == null) return null;
        AbstractTexture tex = mc.getTextureManager().getTexture(this.textureId);
        if (tex == null) return null;

        return TextureSetup.singleTexture(
                tex.getTextureView(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, false)
        );
    }
}
