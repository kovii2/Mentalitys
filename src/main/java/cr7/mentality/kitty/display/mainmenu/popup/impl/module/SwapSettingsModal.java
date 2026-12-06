package cr7.mentality.kitty.display.mainmenu.popup.impl.module;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.player.SwapManager;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.UiChrome;
import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import org.lwjgl.glfw.GLFW;

public final class SwapSettingsModal extends AbstractModal {
    private static final float WINDOW_W = 185.0F;
    private static final float WINDOW_H = 68.0F;
    private static final float CLOSE_SIZE = 13.0F;
    private static final float ROW_Y = 30.0F;
    private static final float ROW_H = 26.0F;
    private static final float SWITCH_W = 96.0F;
    private static final float SWITCH_H = 18.0F;

    private final String[] modes = {"Grim", "Ground"};
    private final Animation selectorAnim = new Animation(0.0F, 0.24F);

    public SwapSettingsModal() {
        super();
        float initialTarget = SwapManager.INSTANCE.isGroundMode() ? 1.0F : 0.0F;
        this.selectorAnim.setValue(initialTarget);
    }

    private static float windowX(float screenWidth) {
        return (screenWidth - WINDOW_W) / 2.0F;
    }

    private static float windowY(float screenHeight, float progress) {
        return (screenHeight - WINDOW_H) / 2.0F + (1.0F - progress) * 10.0F;
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float progress = update();
        float totalAlpha = alpha * progress;
        if (totalAlpha <= 0.01F) return;

        float windowX = windowX(screenWidth);
        float windowY = windowY(screenHeight, progress);

        int accent = Theme.getAccentColor();
        UiChrome.window(windowX, windowY, WINDOW_W, WINDOW_H, 7.0F, 12.0F, totalAlpha, 0.05F);
        Fonts.drawIcon(IconUse.GEAR, windowX + 10.0F, windowY + 10.5F, 8.5F, ColorUtil.multiplyAlpha(accent, totalAlpha));
        Fonts.drawString(Fonts.SF_MEDIUM, "Настройки свапов", windowX + 22.0F, windowY + 10.0F, 9.0F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, totalAlpha));
        UiChrome.closeButton(windowX + WINDOW_W - CLOSE_SIZE - 8.0F, windowY + 8.0F, CLOSE_SIZE, mouseX, mouseY, totalAlpha);

        float rowX = windowX + 10.0F;
        float rowY = windowY + ROW_Y;
        float rowW = WINDOW_W - 20.0F;
        Render2D.drawRoundedRect(rowX, rowY, rowW, ROW_H, 4.5F, ColorUtil.multiplyAlpha(0xFF13151F, totalAlpha));
        Fonts.drawString(Fonts.SF_MEDIUM, "Свапы", rowX + 8.0F, rowY + 8.5F, 8.5F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, totalAlpha));

        float switchX = rowX + rowW - SWITCH_W - 4.0F;
        float switchY = rowY + 4.0F;
        float optW = (SWITCH_W - 4.0F) / 2.0F;

        Render2D.drawRoundedRect(switchX, switchY, SWITCH_W, SWITCH_H, 3.5F, ColorUtil.multiplyAlpha(0xFF0D0F17, totalAlpha));

        boolean isGround = SwapManager.INSTANCE.isGroundMode();
        selectorAnim.setTarget(isGround ? 1.0F : 0.0F);
        selectorAnim.update();

        float pillX = switchX + 2.0F + selectorAnim.getValue() * optW;
        Render2D.drawRoundedRect(pillX, switchY + 2.0F, optW, SWITCH_H - 4.0F, 2.5F, ColorUtil.multiplyAlpha(accent, totalAlpha));

        for (int i = 0; i < modes.length; i++) {
            boolean selected = (i == 0 && !isGround) || (i == 1 && isGround);
            float centerOptX = switchX + 2.0F + (i * optW) + (optW / 2.0F);
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, modes[i], centerOptX, switchY + 4.5F, 8.0F,
                    ColorUtil.multiplyAlpha(selected ? ColorUtil.WHITE : Theme.TEXT_MUTED, totalAlpha));
        }

        Render2DUtil.flush();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return true;

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();
        float windowX = windowX(screenW);
        float windowY = windowY(screenH, progress());

        if (mouseX < windowX || mouseX > windowX + WINDOW_W || mouseY < windowY || mouseY > windowY + WINDOW_H) {
            close();
            return true;
        }

        if (UiChrome.closeHit(windowX + WINDOW_W - CLOSE_SIZE - 8.0F, windowY + 8.0F, CLOSE_SIZE, (int) mouseX, (int) mouseY)) {
            close();
            return true;
        }

        float rowX = windowX + 10.0F;
        float rowY = windowY + ROW_Y;
        float rowW = WINDOW_W - 20.0F;
        float switchX = rowX + rowW - SWITCH_W - 4.0F;
        float switchY = rowY + 4.0F;
        float optW = (SWITCH_W - 4.0F) / 2.0F;

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && mouseY >= switchY && mouseY <= switchY + SWITCH_H) {
            if (mouseX >= switchX && mouseX <= switchX + 2.0F + optW) {
                SwapManager.INSTANCE.setMode("Grim");
                return true;
            }
            if (mouseX > switchX + 2.0F + optW && mouseX <= switchX + SWITCH_W) {
                SwapManager.INSTANCE.setMode("Ground");
                return true;
            }
        }

        return true;
    }
}
