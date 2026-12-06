package cr7.mentality.kitty.module.settings.render;

import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.module.impl.render.Interface;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.UiSetting;
import net.minecraft.util.Mth;

import java.util.List;


public class UiSettingRenderer extends SettingRenderer<UiSetting> {

    private static final float TITLE_H = 14.0F;
    private static final float DIVIDER_H = 8.0F;
    private static final float ROW_H = 14.0F;
    private static final float COL_GAP = 8.0F;
    private static final float TWO_COLUMN_WIDTH = 260.0F;
    private static final float CHECKBOX = 10.0F;

    private float lastX, lastY, lastW;

    public UiSettingRenderer(UiSetting setting) {
        super(setting);
    }

    private static List<HudElement> elements() {
        return HudManager.getInstance().getElements();
    }

    private static int rowsFor(int columns) {
        int count = elements().size();
        return Math.max(1, (count + columns - 1) / columns);
    }

    private static int columnsForWidth(float width) {
        return width >= TWO_COLUMN_WIDTH ? 2 : 1;
    }

    private static float headerFor(float width) {
        return columnsForWidth(width) == 2 ? TITLE_H : DIVIDER_H;
    }

    @Override
    public float getHeight() {
        int rows = rowsFor(columnsForWidth(lastW));
        return (headerFor(lastW) + rows * ROW_H + 2.0F) * visAnim.getValue();
    }

    @Override
    public void render(float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        if (visAnim.getValue() <= 0.01F) return;

        this.lastX = x;
        this.lastY = y;
        this.lastW = width;

        float eff = alpha * visAnim.getValue();
        List<HudElement> elements = elements();
        int cols = columnsForWidth(width);
        int rows = rowsFor(cols);
        float headerH = headerFor(width);
        float colW = (width - COL_GAP * (cols - 1)) / cols;

        if (cols == 2) {
            Fonts.drawString(Fonts.SF_MEDIUM, Localization.get("HUD Elements"), x + 2.0F, y + 1.5F, 8.5F,
                    ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, eff * 0.9F));
            Render2D.drawRect(x + 2.0F, y + headerH - 2.0F, width - 4.0F, 0.5F,
                    ColorUtil.multiplyAlpha(0x18FFFFFF, eff));
        } else {
            Render2D.drawRect(x + 2.0F, y + 2.5F, width - 4.0F, 0.5F, ColorUtil.multiplyAlpha(0x18FFFFFF, eff));
        }

        for (int i = 0; i < elements.size(); i++) {
            HudElement element = elements.get(i);
            int col = i / rows;
            int row = i % rows;
            float rowX = x + col * (colW + COL_GAP);
            float rowY = y + headerH + row * ROW_H;

            boolean hovered = mouseX >= rowX && mouseX <= rowX + colW
                    && mouseY >= rowY && mouseY <= rowY + ROW_H - 1.0F;
            boolean on = isOn(element);

            if (hovered) {
                Render2D.drawRoundedRect(rowX, rowY, colW, ROW_H - 1.0F, 3.0F,
                        ColorUtil.multiplyAlpha(0x14FFFFFF, eff));
            }

            Fonts.drawString(Fonts.SF_MEDIUM, Localization.get(element.getName()), rowX + 3.0F, rowY + 3.0F, 8.0F,
                    ColorUtil.multiplyAlpha(on ? Theme.TEXT_MAIN : Theme.TEXT_MUTED, eff));

            float boxX = rowX + colW - CHECKBOX - 2.0F;
            float boxY = rowY + (ROW_H - 1.0F - CHECKBOX) / 2.0F;
            int boxBg = on ? ColorUtil.lerp(0x33101420, Theme.getAccentColor(), 0.35F) : 0x1AFFFFFF;

            Render2D.drawRoundedRect(boxX, boxY, CHECKBOX, CHECKBOX, 2.5F, ColorUtil.multiplyAlpha(boxBg, eff));
            if (on) {
                Fonts.drawIcon(IconUse.CHECK, boxX + 2.5f, boxY + 2F, 5.5f,
                        ColorUtil.multiplyAlpha(Theme.getAccentColor(), eff));
            }
        }
    }

    private int indexAt(double mouseX, double mouseY) {
        List<HudElement> elements = elements();
        if (elements.isEmpty() || lastW <= 0.0F) return -1;
        if (mouseX < lastX || mouseX > lastX + lastW) return -1;

        int cols = columnsForWidth(lastW);
        int rows = rowsFor(cols);
        float headerH = headerFor(lastW);
        if (mouseY < lastY + headerH) return -1;

        float colW = (lastW - COL_GAP * (cols - 1)) / cols;
        double localX = mouseX - lastX;
        int col = 0;
        if (cols > 1) {
            col = Mth.clamp((int) (localX / (colW + COL_GAP)), 0, cols - 1);
            if (localX - col * (colW + COL_GAP) > colW) return -1;
        }
        int row = Mth.clamp((int) ((mouseY - (lastY + headerH)) / ROW_H), 0, rows - 1);
        return Mth.clamp(col * rows + row, 0, elements.size() - 1);
    }

    @Override
    public boolean isBindable() {
        return false;
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || visAnim.getValue() <= 0.5F) return;
        int index = indexAt(mouseX, mouseY);
        if (index < 0) return;
        toggle(elements().get(index));
    }

    private void toggle(HudElement element) {
        Interface ui = interfaceModule();
        if (ui != null) ui.toggleElement(element);
        else setting.toggle(element.getName());
    }

    private boolean isOn(HudElement element) {
        Interface ui = interfaceModule();
        return ui != null ? ui.isElementEnabled(element) : setting.isEnabled(element.getName());
    }

    private static Interface interfaceModule() {
        if (Client.INSTANCE == null || Client.INSTANCE.moduleManager == null) return null;
        return Client.INSTANCE.moduleManager.anInterface;
    }
}
