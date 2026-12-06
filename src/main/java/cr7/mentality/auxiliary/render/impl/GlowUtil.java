package cr7.mentality.auxiliary.render.impl;

import com.mojang.blaze3d.platform.NativeImage;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.kitty.render.sys2d.Render2D;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix3x2fStack;

import java.io.InputStream;
import java.util.Optional;


public final class GlowUtil implements IMinecraft {

    private static final Identifier RAW_BLOOM = Identifier.fromNamespaceAndPath("mentality", "images/bloom/dashbloom.png");
    private static final Identifier RAW_BLOOM_SAMPLE = Identifier.fromNamespaceAndPath("mentality", "images/bloom/dashbloomsample.png");
    private static Identifier CLEAN_BLOOM = null;
    private static Identifier CLEAN_BLOOM_SAMPLE = null;
    private static boolean initialized = false;

    public enum GlowMode {
        OFF("Выкл"),
        BLOOM("Bloom"),
        SAMPLE("Sample"),
        BOTH("Оба");

        private final String title;
        GlowMode(String title) { this.title = title; }
        public String getTitle() { return title; }

        public static GlowMode fromString(String val) {
            for (GlowMode mode : values()) {
                if (mode.name().equalsIgnoreCase(val) || mode.title.equalsIgnoreCase(val)) {
                    return mode;
                }
            }
            return BOTH;
        }
    }

    private static void initTextures() {
        if (initialized) return;
        CLEAN_BLOOM = convertBlackToAlpha(RAW_BLOOM, "clean_dashbloom");
        CLEAN_BLOOM_SAMPLE = convertBlackToAlpha(RAW_BLOOM_SAMPLE, "clean_dashbloomsample");
        initialized = true;
    }


    private static Identifier convertBlackToAlpha(Identifier rawId, String generatedName) {
        try {
            Optional<Resource> resource = mc.getResourceManager().getResource(rawId);
            if (resource.isEmpty()) {
                return rawId;
            }

            NativeImage original;
            try (InputStream in = resource.get().open()) {
                original = NativeImage.read(in);
            }

            int width = original.getWidth();
            int height = original.getHeight();
            NativeImage cleanImage = new NativeImage(width, height, true);

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int pixel = original.getPixel(x, y);
                    int r = pixel & 0xFF;
                    int g = (pixel >> 8) & 0xFF;
                    int b = (pixel >> 16) & 0xFF;
                    int a = (pixel >> 24) & 0xFF;
                    int luma = Math.max(r, Math.max(g, b));
                    int finalAlpha = (luma * a) / 255;
                    int newPixel = (finalAlpha << 24) | 0x00FFFFFF;
                    cleanImage.setPixel(x, y, newPixel);
                }
            }

            Identifier cleanId = Identifier.fromNamespaceAndPath("mentality", "textures/generated/" + generatedName + ".png");
            DynamicTexture dynTexture = new DynamicTexture(() -> generatedName, cleanImage);
            mc.getTextureManager().register(cleanId, dynTexture);

            return cleanId;
        } catch (Exception e) {
            e.printStackTrace();
            return rawId;
        }
    }


    public static void renderGlow(Matrix3x2fStack pose, float renderSize, int color, float alpha, GlowMode mode, boolean isCube) {
        if (mode == GlowMode.OFF || alpha <= 0.005F) return;

        if (!initialized) {
            initTextures();
        }

        if (mode == GlowMode.BLOOM || mode == GlowMode.BOTH) {
            float bloomMultiplier = isCube ? 2.2F : 1.8F;
            float glowSize = renderSize * bloomMultiplier;
            float halfGlow = glowSize * 0.5F;
            int bloomColor = ColorUtil.multiplyAlpha(color, alpha * 0.35F);

            Identifier tex = CLEAN_BLOOM != null ? CLEAN_BLOOM : RAW_BLOOM;
            Render2D.drawTexture(tex, -halfGlow, -halfGlow, glowSize, glowSize, 0.0F, bloomColor);
        }

        if (mode == GlowMode.SAMPLE || mode == GlowMode.BOTH) {
            float sampleMultiplier = isCube ? 0.9F : 0.7F;
            float glowSize = renderSize * sampleMultiplier;
            float halfGlow = glowSize * 0.5F;
            int sampleColor = ColorUtil.multiplyAlpha(color, alpha * 0.55F);

            Identifier tex = CLEAN_BLOOM_SAMPLE != null ? CLEAN_BLOOM_SAMPLE : RAW_BLOOM_SAMPLE;
            Render2D.drawTexture(tex, -halfGlow, -halfGlow, glowSize, glowSize, 0.0F, sampleColor);
        }
    }
}