package cr7.mentality.kitty.display.mainmenu;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.MathUtil;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;


public final class UiChrome {
    private UiChrome() {}

    public static void window(float x, float y, float width, float height, float radius, float blur,
                              float alpha, float accentTint) {
        int bg = ColorUtil.lerp(0xFF0D0E14, Theme.getAccentColor(), accentTint);
        Render2D.drawBlur(x, y, width, height, blur, ColorUtil.multiplyAlpha(bg, alpha * 0.85F), alpha);
        Render2D.drawRoundedRect(x, y, width, height, radius, ColorUtil.multiplyAlpha(bg, alpha * 0.90F));
    }

    public static void card(float x, float y, float width, float height, float alpha) {
        Render2D.drawBlur(x, y, width, height, 10.0F, 0x880C0D14, alpha);
        Render2D.drawRoundedRect(x, y, width, height, 5.0F, ColorUtil.multiplyAlpha(0xEE111218, alpha));
    }

    public static boolean closeHit(float x, float y, float size, int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + size && mouseY >= y && mouseY <= y + size;
    }

    public static boolean closeButton(float x, float y, float size, int mouseX, int mouseY, float alpha) {
        boolean hover = closeHit(x, y, size, mouseX, mouseY);
        Render2D.drawRoundedRect(x, y, size, size, 3.5F,
                ColorUtil.multiplyAlpha(hover ? 0x44EF4444 : 0x221B1D26, alpha));
        float icon = size - 6.0F;
        Fonts.drawIcon(IconUse.CROSS, x + (size - icon) / 2.0F, y + (size - icon) / 2.0F, icon,
                ColorUtil.multiplyAlpha(hover ? 0xFFEF4444 : Theme.TEXT_MUTED, alpha));
        return hover;
    }

    public static String ellipsize(String text, float maxWidth, float size) {
        if (text == null || Fonts.SF_MEDIUM.getWidth(text, size) <= maxWidth) return text;
        float dots = Fonts.SF_MEDIUM.getWidth("...", size);
        return Fonts.SF_MEDIUM.trimToWidth(text, maxWidth - dots, size) + "...";
    }

    public static void slider(float x, float y, float width, float progress, float alpha) {
        float fill = MathUtil.clamp01(progress);
        Render2D.drawRoundedRect(x, y, width, 3.0F, 1.5F, ColorUtil.multiplyAlpha(0xFF222430, alpha));
        Render2D.drawRoundedRect(x, y, width * fill, 3.0F, 1.5F, ColorUtil.multiplyAlpha(Theme.getAccentColor(), alpha));
    }
}
