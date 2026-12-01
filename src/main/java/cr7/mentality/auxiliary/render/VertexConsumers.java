package cr7.mentality.auxiliary.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import cr7.mentality.auxiliary.render.world.module.hitmodels.ModelRenderer;

public class VertexConsumers implements VertexConsumer {
    private final BufferBuilder builder;
    private final boolean triangulateQuads;
    private final boolean positionOnly;

    private float curX, curY, curZ;
    private float curU, curV;
    private int curR = 255, curG = 255, curB = 255, curA = 255;
    private boolean pending = false;

    private final float[] qX = new float[4];
    private final float[] qY = new float[4];
    private final float[] qZ = new float[4];
    private final float[] qU = new float[4];
    private final float[] qV = new float[4];
    private final int[] qR = new int[4];
    private final int[] qG = new int[4];
    private final int[] qB = new int[4];
    private final int[] qA = new int[4];
    private int quadIndex = 0;


    public VertexConsumers() {
        this(null, false, false);
    }

    public VertexConsumers(BufferBuilder builder) {
        this(builder, true, true);
    }


    public VertexConsumers(BufferBuilder builder, boolean triangulateQuads, boolean positionOnly) {
        this.builder = builder;
        this.triangulateQuads = triangulateQuads;
        this.positionOnly = positionOnly;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        this.commit();
        this.curX = x;
        this.curY = y;
        this.curZ = z;
        this.pending = true;
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        this.curR = r;
        this.curG = g;
        this.curB = b;
        this.curA = a;
        return this;
    }

    @Override
    public VertexConsumer setColor(int argb) {
        return this.setColor(
                (argb >> 16) & 0xFF,
                (argb >> 8) & 0xFF,
                argb & 0xFF,
                (argb >>> 24) & 0xFF
        );
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        this.curU = u;
        this.curV = v;
        return this;
    }

    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    @Override public VertexConsumer setLineWidth(float width) { return this; }


    public void commit() {
        if (!this.pending) return;
        this.pending = false;

        if (this.triangulateQuads) {
            this.qX[this.quadIndex] = this.curX;
            this.qY[this.quadIndex] = this.curY;
            this.qZ[this.quadIndex] = this.curZ;
            this.qU[this.quadIndex] = this.curU;
            this.qV[this.quadIndex] = this.curV;
            this.qR[this.quadIndex] = this.curR;
            this.qG[this.quadIndex] = this.curG;
            this.qB[this.quadIndex] = this.curB;
            this.qA[this.quadIndex] = this.curA;
            this.quadIndex++;

            if (this.quadIndex == 4) {
                emitFromQuad(0);
                emitFromQuad(1);
                emitFromQuad(2);
                emitFromQuad(0);
                emitFromQuad(2);
                emitFromQuad(3);
                this.quadIndex = 0;
            }
        } else {
            writeVertex(this.curX, this.curY, this.curZ, this.curU, this.curV,
                    this.curR, this.curG, this.curB, this.curA);
        }
    }

    private void emitFromQuad(int i) {
        writeVertex(this.qX[i], this.qY[i], this.qZ[i], this.qU[i], this.qV[i],
                this.qR[i], this.qG[i], this.qB[i], this.qA[i]);
    }

    private void writeVertex(float x, float y, float z, float u, float v, int r, int g, int b, int a) {
        if (this.builder != null) {
            this.builder.addVertex(x, y, z);
            if (!this.positionOnly) {
                this.builder.setUv(u, v).setColor(r, g, b, a);
            }
        } else {
            if (ModelRenderer.vertexCount < 262144) {
                ModelRenderer.staging
                        .putFloat(x)
                        .putFloat(y)
                        .putFloat(z)
                        .putFloat(u)
                        .putFloat(v)
                        .put((byte) r)
                        .put((byte) g)
                        .put((byte) b)
                        .put((byte) a);
                ModelRenderer.vertexCount++;
            }
        }
    }


    public void finish() {
        this.commit();
        if (this.quadIndex > 0) {
            for (int i = 0; i < this.quadIndex; i++) {
                emitFromQuad(i);
            }
            this.quadIndex = 0;
        }
    }
    public void reset() {
        this.pending = false;
        this.quadIndex = 0;
    }
}