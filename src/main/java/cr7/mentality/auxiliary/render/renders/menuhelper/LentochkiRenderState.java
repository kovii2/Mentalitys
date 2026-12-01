package cr7.mentality.auxiliary.render.renders.menuhelper;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import org.joml.Matrix3x2fc;
import cr7.mentality.auxiliary.render.pipline.Pipelines;
import cr7.mentality.auxiliary.render.renders.MenuCompanionRenderState;

public final class LentochkiRenderState extends MenuCompanionRenderState {
    private final float[] xCoords;
    private final float[] yCoords;
    private final int count;
    private final float thickness;
    private final int color;

    public LentochkiRenderState(Matrix3x2fc pose, float[] xCoords, float[] yCoords, int count, float thickness, int color, ScreenRectangle scissor) {
        super(pose, scissor, 0.0F, 0.0F, 4000.0F, 4000.0F);
        this.xCoords = xCoords;
        this.yCoords = yCoords;
        this.count = count;
        this.thickness = thickness;
        this.color = color;
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
        if (this.count < 2) return;

        float halfT = this.thickness * 0.5F;
        float aaSpread = 0.85F;
        float totalExt = halfT + aaSpread;

        float packedZ = PacksApex.packZ(0.0F, 0, false);
        int packedSizeX = PacksApex.packSize(8000.0F);
        int packedSizeY = PacksApex.packSize(halfT * 2.0F);

        float[] topX = new float[this.count];
        float[] topY = new float[this.count];
        float[] botX = new float[this.count];
        float[] botY = new float[this.count];

        for (int i = 0; i < this.count; i++) {
            float dx, dy;
            if (i == 0) {
                dx = this.xCoords[1] - this.xCoords[0];
                dy = this.yCoords[1] - this.yCoords[0];
            } else if (i == this.count - 1) {
                dx = this.xCoords[i] - this.xCoords[i - 1];
                dy = this.yCoords[i] - this.yCoords[i - 1];
            } else {
                dx = this.xCoords[i + 1] - this.xCoords[i - 1];
                dy = this.yCoords[i + 1] - this.yCoords[i - 1];
            }

            float len = (float) Math.hypot(dx, dy);
            if (len < 0.0001F) len = 1.0F;

            float nx = -dy / len;
            float ny = dx / len;

            topX[i] = this.xCoords[i] + nx * totalExt;
            topY[i] = this.yCoords[i] + ny * totalExt;
            botX[i] = this.xCoords[i] - nx * totalExt;
            botY[i] = this.yCoords[i] - ny * totalExt;
        }

        for (int i = 0; i < this.count - 1; i++) {
            addVertex(vertexConsumer, topX[i], topY[i], 0.0F, -totalExt, packedZ, packedSizeX, packedSizeY);
            addVertex(vertexConsumer, botX[i], botY[i], 0.0F, totalExt, packedZ, packedSizeX, packedSizeY);
            addVertex(vertexConsumer, botX[i + 1], botY[i + 1], 0.0F, totalExt, packedZ, packedSizeX, packedSizeY);
            addVertex(vertexConsumer, topX[i + 1], topY[i + 1], 0.0F, -totalExt, packedZ, packedSizeX, packedSizeY);
        }
    }

    private void addVertex(VertexConsumer vertexConsumer, float x, float y, float localX, float localY, float packedZ, int packedSizeX, int packedSizeY) {
        vertexConsumer.addVertex(transformX(x, y), transformY(x, y), packedZ)
                .setColor(this.color)
                .setUv(localX, localY)
                .setUv1(packedSizeX, packedSizeY)
                .setUv2(0, 0)
                .setNormal(0.0F, 0.0F, 0.0F)
                .setLineWidth(0.0F);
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