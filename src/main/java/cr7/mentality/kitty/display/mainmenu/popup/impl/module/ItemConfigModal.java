package cr7.mentality.kitty.display.mainmenu.popup.impl.module;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.kitty.display.mainmenu.UiChrome;
import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import cr7.mentality.kitty.module.impl.utility.autobuy.AutoBuyItem;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.glfw.GLFW;

public class ItemConfigModal extends AbstractModal {
    private final AutoBuyItem item;
    private final float x, y, width = 170;
    private final float height;
    private String priceInput;
    private boolean typingPrice = false;
    private boolean draggingDurability = false;

    private float animatedDurabilityProgress = -1.0f;

    public ItemConfigModal(AutoBuyItem item, float x, float y) {
        super(0.0F);
        this.item = item;
        this.x = x;
        this.y = y;
        this.priceInput = String.valueOf(item.getCustomMaxPrice());
        this.height = item.hasDurability() ? 114 : 76;
    }

    @Override
    public void render(int mouseX, int mouseY, float sw, float sh, float alpha) {
        if (tick(alpha) <= 0.01F) return;
        UiChrome.card(x, y, width, height, alpha);

        Fonts.drawString(Fonts.SF_MEDIUM, item.getName(), x + 10, y + 8, 9.0f, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

        Render2DUtil.flush();
        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor != null && item.getIconStack() != null) {
            extractor.item(item.getIconStack(), (int) (x + width - 26), (int) (y + 5));
        }

        Fonts.drawString(Fonts.SF_MEDIUM, "Макс. цена покупки:", x + 10, y + 24, 8.0f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        Render2D.drawRoundedRect(x + 10, y + 35, width - 20, 14, 2.5f, ColorUtil.multiplyAlpha(0xFF1E202B, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, priceInput + (typingPrice ? "|" : "$"), x + 14, y + 38.5f, 8.0f, ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));

        Render2D.drawRoundedRect(x + 10, y + 55, 10, 10, 2.0f, ColorUtil.multiplyAlpha(item.isUseParserDiscount() ? Theme.getAccentColor() : 0xFF222430, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, "Авто-парсить", x + 24, y + 56.5f, 8.0f, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

        if (item.hasDurability()) {
            Fonts.drawString(Fonts.SF_MEDIUM, "Мин. прочность: " + item.getMinDurabilityPercent() + "%", x + 10, y + 72, 8.0f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));

            float targetProgress = item.getMinDurabilityPercent() / 100.0f;
            if (animatedDurabilityProgress < 0) {
                animatedDurabilityProgress = targetProgress;
            } else {
                animatedDurabilityProgress += (targetProgress - animatedDurabilityProgress) * 0.25f;
            }

            UiChrome.slider(x + 10, y + 85, width - 20, animatedDurabilityProgress, alpha);

            if (draggingDurability) {
                float p = (float) ((mouseX - (x + 10)) / (width - 20));
                item.setMinDurabilityPercent(Math.round(Math.max(0, Math.min(100, p * 100.0f))));
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + height) {
            saveAndClose();
            return true;
        }

        if (mouseX >= x + 10 && mouseX <= x + width - 10 && mouseY >= y + 35 && mouseY <= y + 49) {
            typingPrice = true;
            return true;
        } else {
            typingPrice = false;
        }

        if (mouseX >= x + 10 && mouseX <= x + width - 10 && mouseY >= y + 54 && mouseY <= y + 66) {
            item.setUseParserDiscount(!item.isUseParserDiscount());
            return true;
        }

        if (item.hasDurability() && mouseY >= y + 80 && mouseY <= y + 94 && mouseX >= x + 10 && mouseX <= x + width - 10) {
            draggingDurability = true;
            float p = (float) ((mouseX - (x + 10)) / (width - 20));
            item.setMinDurabilityPercent(Math.round(Math.max(0, Math.min(100, p * 100.0f))));
            return true;
        }

        return true;
    }

    private void saveAndClose() {
        try {
            long p = Long.parseLong(priceInput.replaceAll("[^0-9]", ""));
            item.setCustomMaxPrice(Math.max(1, p));
        } catch (Exception ignored) {}
        finished = true;
    }

    @Override
    public void mouseReleased(double mx, double my, int b) {
        draggingDurability = false;
    }

    @Override
    public boolean keyPressed(int key, int sc, int m) {
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
            saveAndClose();
            return true;
        }
        if (typingPrice && key == GLFW.GLFW_KEY_BACKSPACE && !priceInput.isEmpty()) {
            priceInput = priceInput.substring(0, priceInput.length() - 1);
            return true;
        }
        return false;
    }

    @Override
    public void charTyped(int codePoint) {
        if (typingPrice && Character.isDigit(codePoint) && priceInput.length() < 9) {
            priceInput += (char) codePoint;
        }
    }

    @Override public boolean isTyping() { return typingPrice; }
}
