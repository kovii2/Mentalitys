package cr7.mentality.kitty.display.mainmenu.popup.impl.module;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.math.MathUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.display.mainmenu.UiChrome;
import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import cr7.mentality.kitty.module.impl.utility.autobuy.AutoBuyManager;
import org.lwjgl.glfw.GLFW;

public class AutoBuySettingsModal extends AbstractModal {
    private final float x, y, width = 170, height = 110;

    private int draggingSlider = -1;
    private final Animation animDelay = new Animation(0.0f, 0.25f);
    private final Animation animRand = new Animation(0.0f, 0.25f);
    private final Animation animCut = new Animation(0.0f, 0.25f);

    public AutoBuySettingsModal(float x, float y) {
        super(0.0F);
        this.x = x;
        this.y = y;
    }

    @Override
    public void render(int mouseX, int mouseY, float sw, float sh, float alpha) {
        if (tick(alpha) <= 0.01F) return;
        UiChrome.card(x, y, width, height, alpha);

        Fonts.drawString(Fonts.SF_MEDIUM, "Настройки скупки", x + 10, y + 8, 9.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

        float bw = width - 20;

        if (draggingSlider == 0) {
            float p = MathUtil.clamp01((float) (mouseX - (x + 10)) / bw);
            AutoBuyManager.INSTANCE.refreshDelay = 100 + (long) (p * 2900);
        } else if (draggingSlider == 1) {
            float p = MathUtil.clamp01((float) (mouseX - (x + 10)) / bw);
            AutoBuyManager.INSTANCE.refreshRandom = (long) (p * 1000);
        } else if (draggingSlider == 2) {
            float p = MathUtil.clamp01((float) (mouseX - (x + 10)) / bw);
            AutoBuyManager.INSTANCE.undercutPrice = (long) (p * 500);
        }

        Fonts.drawString(Fonts.SF_MEDIUM, "Задержка: " + AutoBuyManager.INSTANCE.refreshDelay + "мс", x + 10, y + 26, 8.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        animDelay.setTarget(MathUtil.clamp01((AutoBuyManager.INSTANCE.refreshDelay - 100) / 2900f));
        animDelay.update();
        UiChrome.slider(x + 10, y + 38, bw, animDelay.getValue(), alpha);

        Fonts.drawString(Fonts.SF_MEDIUM, "Рандомизация: " + AutoBuyManager.INSTANCE.refreshRandom + "мс", x + 10, y + 48, 8.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        animRand.setTarget(MathUtil.clamp01(AutoBuyManager.INSTANCE.refreshRandom / 1000f));
        animRand.update();
        UiChrome.slider(x + 10, y + 60, bw, animRand.getValue(), alpha);

        Fonts.drawString(Fonts.SF_MEDIUM, "Снижение цены: " + AutoBuyManager.INSTANCE.undercutPrice + "$", x + 10, y + 70, 8.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        animCut.setTarget(MathUtil.clamp01(AutoBuyManager.INSTANCE.undercutPrice / 500f));
        animCut.update();
        UiChrome.slider(x + 10, y + 82, bw, animCut.getValue(), alpha);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + height) {
            close();
            return false;
        }
        if (mouseY >= y + 35 && mouseY <= y + 44) {
            draggingSlider = 0;
            return true;
        }
        if (mouseY >= y + 57 && mouseY <= y + 66) {
            draggingSlider = 1;
            return true;
        }
        if (mouseY >= y + 79 && mouseY <= y + 88) {
            draggingSlider = 2;
            return true;
        }
        return true;
    }

    @Override
    public void mouseReleased(double mx, double my, int b) {
        draggingSlider = -1;
    }

    @Override
    public boolean keyPressed(int key, int sc, int m) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return false;
    }
}
