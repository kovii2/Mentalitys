package cr7.mentality.kitty.display.mainmenu.popup.impl.module;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.display.mainmenu.UiChrome;
import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import cr7.mentality.kitty.module.impl.utility.autobuy.AutoBuyManager;
import org.lwjgl.glfw.GLFW;

public class ParserSettingsModal extends AbstractModal {
    private final float x, y, width = 160, height = 75;

    public ParserSettingsModal(float x, float y) {
        super(0.0F);
        this.x = x;
        this.y = y;
    }

    @Override
    public void render(int mouseX, int mouseY, float sw, float sh, float alpha) {
        if (tick(alpha) <= 0.01F) return;
        UiChrome.card(x, y, width, height, alpha);

        Fonts.drawString(Fonts.SF_MEDIUM, "Настройки авто-парсера", x + 10, y + 8, 9.0f, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

        Fonts.drawString(Fonts.SF_MEDIUM, "Процент скидки: " + (int) AutoBuyManager.INSTANCE.parserDiscountPercent + "%", x + 10, y + 27, 8.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        UiChrome.slider(x + 10, y + 42, width - 20, AutoBuyManager.INSTANCE.parserDiscountPercent / 90.0f, alpha);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + height) {
            close();
            return false;
        }
        if (mouseY >= y + 38 && mouseY <= y + 48) {
            float p = (float) ((mouseX - (x + 10)) / (width - 20));
            AutoBuyManager.INSTANCE.parserDiscountPercent = Math.round(Math.max(5, Math.min(90, p * 90.0f)));
            return true;
        }
        return true;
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
