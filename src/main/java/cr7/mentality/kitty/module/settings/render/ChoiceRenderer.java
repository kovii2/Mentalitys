package cr7.mentality.kitty.module.settings.render;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;

import java.util.ArrayList;
import java.util.List;


public class ChoiceRenderer extends SettingRenderer<ChoiceSetting> {

    private final Animation openAnim = new Animation(0.0F, 0.22F);
    private final List<ItemBound> itemBounds = new ArrayList<>();

    private float lastBoxX, lastBoxY, lastBoxW, lastBoxH;
    private static final float BASE_ROW_HEIGHT = 18.0F;
    private static final float ITEM_ROW_HEIGHT = 14.0F;

    private record ItemBound(Choice choice, float x, float y, float w, float h) {}

    public ChoiceRenderer(ChoiceSetting setting) {
        super(setting);
    }

    @Override
    public float getHeight() {
        int otherCount = Math.max(0, setting.getChoices().size() - 1);
        float dropH = (otherCount * ITEM_ROW_HEIGHT + 3.0F) * openAnim.getValue();
        return (BASE_ROW_HEIGHT + dropH) * visAnim.getValue();
    }

    @Override
    public void render(float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        if (visAnim.getValue() <= 0.01F) return;

        openAnim.setTarget(setting.isOpened() ? 1.0F : 0.0F);
        openAnim.update();

        float effectiveAlpha = alpha * visAnim.getValue();
        float openProgress = openAnim.getValue();

        String settingName = Localization.get(setting.getName());
        float maxNameWidth = width * 0.36F;
        String trimmedSettingName = Fonts.SF_MEDIUM.trimToWidth(settingName, maxNameWidth, 8.5F);
        Fonts.drawString(Fonts.SF_MEDIUM, trimmedSettingName, x + 6.0F, y + 5.0F, 8.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, effectiveAlpha));
        float nameW = Fonts.SF_MEDIUM.getWidth(trimmedSettingName, 8.5F);
        renderBindIcon(Math.min(x + 6.0F + nameW + 3.0F, x + (width * 0.5F) - 10.0F), y + 4.5F, effectiveAlpha);

        float boxW = Math.max(52.0F, width * 0.48F);
        float boxX = x + width - boxW - 6.0F;
        float boxY = y + 2.0F;
        float boxH = 14.5F;

        this.lastBoxX = boxX;
        this.lastBoxY = boxY;
        this.lastBoxW = boxW;
        this.lastBoxH = boxH;

        int otherCount = Math.max(0, setting.getChoices().size() - 1);
        float expandedExtraH = (otherCount * ITEM_ROW_HEIGHT + 2.0F) * openProgress;
        float totalContainerH = boxH + expandedExtraH;

        boolean boxHovered = mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH;

        int containerBg = boxHovered || setting.isOpened() ? 0x481E2130 : 0x30181A26;
        Render2D.drawRoundedRect(boxX, boxY, boxW, totalContainerH, 3.0F, ColorUtil.multiplyAlpha(containerBg, effectiveAlpha));

        String currentChoiceName = setting.getValue() != null ? setting.getValue().getName() : "None";
        String currentDisplay = Localization.get(currentChoiceName);

        float iconSize = 7.5F;
        float iconAreaW = 12.0F;
        float textAvailableW = boxW - iconAreaW - 6.0F;
        float textFullW = Fonts.SF_MEDIUM.getWidth(currentDisplay, 8.0F);

        float textShift = 0.0F;
        if (boxHovered && textFullW > textAvailableW) {
            float overflow = textFullW - textAvailableW;
            long time = System.currentTimeMillis() % 2800L;
            float progress = (float) time / 2800.0F;
            float pingPong = (float) (Math.sin(progress * Math.PI * 2.0 - Math.PI / 2.0) * 0.5 + 0.5);
            textShift = pingPong * overflow;
        }

        Render2D.pushScissor(boxX + 4.0F, boxY, textAvailableW, boxH);
        Fonts.drawString(Fonts.SF_MEDIUM, currentDisplay, boxX + 4.0F - textShift, boxY + 3.5F, 8.0F, ColorUtil.multiplyAlpha(ColorUtil.WHITE, effectiveAlpha));
        Render2D.popScissor();

        float iconX = boxX + boxW - 10.5F;
        float iconY = boxY + 3.8F;
        IconUse arrowIcon = setting.isOpened() ? IconUse.UP : IconUse.DOWN;
        int arrowColor = setting.isOpened() ? Theme.getAccentColor() : Theme.TEXT_MUTED;
        Fonts.drawIcon(arrowIcon, iconX, iconY, iconSize, ColorUtil.multiplyAlpha(arrowColor, effectiveAlpha));

        itemBounds.clear();
        if (openProgress > 0.02F) {
            float dropStartY = boxY + boxH;
            Render2D.pushScissor(boxX, dropStartY, boxW, expandedExtraH);

            Render2D.drawRect(boxX + 3.0F, dropStartY, boxW - 6.0F, 0.6F, ColorUtil.multiplyAlpha(0x28FFFFFF, effectiveAlpha));

            List<Choice> otherChoices = setting.getChoices().stream()
                    .filter(c -> c != setting.getValue())
                    .toList();

            float curItemY = dropStartY + 2.0F;

            for (Choice choice : otherChoices) {
                boolean itemHover = mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= curItemY && mouseY <= curItemY + ITEM_ROW_HEIGHT;

                if (itemHover) {
                    Render2D.drawRoundedRect(boxX + 2.0F, curItemY, boxW - 4.0F, ITEM_ROW_HEIGHT, 2.0F,
                            ColorUtil.multiplyAlpha(Theme.getAccentColor(), effectiveAlpha * 0.25F));
                }

                String otherDisplay = Localization.get(choice.getName());
                float otherTextW = Fonts.SF_MEDIUM.getWidth(otherDisplay, 8.0F);

                float otherShift = 0.0F;
                float otherAvailW = boxW - 8.0F;
                if (itemHover && otherTextW > otherAvailW) {
                    float overflow = otherTextW - otherAvailW;
                    long time = System.currentTimeMillis() % 2800L;
                    float progress = (float) time / 2800.0F;
                    float pingPong = (float) (Math.sin(progress * Math.PI * 2.0 - Math.PI / 2.0) * 0.5 + 0.5);
                    otherShift = pingPong * overflow;
                }

                Render2D.pushScissor(boxX + 4.0F, curItemY, otherAvailW, ITEM_ROW_HEIGHT);
                int textCol = itemHover ? ColorUtil.WHITE : Theme.TEXT_MUTED;
                Fonts.drawString(Fonts.SF_MEDIUM, otherDisplay, boxX + 4.0F - otherShift, curItemY + 3.0F, 8.0F, ColorUtil.multiplyAlpha(textCol, effectiveAlpha));
                Render2D.popScissor();

                itemBounds.add(new ItemBound(choice, boxX, curItemY, boxW, ITEM_ROW_HEIGHT));
                curItemY += ITEM_ROW_HEIGHT;
            }

            Render2D.popScissor();
        }

    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || visAnim.getValue() <= 0.5F) return;

        if (isHovered(mouseX, mouseY, lastBoxX, lastBoxY, lastBoxW, lastBoxH)) {
            setting.setOpened(!setting.isOpened());
            return;
        }

        if (setting.isOpened() && openAnim.getValue() > 0.4F) {
            for (ItemBound b : itemBounds) {
                if (isHovered(mouseX, mouseY, b.x(), b.y(), b.w(), b.h())) {
                    setting.select(b.choice());
                    setting.setOpened(false);
                    return;
                }
            }
            setting.setOpened(false);
        }
    }
}