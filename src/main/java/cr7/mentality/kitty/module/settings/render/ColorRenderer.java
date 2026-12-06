package cr7.mentality.kitty.module.settings.render;

import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.mainmenu.popup.impl.pupue.ColorPickerModal;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;


public class ColorRenderer extends SettingRenderer<ColorSetting> {
    private final Animation scrollAnim = new Animation(0.0F, 0.18F);
    private float lastX, lastY, lastW, lastH;

    public ColorRenderer(ColorSetting setting) {
        super(setting);
    }

    @Override
    public float getHeight() {
        return 16.0F * visAnim.getValue();
    }

    @Override
    public void render(float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        if (visAnim.getValue() <= 0.01F) return;

        this.lastX = x; this.lastY = y; this.lastW = width; this.lastH = height;
        float effectiveAlpha = alpha * visAnim.getValue();

        float previewW = 14.0F;
        float previewH = 8.0F;
        float previewX = x + width - previewW - 6.0F;
        float previewY = y + (height - previewH) / 2.0F;

        String displayName = Localization.get(setting.getName());
        float textStartX = x + 6.0F;
        float maxTextW = Math.max(0.0F, previewX - textStartX - 5.0F);
        float textW = Fonts.SF_MEDIUM.getWidth(displayName, 9.5F);
        float overflow = Math.max(0.0F, textW - maxTextW);

        boolean hovered = isHovered(mouseX, mouseY, x, y, width, height);
        scrollAnim.setTarget((hovered && overflow > 0.0F) ? 1.0F : 0.0F);
        scrollAnim.update();

        float scrollOffset = overflow * scrollAnim.getValue();

        Render2D.pushScissor(textStartX, y, maxTextW, height);
        Fonts.drawString(Fonts.SF_MEDIUM, displayName, textStartX - scrollOffset, y + 2.5F, 9.5F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, effectiveAlpha));
        Render2D.popScissor();

        Render2D.drawRoundedRect(previewX, previewY, previewW, previewH, 2.0F,
                ColorUtil.multiplyAlpha(setting.getValue(), effectiveAlpha));
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && visAnim.getValue() > 0.5F && isHovered(mouseX, mouseY, lastX, lastY, lastW, lastH)) {
            float spawnX = lastX + lastW + 8.0F;
            float spawnY = lastY;
            PanelRefractions.openModal(new ColorPickerModal(setting, spawnX, spawnY));
        }
    }
}