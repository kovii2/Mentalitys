package cr7.mentality.kitty.render.font;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.util.impl.TextRenderState;


public final class Fonts {
    public static final MsdfFont SF_MEDIUM = MsdfFont.load(Identifier.parse("mentality:fonts/msdf/medium.json"));
    public static final MsdfFont ICONS = MsdfFont.load(Identifier.parse("mentality:fonts/icons.json"));
    public static final MsdfFont ICONS_V2 = MsdfFont.load(Identifier.parse("mentality:fonts/msdf/icons.json"));
    public static final MsdfFont Sf_Da =MsdfFont.load(Identifier.parse("mentality:fonts/sfmedium.json"));

    public static void drawString(MsdfFont font, String text, float x, float y, float size, int color) {
        draw(font, text, x, y, size, color, TextAlign.LEFT);
    }

    public static void drawCenteredString(MsdfFont font, String text, float x, float y, float size, int color) {
        draw(font, text, x, y, size, color, TextAlign.CENTER);
    }

    public static void drawIcon(IconUse icon, float x, float y, float size, int color) {
        draw(font(icon), icon.glyph, x, y, size, color, TextAlign.LEFT);
    }
    public static void drawCenteredIcon(IconUse icon, float x, float y, float size, int color) {
        draw(font(icon), icon.glyph, x, y, size, color, TextAlign.CENTER);
    }

    public static float getIconWidth(IconUse icon, float size) {
        return font(icon).getWidth(icon.glyph, size);
    }

    private static MsdfFont font(IconUse icon) {
        return icon.alt ? ICONS_V2 : ICONS;
    }

    private static void draw(MsdfFont font, String text, float x, float y, float size, int color, TextAlign align) {
        if (Render2DUtil.hasEmptyScissor()) return;
        if (font == null || text == null || text.isEmpty()) return;
        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor == null) return;
        Render2DUtil.queue(new TextRenderState(extractor.pose(), font, x, y, size, font.shape(text), color, align, 0.0F, Render2DUtil.currentScissor()));
    }

    private Fonts() {}
}