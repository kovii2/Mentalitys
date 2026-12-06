package cr7.mentality.kitty.module.settings.render;

import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.mainmenu.popup.impl.pupue.SettingGroupModal;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;

public class CheckBoxRenderer extends SettingRenderer<CheckBox> {
    private static final float DOTS_SIZE = 11;

    private final Animation toggleAnim = new Animation(0.0F, 0.25F);
    private final Animation scrollAnim = new Animation(0.0F, 0.18F);
    private float lastX, lastY, lastW, lastH;
    private float dotsX = Float.NaN, dotsY;

    public CheckBoxRenderer(CheckBox setting) {
        super(setting);
        toggleAnim.setValue(setting.getValue() ? 1.0F : 0.0F);
    }

    @Override
    public float getHeight() {
        return 16.0F * visAnim.getValue();
    }

    @Override
    protected boolean isSettingOn() {
        return setting.getValue();
    }

    @Override
    public void render(float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        if (visAnim.getValue() <= 0.01F) return;

        this.lastX = x; this.lastY = y; this.lastW = width; this.lastH = height;
        float effectiveAlpha = alpha * visAnim.getValue();

        toggleAnim.setTarget(setting.getValue() ? 1.0F : 0.0F);
        toggleAnim.update();

        boolean grouped = setting.hasGroupChildren();

        float switchW = 16;
        float switchH = 9;
        float switchX = x + width - switchW - 6.0F;
        float switchY = y + (height - switchH) / 2.0F;

        this.dotsX = x + width - 6.0F - DOTS_SIZE;
        this.dotsY = y + (height - DOTS_SIZE) / 2.0F;

        String displayName = Localization.get(setting.getName());
        float textStartX = x + 6.0F;
        float rightEdge = grouped ? dotsX : switchX;
        float maxTextW = Math.max(0.0F, rightEdge - textStartX - (grouped ? 8.0F : 21.0F));
        float textW = Fonts.SF_MEDIUM.getWidth(displayName, 9.5F);
        float overflow = Math.max(0.0F, textW - maxTextW);

        boolean hovered = isHovered(mouseX, mouseY, x, y, width, height);
        scrollAnim.setTarget((hovered && overflow > 0.0F) ? 1.0F : 0.0F);
        scrollAnim.update();

        float scrollOffset = overflow * scrollAnim.getValue();

        Render2D.pushScissor(textStartX, y, maxTextW, height);
        Fonts.drawString(Fonts.SF_MEDIUM, displayName, textStartX - scrollOffset, y + 3.0F, 9.5F,
                ColorUtil.multiplyAlpha(setting.getValue() ? Theme.TEXT_MAIN : Theme.TEXT_MUTED, effectiveAlpha));
        Render2D.popScissor();

        if (grouped) {
            boolean dotsHovered = isHovered(mouseX, mouseY, dotsX - 2.0F, dotsY - 2.0F, DOTS_SIZE + 8.0F, DOTS_SIZE + 4.0F);
            int dotsColor = dotsHovered ? 0xFFFFFFFF : (setting.getValue() ? Theme.TEXT_MAIN : Theme.TEXT_MUTED);
            Fonts.drawIcon(IconUse.GROUP, dotsX + 5.0F, dotsY, DOTS_SIZE, ColorUtil.multiplyAlpha(dotsColor, effectiveAlpha));
        } else {
            int offColor = 0xFF1C1E26;
            int activeColor = Theme.getAccentColor();
            int currentBg = ColorUtil.lerp(offColor, activeColor, toggleAnim.getValue());

            Render2D.drawRoundedRect(switchX, switchY, switchW, switchH, switchH / 2, ColorUtil.multiplyAlpha(currentBg, effectiveAlpha));

            float knobSize = 6;
            float knobMinX = switchX + 1.5f;
            float knobMaxX = switchX + switchW - knobSize - 1.5f;
            float knobX = knobMinX + (knobMaxX - knobMinX) * toggleAnim.getValue();
            float knobY = switchY + (switchH - knobSize) / 2;

            Render2D.drawRoundedRect(knobX, knobY, knobSize, knobSize, knobSize / 2, ColorUtil.multiplyAlpha(0xFFFFFFFF, effectiveAlpha));
        }

        float nameW = Fonts.SF_MEDIUM.getWidth(displayName, 9.5f);
        renderBindIcon(Math.min(textStartX + nameW +3, rightEdge - 12), y + 3.5f, effectiveAlpha);
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (visAnim.getValue() <= 0.5f || !isHovered(mouseX, mouseY, lastX, lastY, lastW, lastH)) {return;}
        boolean hasGroup = setting.hasGroupChildren();
        boolean dotsHovered = hasGroup && !Float.isNaN(dotsX) && isHovered(mouseX, mouseY, dotsX-2, dotsY-2, DOTS_SIZE + 6, DOTS_SIZE + 4);
        if (hasGroup && (button == 1 || (button == 0 && dotsHovered))) {PanelRefractions.openModal(new SettingGroupModal(setting, (float) mouseX + 13, (float) mouseY + 5.0F));return;}
        if (button == 0) {setting.toggle();}
    }
}