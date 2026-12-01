package cr7.mentality.auxiliary.render.renders.menuhelper;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import org.joml.Matrix3x2fc;
import cr7.mentality.auxiliary.render.pipline.Pipelines;
import cr7.mentality.auxiliary.render.renders.MenuCompanionRenderState;


public final class CellsRenderState extends MenuCompanionRenderState {
    private final float[] xs;
    private final float[] ys;
    private final int[] colors;
    private final int count;
    private final float size;

    public CellsRenderState(
            Matrix3x2fc pose,
            ScreenRectangle scissor,
            float[] xs,
            float[] ys,
            int[] colors,
            int count,
            float size,
            float boundsX,
            float boundsY,
            float boundsWidth,
            float boundsHeight
    ) {
        super(pose, scissor, boundsX, boundsY, boundsWidth, boundsHeight);
        this.xs = xs;
        this.ys = ys;
        this.colors = colors;
        this.count = count;
        this.size = size;
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
        float packedZ = PacksApex.packZ(0.0F, 0, false);
        int packedSizeX = PacksApex.packSize(this.size);
        int packedSizeY = PacksApex.packSize(this.size);
        int packedRadius = PacksApex.packRadius(0.0F);
        float packedBottom = PacksApex.packDual12(0.0F, 0.0F);
        float half = this.size * 0.5F;

        for (int i = 0; i < this.count; i++) {
            float x0 = this.xs[i];
            float y0 = this.ys[i];
            float x1 = x0 + this.size;
            float y1 = y0 + this.size;
            int color = this.colors[i];

            addVertex(vertexConsumer, x0, y0, -half, -half, packedZ, packedSizeX, packedSizeY, packedRadius, packedBottom, color);
            addVertex(vertexConsumer, x0, y1, -half, half, packedZ, packedSizeX, packedSizeY, packedRadius, packedBottom, color);
            addVertex(vertexConsumer, x1, y1, half, half, packedZ, packedSizeX, packedSizeY, packedRadius, packedBottom, color);
            addVertex(vertexConsumer, x1, y0, half, -half, packedZ, packedSizeX, packedSizeY, packedRadius, packedBottom, color);
        }
    }

    private void addVertex(
            VertexConsumer vertexConsumer,
            float x, float y,
            float localX, float localY,
            float packedZ, int packedSizeX, int packedSizeY,
            int packedRadius, float packedBottom,
            int color
    ) {
        vertexConsumer.addVertex(transformX(x, y), transformY(x, y), packedZ)
                .setColor(color)
                .setUv(localX, localY)
                .setUv1(packedSizeX, packedSizeY)
                .setUv2(packedRadius, packedRadius)
                .setNormal(0.0F, 0.0F, 0.0F)
                .setLineWidth(packedBottom);
    }

    @Override
    public RenderPipeline pipeline() {
        return Pipelines.RECT;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }
}
