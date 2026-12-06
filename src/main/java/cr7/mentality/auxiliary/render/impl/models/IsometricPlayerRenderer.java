package cr7.mentality.auxiliary.render.impl.models;

import cr7.mentality.auxiliary.client.clients.Skins;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.util.impl.IsometricPlayerRenderState;
import cr7.mentality.kitty.render.util.impl.IsometricPlayerRenderState.Quad;
import cr7.mentality.enjoy.RenderExtend;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.*;

public final class IsometricPlayerRenderer {

    private static final Map<String, List<ModelBox>> GEOMETRY_CACHE = new HashMap<>();

    public static void draw(String playerName, float cx, float cy, float scale, float yaw, float alpha) {
        if (playerName == null || playerName.isEmpty()) return;
        Identifier skin = Skins.getSkin(playerName);
        if (skin == null) return;
        draw(skin, Skins.isSlim(playerName), Skins.getLayerMask(playerName), playerName,
                cx, cy, scale, yaw, alpha);
    }

    public static void draw(Identifier skin, boolean slim, byte[] mask, String cacheKey, float cx, float cy, float scale, float yaw, float alpha) {
        if (skin == null || cacheKey == null) return;

        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor == null) return;

        String key = cacheKey + "_" + slim;
        List<ModelBox> boxes = GEOMETRY_CACHE.get(key);
        if (boxes == null || (mask != null && boxes.size() <= 6)) {
            boxes = buildSkinGeometry(mask, slim);
            if (mask != null || cacheKey.startsWith("skin:")) {
                GEOMETRY_CACHE.put(key, boxes);
            }
        }

        float c = (float) Math.cos(yaw);
        float s = (float) Math.sin(yaw);

        float pitch = 0.12F;
        float cp = (float) Math.cos(pitch);
        float sp = (float) Math.sin(pitch);

        int baseAlpha = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        List<Quad> quads = new ArrayList<>(boxes.size());

        for (ModelBox box : boxes) {
            float nx = box.nx;
            float ny = box.ny;
            float nz = box.nz;

            float rnx = nx * c + nz * s;
            float rny = ny;
            float rnz = -nx * s + nz * c;

            float depthNormal = rny * sp + rnz * cp;
            if (depthNormal >= 0.0F) {
                continue;
            }

            Quad quad = new Quad();
            quad.depth = 0.0F;

            for (int i = 0; i < 4; i++) {
                float vx = box.x[i];
                float vy = box.y[i];
                float vz = box.z[i];

                float rx = vx * c + vz * s;
                float rz = -vx * s + vz * c;

                quad.screenX[i] = cx + rx * scale;
                quad.screenY[i] = cy + ((vy + 16.0F) * cp - rz * sp) * scale;
                quad.u[i] = box.u[i];
                quad.v[i] = box.v[i];

                quad.depth += (vy + 16.0F) * sp + rz * cp;
            }

            quad.depth /= 4.0F;
            if (box.isOverlay) {
                quad.depth -= 0.05F;
            }

            float light = 0.85F - 0.15F * ny - 0.05F * nz;
            int r = Math.round(Math.min(1.0F, Math.max(0.0F, light)) * 255.0F);
            quad.color = (baseAlpha << 24) | (r << 16) | (r << 8) | r;

            quads.add(quad);
        }

        quads.sort(Comparator.comparingDouble(q -> -q.depth));

        Render2DUtil.queue(new IsometricPlayerRenderState(
                extractor.pose(),
                skin,
                quads,
                cx - 100.0F, cy - 120.0F, 200.0F, 240.0F,
                Render2DUtil.currentScissor()
        ));
    }

    private static List<ModelBox> buildSkinGeometry(byte[] mask, boolean slim) {
        List<ModelBox> boxes = new ArrayList<>();
        int armWidth = slim ? 3 : 4;

        addBox(boxes, -4.0F, -32.0F, -4.0F, 8, 8, 8, 0, 0, false, null, 0.0F);
        addBox(boxes, -4.0F, -24.0F, -2.0F, 8, 12, 4, 16, 16, false, null, 0.0F);
        addBox(boxes, -4.0F - armWidth, -24.0F, -2.0F, armWidth, 12, 4, 40, 16, false, null, 0.0F);
        addBox(boxes, 4.0F, -24.0F, -2.0F, armWidth, 12, 4, 32, 48, false, null, 0.0F);
        addBox(boxes, -3.95F, -12.0F, -2.0F, 4, 12, 4, 0, 16, false, null, 0.0F);
        addBox(boxes, -0.05F, -12.0F, -2.0F, 4, 12, 4, 16, 48, false, null, 0.0F);
        addBox(boxes, -4.0F, -32.0F, -4.0F, 8, 8, 8, 32, 0, true, mask, 0.45F);
        addBox(boxes, -4.0F, -24.0F, -2.0F, 8, 12, 4, 16, 32, true, mask, 0.32F);
        addBox(boxes, -4.0F - armWidth, -24.0F, -2.0F, armWidth, 12, 4, 40, 32, true, mask, 0.32F);
        addBox(boxes, 4.0F, -24.0F, -2.0F, armWidth, 12, 4, 48, 48, true, mask, 0.32F);
        addBox(boxes, -3.95F, -12.0F, -2.0F, 4, 12, 4, 0, 32, true, mask, 0.32F);
        addBox(boxes, -0.05F, -12.0F, -2.0F, 4, 12, 4, 0, 48, true, mask, 0.32F);

        return boxes;
    }

    private static void addBox(List<ModelBox> list, float x, float y, float z, int w, int h, int d,
                               int u, int v, boolean overlay, byte[] mask, float expand) {
        float x0 = x - expand, x1 = x + w + expand;
        float y0 = y - expand, y1 = y + h + expand;
        float z0 = z - expand, z1 = z + d + expand;
        addFace(list, x0, y0, z0, x1, y1, z0, u + d, v + d, w, h, 0, 0, -1, overlay, mask, 0);
        addFace(list, x1, y0, z1, x0, y1, z1, u + d + w + d, v + d, w, h, 0, 0, 1, overlay, mask, 1);
        addFace(list, x0, y0, z1, x1, y0, z0, u + d, v, w, d, 0, -1, 0, overlay, mask, 2);
        addFace(list, x0, y1, z0, x1, y1, z1, u + d + w, v, w, d, 0, 1, 0, overlay, mask, 3);
        addFace(list, x0, y0, z1, x0, y1, z0, u, v + d, d, h, -1, 0, 0, overlay, mask, 4);
        addFace(list, x1, y0, z0, x1, y1, z1, u + d + w, v + d, d, h, 1, 0, 0, overlay, mask, 5);
    }

    private static void addFace(List<ModelBox> list, float x0, float y0, float z0, float x1, float y1, float z1,
                                int u, int v, int w, int h, float nx, float ny, float nz,
                                boolean overlay, byte[] mask, int faceType) {
        if (!overlay || mask == null) {
            ModelBox box = new ModelBox();
            setQuad(box, x0, y0, z0, x1, y1, z1, faceType);
            setUV(box, u, v, w, h);
            box.nx = nx; box.ny = ny; box.nz = nz; box.isOverlay = false;
            list.add(box);
            return;
        }

        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int texU = u + px;
                int texV = v + py;
                int maskIdx = texV * 64 + texU;

                if (maskIdx >= 0 && maskIdx < mask.length && (mask[maskIdx] & 255) > 16) {
                    float fx0 = x0 + (x1 - x0) * (px / (float) w);
                    float fx1 = x0 + (x1 - x0) * ((px + 1) / (float) w);
                    float fy0 = y0 + (y1 - y0) * (py / (float) h);
                    float fy1 = y0 + (y1 - y0) * ((py + 1) / (float) h);
                    float fz0 = z0 + (z1 - z0) * (px / (float) w);
                    float fz1 = z0 + (z1 - z0) * ((px + 1) / (float) w);

                    ModelBox pixelBox = new ModelBox();
                    pixelBox.nx = nx; pixelBox.ny = ny; pixelBox.nz = nz;
                    pixelBox.isOverlay = true;

                    if (faceType == 0 || faceType == 1) {
                        setQuad(pixelBox, fx0, fy0, z0, fx1, fy1, z1, faceType);
                    } else if (faceType == 2 || faceType == 3) {
                        float pz0 = z0 + (z1 - z0) * (py / (float) h);
                        float pz1 = z0 + (z1 - z0) * ((py + 1) / (float) h);
                        setQuad(pixelBox, fx0, y0, pz0, fx1, y1, pz1, faceType);
                    } else {
                        float pz0 = z0 + (z1 - z0) * (px / (float) w);
                        float pz1 = z0 + (z1 - z0) * ((px + 1) / (float) w);
                        setQuad(pixelBox, x0, fy0, pz0, x1, fy1, pz1, faceType);
                    }

                    setUV(pixelBox, texU, texV, 1, 1);
                    list.add(pixelBox);
                }
            }
        }
    }

    private static void setQuad(ModelBox b, float x0, float y0, float z0, float x1, float y1, float z1, int faceType) {
        switch (faceType) {
            case 0 -> {
                b.x[0] = x0; b.y[0] = y0; b.z[0] = z0;
                b.x[1] = x1; b.y[1] = y0; b.z[1] = z0;
                b.x[2] = x1; b.y[2] = y1; b.z[2] = z0;
                b.x[3] = x0; b.y[3] = y1; b.z[3] = z0;
            }
            case 1 -> {
                b.x[0] = x1; b.y[0] = y0; b.z[0] = z1;
                b.x[1] = x0; b.y[1] = y0; b.z[1] = z1;
                b.x[2] = x0; b.y[2] = y1; b.z[2] = z1;
                b.x[3] = x1; b.y[3] = y1; b.z[3] = z1;
            }
            case 2 -> {
                b.x[0] = x0; b.y[0] = y0; b.z[0] = z1;
                b.x[1] = x1; b.y[1] = y0; b.z[1] = z1;
                b.x[2] = x1; b.y[2] = y0; b.z[2] = z0;
                b.x[3] = x0; b.y[3] = y0; b.z[3] = z0;
            }
            case 3 -> {
                b.x[0] = x0; b.y[0] = y1; b.z[0] = z0;
                b.x[1] = x1; b.y[1] = y1; b.z[1] = z0;
                b.x[2] = x1; b.y[2] = y1; b.z[2] = z1;
                b.x[3] = x0; b.y[3] = y1; b.z[3] = z1;
            }
            case 4 -> {
                b.x[0] = x0; b.y[0] = y0; b.z[0] = z1;
                b.x[1] = x0; b.y[1] = y0; b.z[1] = z0;
                b.x[2] = x0; b.y[2] = y1; b.z[2] = z0;
                b.x[3] = x0; b.y[3] = y1; b.z[3] = z1;
            }
            case 5 -> {
                b.x[0] = x1; b.y[0] = y0; b.z[0] = z0;
                b.x[1] = x1; b.y[1] = y0; b.z[1] = z1;
                b.x[2] = x1; b.y[2] = y1; b.z[2] = z1;
                b.x[3] = x1; b.y[3] = y1; b.z[3] = z0;
            }
        }
    }

    private static void setUV(ModelBox box, int u, int v, int w, int h) {
        box.u[0] = u / 64.0F;        box.v[0] = v / 64.0F;
        box.u[1] = (u + w) / 64.0F;  box.v[1] = v / 64.0F;
        box.u[2] = (u + w) / 64.0F;  box.v[2] = (v + h) / 64.0F;
        box.u[3] = u / 64.0F;        box.v[3] = (v + h) / 64.0F;
    }

    private static class ModelBox {
        final float[] x = new float[4];
        final float[] y = new float[4];
        final float[] z = new float[4];
        final float[] u = new float[4];
        final float[] v = new float[4];
        float nx, ny, nz;
        boolean isOverlay;
    }
}