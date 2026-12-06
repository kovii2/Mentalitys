package cr7.mentality.kitty.module.settings.render;

import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.MultiEnumSetting;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;

import java.util.HashMap;
import java.util.Map;

public class MultiEnumRenderer<E extends Enum<E>> extends SettingRenderer<MultiEnumSetting<E>> {
    private final Map<E, float[]> chipBounds = new HashMap<>();
    private float calculatedHeight = 26.0F;
    private float lastRenderWidth = 115.0F;

    public MultiEnumRenderer(MultiEnumSetting<E> setting) {
        super(setting);
        this.calculatedHeight = calculateRequiredHeight(this.lastRenderWidth);
    }

    private String getDisplayName(E mode) {
        String raw = (mode instanceof EnumChoice choice) ? choice.getRenderName() : mode.name();
        return Localization.get(raw);
    }

    private float calculateRequiredHeight(float width) {
        float startX = 6.0F;
        float curX = startX;
        float curY = 12.5F;
        float chipH = 12.0F;
        float gap = 2.5F;
        float maxRowW = Math.max(20.0F, width - 12.0F);

        float fontSize = 8.5F;
        float padX = 4.5F;

        for (E mode : setting.getModes()) {
            String displayMode = getDisplayName(mode);
            float textW = Fonts.SF_MEDIUM.getWidth(displayMode, fontSize);
            float chipW = textW + (padX * 2.0F);

            if (curX + chipW > startX + maxRowW && curX > startX) {
                curX = startX;
                curY += chipH + gap;
            }
            curX += chipW + gap;
        }

        return curY + chipH + 3.0F;
    }

    @Override
    public float getHeight() {
        return this.calculatedHeight * visAnim.getValue();
    }

    @Override
    public void render(float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        if (visAnim.getValue() <= 0.01F) return;

        this.lastRenderWidth = width;
        float effectiveAlpha = alpha * visAnim.getValue();

        String displayName = Localization.get(setting.getName());
        Fonts.drawString(Fonts.SF_MEDIUM, displayName, x + 6.0F, y + 1.5F, 9.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, effectiveAlpha));
        float nameW = Fonts.SF_MEDIUM.getWidth(displayName, 9.5F);
        renderBindIcon(Math.min(x + 6.0F + nameW + 3.0F, x + width - 12.0F), y + 2.0F, effectiveAlpha);
        chipBounds.clear();
        float startX = x + 6.0F;
        float curX = startX;
        float curY = y + 12.5F;
        float chipH = 12.0F;
        float gap = 2.5F;
        float maxRowW = Math.max(20.0F, width - 12.0F);

        float fontSize = 8.5F;
        float padX = 4.5F;

        for (E mode : setting.getModes()) {
            boolean active = setting.isEnabled(mode);
            String displayMode = getDisplayName(mode);

            float textW = Fonts.SF_MEDIUM.getWidth(displayMode, fontSize);
            float chipW = textW + (padX * 2.0F);

            if (curX + chipW > startX + maxRowW && curX > startX) {
                curX = startX;
                curY += chipH + gap;
            }

            chipBounds.put(mode, new float[]{curX, curY, chipW, chipH});

            int bg = active ? Theme.getAccentColor() : 0x351C1F2E;
            int textCol = active ? 0xFFFFFFFF : Theme.TEXT_MUTED;

            Render2D.drawRoundedRect(curX, curY, chipW, chipH, 2.5F, ColorUtil.multiplyAlpha(bg, effectiveAlpha));
            Fonts.drawString(Fonts.SF_MEDIUM, displayMode, curX + padX, curY + 2.0F, fontSize, ColorUtil.multiplyAlpha(textCol, effectiveAlpha));

            curX += chipW + gap;
        }

        this.calculatedHeight = (curY - y) + chipH + 3.0F;
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && visAnim.getValue() > 0.5F) {
            for (Map.Entry<E, float[]> entry : chipBounds.entrySet()) {
                float[] b = entry.getValue();
                if (isHovered(mouseX, mouseY, b[0], b[1], b[2], b[3])) {
                    setting.toggle(entry.getKey());
                    break;
                }
            }
        }
    }
}