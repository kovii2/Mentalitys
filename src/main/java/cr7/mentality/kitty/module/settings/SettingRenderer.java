package cr7.mentality.kitty.module.settings;

import lombok.Getter;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.mainmenu.popup.impl.pupue.SettingBindModal;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiEnumSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;


@Getter
public abstract class SettingRenderer<T extends Setting<?>> {
    protected final T setting;
    protected final Animation visAnim = new Animation(1.0F, 0.25F);

    public SettingRenderer(T setting) {
        this.setting = setting;
        this.visAnim.setValue(setting.isVisible() ? 1.0F : 0.0F);
    }

    private static final float ICON_SIZE = 8.0F;

    private float iconX = Float.NaN;
    private float iconY;
    private boolean bindIconVisible = true;

    public void updateVisibility() {
        visAnim.setTarget(setting.isVisible() ? 1.0F : 0.0F);
        visAnim.update();
    }

    public abstract void render(float x, float y, float width, float height, int mouseX, int mouseY, float alpha);
    public abstract void mouseClicked(double mouseX, double mouseY, int button);
    public void mouseReleased(double mouseX, double mouseY, int button) {}

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaY) {
        return false;
    }

    public void keyPressed(int keyCode, int scanCode, int modifiers) {}
    public void charTyped(int codePoint) {}

    public abstract float getHeight();

    public boolean isBindable() {
        return setting instanceof CheckBox
                || setting instanceof ModeSetting
                || setting instanceof EnumSetting<?>
                || setting instanceof MultiModeSetting
                || setting instanceof MultiEnumSetting<?>
                || setting instanceof ChoiceSetting;
    }

    public void setBindIconVisible(boolean visible) {
        this.bindIconVisible = visible;
    }

    public boolean isBindIconVisible() {
        return bindIconVisible;
    }

    protected boolean isSettingOn() {
        return true;
    }

    public void renderBindIcon(float x, float y, float alpha) {
        if (!bindIconVisible || !isSettingOn() || !isBindable() || setting.getBind().isEmpty()) {
            this.iconX = Float.NaN;
            return;
        }

        Fonts.drawIcon(IconUse.KEYBIND, x, y, ICON_SIZE, ColorUtil.multiplyAlpha(Theme.getAccentColor(), alpha));

        this.iconX = x;
        this.iconY = y;
    }

    public boolean clickBindControls(double mouseX, double mouseY, int button) {
        if (Float.isNaN(iconX)) return false;
        if (!isHovered(mouseX, mouseY, iconX, iconY, ICON_SIZE, ICON_SIZE)) return false;

        openBindEditor(mouseX, mouseY);
        return true;
    }

    public void openBindEditor(double mouseX, double mouseY) {
        PanelRefractions.openModal(new SettingBindModal(setting, (float) mouseX + 12.0F, (float) mouseY + 12.0F, -1));
    }

    public void openBindEditor(double mouseX, double mouseY, int index) {
        PanelRefractions.openModal(new SettingBindModal(setting, (float) mouseX + 12.0F, (float) mouseY + 12.0F, index));
    }

    protected boolean isHovered(double mouseX, double mouseY, float x, float y, float width, float height) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }
}
