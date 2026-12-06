package cr7.mentality.kitty.display.mainmenu.panels;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.math.MathUtil;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.mainmenu.popup.impl.module.AutoBuySettingsModal;
import cr7.mentality.kitty.display.mainmenu.popup.impl.module.ItemConfigModal;
import cr7.mentality.kitty.display.mainmenu.popup.impl.module.ParserSettingsModal;
import cr7.mentality.kitty.module.impl.utility.AutoBuy;
import cr7.mentality.kitty.module.impl.utility.autobuy.AutoBuyItem;
import cr7.mentality.kitty.module.impl.utility.autobuy.AutoBuyManager;
import cr7.mentality.kitty.module.impl.utility.autobuy.BuyHistoryRecord;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.glfw.GLFW;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

public class AutoBuyTabRenderer {
    public enum SubTab { ITEMS, SETTINGS, HISTORY }
    private static SubTab currentSubTab = SubTab.ITEMS;
    private static AutoBuyItem.OriginCategory selectedCategory = null;
    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("HH:mm:ss");

    private static float scrollOffset = 0.0f;
    private static float targetScroll = 0.0f;
    private static float maxScroll = 0.0f;

    private static boolean draggingMinPriceGlobal = false;
    private static final Animation sliderAnim = new Animation(0.0f, 0.25f);

    public static void render(float startX, float startY, float totalWidth, float totalHeight, int mouseX, int mouseY, float alpha) {
        scrollOffset += (targetScroll - scrollOffset) * 0.25f;
        if (Math.abs(targetScroll - scrollOffset) < 0.1f) scrollOffset = targetScroll;

        float curY = startY;
        float topBarH = 20.0f;
        float boxW = (totalWidth - 8.0f) / 2.0f;

        boolean parserActive = AutoBuyManager.INSTANCE.autoParserEnabled;
        Render2D.drawRoundedRect(startX, curY, boxW, topBarH, 3.5f, ColorUtil.multiplyAlpha(parserActive ? 0x30192438 : 0x20141620, alpha));
        Render2D.drawRoundedRect(startX + 6, curY + 5.5f, 10, 10, 2.0f, ColorUtil.multiplyAlpha(parserActive ? Theme.getAccentColor() : 0xFF222430, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, "Включить авто парсер", startX + 20, curY + 6.0f, 8.5f, ColorUtil.multiplyAlpha(parserActive ? Theme.TEXT_MAIN : Theme.TEXT_MUTED, alpha));
        Fonts.drawIcon(IconUse.GEAR, startX + boxW - 14, curY + 6.0f, 8.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));

        float buyX = startX + boxW + 8.0f;
        boolean buyActive = AutoBuyManager.INSTANCE.autoBuyStarted;
        Render2D.drawRoundedRect(buyX, curY, boxW, topBarH, 3.5f, ColorUtil.multiplyAlpha(buyActive ? 0x30192438 : 0x20141620, alpha));
        Render2D.drawRoundedRect(buyX + 6, curY + 5.5f, 10, 10, 2.0f, ColorUtil.multiplyAlpha(buyActive ? Theme.getAccentColor() : 0xFF222430, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, "Начать авто бай", buyX + 20, curY + 6.0f, 8.5f, ColorUtil.multiplyAlpha(buyActive ? Theme.TEXT_MAIN : Theme.TEXT_MUTED, alpha));
        Fonts.drawIcon(IconUse.GEAR, buyX + boxW - 14, curY + 6.0f, 8.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));

        curY += topBarH + 7.0f;

        float tabW = 65.0f;
        float tabH = 15.0f;
        SubTab[] tabs = SubTab.values();
        String[] tabNames = {"Предметы", "Настройки", "История"};

        for (int i = 0; i < tabs.length; i++) {
            float tx = startX + (i * (tabW + 5.0f));
            boolean sel = currentSubTab == tabs[i];
            Render2D.drawRoundedRect(tx, curY, tabW, tabH, 3.0f, ColorUtil.multiplyAlpha(sel ? Theme.getAccentColor() : 0x35161822, alpha));
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, tabNames[i], tx + (tabW / 2.0f), curY + 3.5f, 8.0f, ColorUtil.multiplyAlpha(sel ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
        }

        curY += tabH + 7.0f;
        float contentH = totalHeight - (curY - startY);

        Render2D.pushScissor(startX, curY, totalWidth, contentH);
        switch (currentSubTab) {
            case ITEMS -> renderItemsTab(startX, curY, totalWidth, contentH, mouseX, mouseY, alpha);
            case SETTINGS -> renderSettingsTab(startX, curY, totalWidth, contentH, mouseX, mouseY, alpha);
            case HISTORY -> renderHistoryTab(startX, curY, totalWidth, contentH, alpha);
        }
        Render2D.popScissor();
        Render2DUtil.flush();
    }

    private static void renderItemsTab(float startX, float listY, float totalWidth, float contentH, int mouseX, int mouseY, float alpha) {
        float filterH = 13.0f;
        float filterW = 48.0f;
        String[] cats = {"Все", "Vanilla", "Funtime", "HolyWorld"};
        AutoBuyItem.OriginCategory[] catValues = {null, AutoBuyItem.OriginCategory.VANILLA, AutoBuyItem.OriginCategory.FUNTIME, AutoBuyItem.OriginCategory.HOLLYWORLD};

        for (int i = 0; i < cats.length; i++) {
            float fx = startX + (i * (filterW + 4.0f));
            boolean sel = selectedCategory == catValues[i];
            Render2D.drawRoundedRect(fx, listY, filterW, filterH, 2.5f, ColorUtil.multiplyAlpha(sel ? Theme.getAccentColor() : 0x25181A26, alpha));
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, cats[i], fx + (filterW / 2.0f), listY + 3.0f, 7.5f, ColorUtil.multiplyAlpha(sel ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
        }

        float cardsStartY = listY + filterH + 7.0f;
        float itemsVisibleH = contentH - (cardsStartY - listY);

        List<AutoBuyItem> filtered = AutoBuyManager.INSTANCE.items.stream()
                .filter(it -> selectedCategory == null || it.getCategory() == selectedCategory)
                .collect(Collectors.toList());

        float cardW = (totalWidth - 6.0f) / 2.0f;
        float cardH = 26.0f;
        float rowGap = 5.0f;

        for (int i = 0; i < filtered.size(); i++) {
            AutoBuyItem item = filtered.get(i);
            float ix = startX + ((i % 2) * (cardW + 6.0f));
            float iy = cardsStartY + ((i / 2) * (cardH + rowGap)) - scrollOffset;

            if (iy + cardH < cardsStartY || iy > listY + contentH) continue;

            boolean active = item.isEnabled();
            int bg = active ? ColorUtil.lerp(0xFF141622, Theme.getAccentColor(), 0.18f) : 0xFF10121A;
            Render2D.drawRoundedRect(ix, iy, cardW, cardH, 4.0f, ColorUtil.multiplyAlpha(bg, alpha * 0.75f));

            if (active) {
                Render2D.drawRoundedOutline(ix, iy, cardW, cardH, 4.0f, 1.0f, ColorUtil.multiplyAlpha(Theme.getAccentColor(), alpha * 0.65f));
            }
        }

        Render2DUtil.flush();

        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor != null) {
            for (int i = 0; i < filtered.size(); i++) {
                AutoBuyItem item = filtered.get(i);
                float ix = startX + ((i % 2) * (cardW + 6.0f));
                float iy = cardsStartY + ((i / 2) * (cardH + rowGap)) - scrollOffset;

                if (iy + 4.0f < cardsStartY || iy + 20.0f > listY + contentH) continue;

                if (item.getIconStack() != null) {
                    extractor.item(item.getIconStack(), (int) (ix + 5.0f), (int) (iy + 5.0f));
                }
            }
        }

        for (int i = 0; i < filtered.size(); i++) {
            AutoBuyItem item = filtered.get(i);
            float ix = startX + ((i % 2) * (cardW + 6.0f));
            float iy = cardsStartY + ((i / 2) * (cardH + rowGap)) - scrollOffset;

            if (iy + cardH < cardsStartY || iy > listY + contentH) continue;

            boolean active = item.isEnabled();
            Fonts.drawString(Fonts.SF_MEDIUM, item.getDisplayName(), ix + 25.0f, iy + 4.5f, 8.0f, ColorUtil.multiplyAlpha(active ? Theme.TEXT_MAIN : Theme.TEXT_MUTED, alpha));
            String sub = "До " + item.getCustomMaxPrice() + "$";
            if (item.getMinDurabilityPercent() > 0) sub += " | " + item.getMinDurabilityPercent() + "%";
            Fonts.drawString(Fonts.SF_MEDIUM, sub, ix + 25.0f, iy + 14.5f, 7.0f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha * 0.8f));
        }

        int totalRows = (filtered.size() + 1) / 2;
        float totalCardsH = totalRows * (cardH + rowGap);
        maxScroll = Math.max(0.0f, totalCardsH - itemsVisibleH + 10.0f);
    }

    private static void renderSettingsTab(float startX, float listY, float totalWidth, float contentH, int mouseX, int mouseY, float alpha) {
        float curY = listY - scrollOffset;

        if (draggingMinPriceGlobal) {
            float percent = MathUtil.clamp01((mouseX - (startX + 2)) / (totalWidth - 4));
            AutoBuyManager.INSTANCE.minBuyPriceGlobal = 100 + (long) (percent * 49900);
        }

        renderCleanSlider(startX + 2, curY, totalWidth - 4, "Мин. цена скупки", AutoBuyManager.INSTANCE.minBuyPriceGlobal, "$", 100, 50000, alpha);

        curY += 22.0f;
        Fonts.drawString(Fonts.SF_MEDIUM, "Черный список продавцов", startX + 2, curY, 8.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        curY += 12.0f;

        float tagX = startX + 2.0f;
        float tagH = 13.0f;
        float gap = 3.5f;

        for (String mod : AutoBuyManager.INSTANCE.blacklistedSellers) {
            float textW = Fonts.SF_MEDIUM.getWidth(mod, 7.5f);
            float tagW = textW + 15.0f;

            if (tagX + tagW > startX + totalWidth) {
                tagX = startX + 2.0f;
                curY += tagH + gap;
            }

            if (curY + tagH >= listY && curY <= listY + contentH) {
                Render2D.drawRoundedRect(tagX, curY, tagW, tagH, 3.0f, ColorUtil.multiplyAlpha(0xFF151722, alpha * 0.85f));
                Fonts.drawString(Fonts.SF_MEDIUM, mod, tagX + 4.0f, curY + 3.0f, 7.5f, ColorUtil.multiplyAlpha(0xFFB0B4C8, alpha));
                Fonts.drawString(Fonts.SF_MEDIUM, "x", tagX + tagW - 8.0f, curY + 2.0f, 7.0f, ColorUtil.multiplyAlpha(0xFF6C7188, alpha));
            }
            tagX += tagW + gap;
        }

        float totalH = (curY + tagH + 10.0f) - (listY - scrollOffset);
        maxScroll = Math.max(0.0f, totalH - contentH + 10.0f);
    }

    private static void renderHistoryTab(float startX, float listY, float totalWidth, float contentH, float alpha) {
        float curY = listY - scrollOffset;

        if (AutoBuyManager.INSTANCE.history.isEmpty()) {
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, "История покупок и продаж пуста", startX + (totalWidth / 2.0f), listY + 20, 8.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
            maxScroll = 0.0f;
            return;
        }

        for (BuyHistoryRecord r : AutoBuyManager.INSTANCE.history) {
            if (curY + 12.0f >= listY && curY <= listY + contentH) {
                String act = r.isSold() ? "ПРОДАНО" : "КУПЛЕНО";
                int col = r.isSold() ? 0xFF10B981 : Theme.getAccentColor();
                String line = TIME_FORMAT.format(new Date(r.getTime())) + " " + act + " " + r.getItemName() + " за " + r.getPrice() + "$";
                Fonts.drawString(Fonts.SF_MEDIUM, line, startX + 4, curY, 8.0f, ColorUtil.multiplyAlpha(col, alpha));
            }
            curY += 12.0f;
        }

        float totalH = curY - (listY - scrollOffset);
        maxScroll = Math.max(0.0f, totalH - contentH + 10.0f);
    }

    public static void handleScroll(double deltaY) {
        targetScroll = Math.max(0.0f, Math.min(targetScroll - (float) deltaY * 20.0f, maxScroll));
    }

    public static boolean handleMouseClick(float startX, float startY, float totalWidth, int mouseX, int mouseY, int button) {
        float curY = startY;
        float boxW = (totalWidth - 8.0f) / 2.0f;

        if (mouseX >= startX && mouseX <= startX + boxW - 20 && mouseY >= curY && mouseY <= curY + 20) {
            AutoBuyManager.INSTANCE.autoParserEnabled = !AutoBuyManager.INSTANCE.autoParserEnabled;
            return true;
        }
        if (mouseX >= startX + boxW - 20 && mouseX <= startX + boxW && mouseY >= curY && mouseY <= curY + 20) {
            PanelRefractions.openModal(new ParserSettingsModal(mouseX - 80, mouseY + 5));
            return true;
        }

        float buyX = startX + boxW + 8.0f;
        if (mouseX >= buyX && mouseX <= buyX + boxW - 20 && mouseY >= curY && mouseY <= curY + 20) {
            if (AutoBuy.INSTANCE != null) AutoBuy.INSTANCE.toggle();
            return true;
        }
        if (mouseX >= buyX + boxW - 20 && mouseX <= buyX + boxW && mouseY >= curY && mouseY <= curY + 20) {
            PanelRefractions.openModal(new AutoBuySettingsModal(mouseX - 85, mouseY + 5));
            return true;
        }

        curY += 27.0f;

        float tabW = 65.0f;
        SubTab[] tabs = SubTab.values();
        for (int i = 0; i < tabs.length; i++) {
            float tx = startX + (i * (tabW + 5.0f));
            if (mouseX >= tx && mouseX <= tx + tabW && mouseY >= curY && mouseY <= curY + 15) {
                currentSubTab = tabs[i];
                targetScroll = 0.0f;
                return true;
            }
        }

        curY += 22.0f;
        float listY = curY;

        if (currentSubTab == SubTab.ITEMS) {
            float filterW = 48.0f;
            float filterH = 13.0f;
            AutoBuyItem.OriginCategory[] catValues = {null, AutoBuyItem.OriginCategory.VANILLA, AutoBuyItem.OriginCategory.FUNTIME, AutoBuyItem.OriginCategory.HOLLYWORLD};
            for (int i = 0; i < catValues.length; i++) {
                float fx = startX + (i * (filterW + 4.0f));
                if (mouseX >= fx && mouseX <= fx + filterW && mouseY >= listY && mouseY <= listY + filterH) {
                    selectedCategory = catValues[i];
                    targetScroll = 0.0f;
                    return true;
                }
            }

            float cardsStartY = listY + filterH + 7.0f;
            List<AutoBuyItem> filtered = AutoBuyManager.INSTANCE.items.stream()
                    .filter(it -> selectedCategory == null || it.getCategory() == selectedCategory)
                    .collect(Collectors.toList());

            float cardW = (totalWidth - 6.0f) / 2.0f;
            float cardH = 26.0f;

            for (int i = 0; i < filtered.size(); i++) {
                AutoBuyItem item = filtered.get(i);
                float ix = startX + ((i % 2) * (cardW + 6.0f));
                float iy = cardsStartY + ((i / 2) * (cardH + 5.0f)) - scrollOffset;

                if (iy + cardH >= cardsStartY && mouseX >= ix && mouseX <= ix + cardW && mouseY >= iy && mouseY <= iy + cardH) {
                    if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                        item.setEnabled(!item.isEnabled());
                    } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                        float modalX = Math.min(mouseX - 20, startX + totalWidth - 175);
                        PanelRefractions.openModal(new ItemConfigModal(item, modalX, mouseY + 5));
                    }
                    return true;
                }
            }
            return true;
        }

        if (currentSubTab == SubTab.SETTINGS) {
            float contentY = listY - scrollOffset;
            if (mouseY >= contentY && mouseY <= contentY + 18) {
                draggingMinPriceGlobal = true;
                return true;
            }

            float tagCurY = contentY + 34.0f;
            float tagX = startX + 2.0f;
            float tagH = 13.0f;
            float gap = 3.5f;

            for (String mod : AutoBuyManager.INSTANCE.blacklistedSellers) {
                float textW = Fonts.SF_MEDIUM.getWidth(mod, 7.5f);
                float tagW = textW + 15.0f;
                if (tagX + tagW > startX + totalWidth) {
                    tagX = startX + 2.0f;
                    tagCurY += tagH + gap;
                }
                if (mouseX >= tagX && mouseX <= tagX + tagW && mouseY >= tagCurY && mouseY <= tagCurY + tagH) {
                    AutoBuyManager.INSTANCE.blacklistedSellers.remove(mod);
                    return true;
                }
                tagX += tagW + gap;
            }
            return true;
        }

        return true;
    }

    public static void handleMouseRelease() {
        draggingMinPriceGlobal = false;
    }

    private static void renderCleanSlider(float x, float y, float width, String title, float value, String unit, float min, float max, float alpha) {
        float rawPercent = MathUtil.clamp01((value - min) / (max - min));
        sliderAnim.setTarget(rawPercent);
        sliderAnim.update();
        float smoothPercent = sliderAnim.getValue();

        String valStr = (long) value + unit;
        float valW = Fonts.SF_MEDIUM.getWidth(valStr, 8.0f);

        Fonts.drawString(Fonts.SF_MEDIUM, title, x, y, 8.0f, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, valStr, x + width - valW, y, 7.5f, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));

        float barY = y + 10.0f;
        float barH = 2.0f;
        Render2D.drawRoundedRect(x, barY, width, barH, 1.0f, ColorUtil.multiplyAlpha(0xFF1E202A, alpha));

        float fillW = width * smoothPercent;
        Render2D.drawRoundedRect(x, barY, fillW, barH, 1.0f, ColorUtil.multiplyAlpha(Theme.getAccentColor(), alpha));

        float thumbW = 6.0f;
        float thumbH = 4.5f;
        float thumbX = x + fillW - (thumbW / 2.0f);
        float thumbY = barY + (barH - thumbH) / 2.0f;
        Render2D.drawRoundedRect(thumbX, thumbY, thumbW, thumbH, 1.5f, ColorUtil.multiplyAlpha(Theme.getAccentColor(), alpha));
    }
}