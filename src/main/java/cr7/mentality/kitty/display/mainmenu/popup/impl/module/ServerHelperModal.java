package cr7.mentality.kitty.display.mainmenu.popup.impl.module;

import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.UiChrome;
import cr7.mentality.kitty.module.impl.utility.Assist;
import cr7.mentality.kitty.module.impl.utility.Assist.BindableItem;
import cr7.mentality.kitty.module.impl.utility.Assist.ItemAction;
import cr7.mentality.kitty.module.settings.impl.BindSetting;

import java.util.*;


public class ServerHelperModal extends AbstractModal {
    private static final float WINDOW_W = 490.0F;
    private static final float WINDOW_H = 265.0F;
    private static final float CLOSE_SIZE = 14.0F;

    private final Assist module;
    private int currentTab = 0;
    private final String[] tabs = {"Все", "Предметы", "Зелья", "Трапки", "Кастом"};
    private final Animation tabSelectorX = new Animation(0.0F, 0.22F);
    private final Animation tabSelectorW = new Animation(0.0F, 0.22F);
    private final Animation editorAnim = new Animation(0.0F, 0.24F);
    private BindSetting listeningBind = null;
    private float listScroll = 0.0F;
    private float targetListScroll = 0.0F;
    private float customScroll = 0.0F;
    private float targetCustomScroll = 0.0F;
    private String searchQuery = "";
    private boolean searchFocused = false;
    private BindableItem editingItem = null;
    private int activeTextField = 0;
    private boolean selectedAll = false;
    private String tempNameMatch = "";
    private String tempTagOrId = "";
    private ItemAction tempAction = ItemAction.USE;

    private static final Map<Item, String> ITEM_NAME_CACHE = new HashMap<>();
    private static final List<Item> ALL_ITEMS = new ArrayList<>();

    static {
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR) {
                ALL_ITEMS.add(item);
            }
        }
    }

    public static String getItemName(Item item) {
        return ITEM_NAME_CACHE.computeIfAbsent(item, it -> new ItemStack(it).getHoverName().getString());
    }

    public ServerHelperModal(Assist module) {
        super(0.22F);
        this.module = module;
    }

    private float windowLeft(float screenWidth) {
        return (screenWidth - WINDOW_W) / 2.0F;
    }

    private float windowTop(float screenHeight) {
        return (screenHeight - WINDOW_H) / 2.0F + (1.0F - progress()) * 12.0F;
    }

    private List<BindableItem> getItemsForCurrentTab() {
        if (currentTab == 0) {
            List<BindableItem> all = new ArrayList<>();
            for (BindableItem item : module.allItems) {
                if (!item.isCustom()) all.add(item);
            }
            for (BindableItem item : module.allItems) {
                if (item.isCustom()) all.add(item);
            }
            return all;
        }

        String filterCat = switch (currentTab) {
            case 1 -> "Предметы";
            case 2 -> "Зелья";
            case 3 -> "Трапки";
            default -> "Кастом";
        };

        List<BindableItem> list = new ArrayList<>();
        for (BindableItem item : module.allItems) {
            if (filterCat.equalsIgnoreCase(item.getCategory())) {
                list.add(item);
            }
        }
        return list;
    }

    private List<Item> getAvailableCustomItems() {
        Set<Item> addedItems = new HashSet<>();
        for (BindableItem bi : module.allItems) {
            if (bi.isCustom() && bi.getItem() != null) {
                addedItems.add(bi.getItem());
            }
        }

        List<Item> filtered = new ArrayList<>();
        String q = searchQuery.toLowerCase().trim();
        for (Item item : ALL_ITEMS) {
            if (addedItems.contains(item)) continue;

            String name = getItemName(item).toLowerCase();
            String id = BuiltInRegistries.ITEM.getKey(item).toString().toLowerCase();
            if (q.isEmpty() || name.contains(q) || id.contains(q)) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float totalAlpha = tick(alpha);
        if (totalAlpha <= 0.01F) return;

        float windowX = windowLeft(screenWidth);
        float windowY = windowTop(screenHeight);

        int accent = Theme.getAccentColor();
        UiChrome.window(windowX, windowY, WINDOW_W, WINDOW_H, 8.0F, 14.0F, totalAlpha, 0.04F);

        Fonts.drawString(Fonts.SF_MEDIUM, "Биндики -_-", windowX + 16.0F, windowY + 12.0F, 9.5F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, totalAlpha));
        UiChrome.closeButton(windowX + WINDOW_W - CLOSE_SIZE - 12.0F, windowY + 10.0F, CLOSE_SIZE, mouseX, mouseY, totalAlpha);

        editorAnim.update();
        float editProgress = editorAnim.getValue();

        if (editorAnim.getTarget() == 0.0F && editProgress <= 0.01F) {
            editingItem = null;
        }

        if (editProgress < 0.99F) {
            float mainAlpha = totalAlpha * (1.0F - editProgress);
            float mainOffsetX = -25.0F * editProgress;
            float curWindowX = windowX + mainOffsetX;

            float tabX = curWindowX + 16.0F;
            float tabY = windowY + 28.0F;
            float tabH = 19.0F;

            float targetSelX = tabX;
            float targetSelW = 40.0F;

            float curX = tabX;
            for (int i = 0; i < tabs.length; i++) {
                float tW = Fonts.SF_MEDIUM.getWidth(tabs[i], 8.5F) + 14.0F;
                if (currentTab == i) {
                    targetSelX = curX;
                    targetSelW = tW;
                }
                curX += tW + 5.0F;
            }

            if (tabSelectorW.getValue() <= 1.0F) {
                tabSelectorX.setValue(targetSelX);
                tabSelectorW.setValue(targetSelW);
            }
            tabSelectorX.setTarget(targetSelX);
            tabSelectorW.setTarget(targetSelW);
            tabSelectorX.update();
            tabSelectorW.update();

            Render2D.drawRoundedRect(tabX - 2.0F, tabY - 2.0F, (curX - tabX) + 2.0F, tabH + 4.0F, 5.0F, ColorUtil.multiplyAlpha(0xFF13151E, mainAlpha * 0.7F));
            Render2D.drawRoundedRect(tabSelectorX.getValue() + mainOffsetX, tabY, tabSelectorW.getValue(), tabH, 4.0F, ColorUtil.multiplyAlpha(accent, mainAlpha));

            curX = tabX;
            for (int i = 0; i < tabs.length; i++) {
                float tW = Fonts.SF_MEDIUM.getWidth(tabs[i], 8.5F) + 14.0F;
                boolean selected = (currentTab == i);
                Fonts.drawString(Fonts.SF_MEDIUM, tabs[i], curX + 7.0F, tabY + 5.0F, 8.5F,
                        ColorUtil.multiplyAlpha(selected ? 0xFFFFFFFF : Theme.TEXT_MUTED, mainAlpha));
                curX += tW + 5.0F;
            }

            if (currentTab == 4) {
                renderCustomTab(curWindowX, windowY, WINDOW_W, WINDOW_H, mouseX, mouseY, mainAlpha, accent);
            } else {
                renderStandardTab(curWindowX, windowY, WINDOW_W, WINDOW_H, mouseX, mouseY, mainAlpha, accent);
            }
        }

        if (editProgress > 0.01F && editingItem != null) {
            float editAlpha = totalAlpha * editProgress;
            float editOffsetX = 25.0F * (1.0F - editProgress);
            renderEditor(windowX + editOffsetX, windowY, WINDOW_W, WINDOW_H, mouseX, mouseY, editAlpha, accent);
        }
    }

    private void renderStandardTab(float windowX, float windowY, float windowW, float windowH, int mouseX, int mouseY, float alpha, int accent) {
        List<BindableItem> list = getItemsForCurrentTab();

        float listX = windowX + 16.0F;
        float listY = windowY + 56.0F;
        float listW = windowW - 32.0F;
        float listH = windowH - (listY - windowY) - 10.0F;

        int cols = 2;
        float cardW = (listW - 8.0F) / cols;
        float cardH = 26.0F;
        int totalRows = (int) Math.ceil((double) list.size() / cols);
        float totalHeight = totalRows * (cardH + 6.0F);

        float maxScroll = Math.max(0.0F, totalHeight - listH);
        targetListScroll = Math.max(0.0F, Math.min(targetListScroll, maxScroll));
        listScroll += (targetListScroll - listScroll) * 0.3F;

        Render2D.pushScissor(listX, listY, listW, listH);

        for (int i = 0; i < list.size(); i++) {
            BindableItem entry = list.get(i);
            int col = i % cols;
            int row = i / cols;

            float cardX = listX + col * (cardW + 8.0F);
            float cardY = listY + row * (cardH + 6.0F) - listScroll;

            if (cardY + cardH < listY || cardY > listY + listH) continue;

            boolean hovered = mouseX >= cardX && mouseX <= cardX + cardW && mouseY >= cardY && mouseY <= cardY + cardH;
            int cardBg = hovered ? 0xFF1B1E2B : 0xFF141620;
            Render2D.drawRoundedRect(cardX, cardY, cardW, cardH, 4.5F, ColorUtil.multiplyAlpha(cardBg, alpha));

            boolean isListening = (listeningBind == entry.getBind());
            String bindText = isListening ? "..." : entry.getBind().getDisplayValue();

            float btnW = Math.max(44.0F, Fonts.SF_MEDIUM.getWidth(bindText, 8.0F) + 10.0F);
            float btnH = 16.0F;
            float btnX = cardX + cardW - btnW - 5.0F;
            float btnY = cardY + 5.0F;

            int btnBg = isListening ? ColorUtil.withAlpha(accent, 140) : (entry.getBind().isBound() ? 0xFF242838 : 0xFF191C27);
            Render2D.drawRoundedRect(btnX, btnY, btnW, btnH, 3.0F, ColorUtil.multiplyAlpha(btnBg, alpha));

            float gearW = 16.0F;
            float gearH = 16.0F;
            float gearX = btnX - gearW - 4.0F;
            float gearY = cardY + 5.0F;

            boolean gearHover = mouseX >= gearX && mouseX <= gearX + gearW && mouseY >= gearY && mouseY <= gearY + gearH;
            Render2D.drawRoundedRect(gearX, gearY, gearW, gearH, 3.0F, ColorUtil.multiplyAlpha(gearHover ? 0xFF282C3D : 0xFF171923, alpha));
        }

        Render2DUtil.flush();

        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor != null) {
            for (int i = 0; i < list.size(); i++) {
                BindableItem entry = list.get(i);
                int col = i % cols;
                int row = i / cols;

                float cardX = listX + col * (cardW + 8.0F);
                float cardY = listY + row * (cardH + 6.0F) - listScroll;

                if (cardY + 5.0F < listY || cardY + 21.0F > listY + listH) continue;

                extractor.item(new ItemStack(entry.getItem()), (int) (cardX + 5.0F), (int) (cardY + 5.0F));
            }
        }

        for (int i = 0; i < list.size(); i++) {
            BindableItem entry = list.get(i);
            int col = i % cols;
            int row = i / cols;

            float cardX = listX + col * (cardW + 8.0F);
            float cardY = listY + row * (cardH + 6.0F) - listScroll;

            if (cardY + cardH < listY || cardY > listY + listH) continue;

            String title = UiChrome.ellipsize(entry.getDisplayName(), cardW - 85.0F, 8.5F);
            Fonts.drawString(Fonts.SF_MEDIUM, title, cardX + 25.0F, cardY + 8.5F, 8.5F,
                    ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

            boolean isListening = (listeningBind == entry.getBind());
            String bindText = isListening ? "..." : entry.getBind().getDisplayValue();

            float btnW = Math.max(44.0F, Fonts.SF_MEDIUM.getWidth(bindText, 8.0F) + 10.0F);
            float btnX = cardX + cardW - btnW - 5.0F;
            float btnY = cardY + 5.0F;
            float textW = Fonts.SF_MEDIUM.getWidth(bindText, 8.0F);

            float gearW = 16.0F;
            float gearX = btnX - gearW - 4.0F;
            float gearY = cardY + 5.0F;
            boolean gearHover = mouseX >= gearX && mouseX <= gearX + gearW && mouseY >= gearY && mouseY <= gearY + 16.0F;
            Fonts.drawIcon(IconUse.GEAR, gearX + 3.5F, gearY + 3.5F, 9.0F, ColorUtil.multiplyAlpha(gearHover ? accent : Theme.TEXT_MUTED, alpha));

            Fonts.drawString(Fonts.SF_MEDIUM, bindText, btnX + (btnW - textW) / 2.0F, btnY + 4.0F, 8.0F,
                    ColorUtil.multiplyAlpha(isListening ? 0xFFFFFFFF : (entry.getBind().isBound() ? 0xFFE0E0E0 : Theme.TEXT_MUTED), alpha));
        }

        Render2D.popScissor();

        if (maxScroll > 0) {
            float sbW = 3.0F;
            float sbX = listX + listW - sbW;
            float sbH = Math.max(16.0F, (listH / totalHeight) * listH);
            float sbY = listY + (listScroll / maxScroll) * (listH - sbH);
            Render2D.drawRoundedRect(sbX, sbY, sbW, sbH, 1.5F, ColorUtil.multiplyAlpha(accent, alpha * 0.45F));
        }

        Render2DUtil.flush();
    }

    private void renderCustomTab(float windowX, float windowY, float windowW, float windowH, int mouseX, int mouseY, float alpha, int accent) {
        float searchW = 200.0F;
        float searchH = 18.0F;
        float searchX = windowX + (windowW - searchW) / 2.0F;
        float searchY = windowY + 54.0F;

        int sBg = searchFocused ? 0xFF1A1C28 : 0xFF13151F;
        Render2D.drawRoundedRect(searchX, searchY, searchW, searchH, 4.0F, ColorUtil.multiplyAlpha(sBg, alpha));

        Fonts.drawIcon(IconUse.SEARCH, searchX + 6.0F, searchY + 4.5F, 8.5F, ColorUtil.multiplyAlpha(searchFocused ? accent : Theme.TEXT_MUTED, alpha));

        boolean cursorVisible = searchFocused && !selectedAll && ((System.currentTimeMillis() % 900) < 450);
        String queryDisplay = searchQuery.isEmpty() && !searchFocused ? "Поиск предметов" : (searchQuery + (cursorVisible ? "|" : ""));
        int queryCol = searchQuery.isEmpty() && !searchFocused ? Theme.TEXT_MUTED : Theme.TEXT_MAIN;
        Fonts.drawString(Fonts.SF_MEDIUM, queryDisplay, searchX + 19.0F, searchY + 4.5F, 8.0F, ColorUtil.multiplyAlpha(queryCol, alpha));

        float listX = windowX + 16.0F;
        float listY = searchY + searchH + 8.0F;
        float listW = windowW - 32.0F;
        float listH = windowH - (listY - windowY) - 10.0F;

        List<Item> filtered = getAvailableCustomItems();

        int cols = 2;
        float itemW = (listW - 8.0F - 6.0F) / cols;
        float itemH = 24.0F;
        int totalRows = (int) Math.ceil((double) filtered.size() / cols);
        float totalHeight = totalRows * (itemH + 4.0F);

        float maxScroll = Math.max(0.0F, totalHeight - listH);
        targetCustomScroll = Math.max(0.0F, Math.min(targetCustomScroll, maxScroll));
        customScroll += (targetCustomScroll - customScroll) * 0.3F;

        Render2D.pushScissor(listX, listY, listW, listH);

        for (int i = 0; i < filtered.size(); i++) {
            Item item = filtered.get(i);
            int col = i % cols;
            int row = i / cols;

            float curX = listX + col * (itemW + 6.0F);
            float curY = listY + row * (itemH + 4.0F) - customScroll;

            if (curY + itemH < listY || curY > listY + listH) continue;

            boolean hovered = mouseX >= curX && mouseX <= curX + itemW && mouseY >= curY && mouseY <= curY + itemH;
            Render2D.drawRoundedRect(curX, curY, itemW, itemH, 4.0F, ColorUtil.multiplyAlpha(hovered ? 0xFF191B26 : 0xFF12141C, alpha));

            float bW = 60.0F;
            float bH = 15.0F;
            float bX = curX + itemW - bW - 4.0F;
            float bY = curY + 4.5F;
            boolean bHover = mouseX >= bX && mouseX <= bX + bW && mouseY >= bY && mouseY <= bY + bH;
            Render2D.drawRoundedRect(bX, bY, bW, bH, 3.0F, ColorUtil.multiplyAlpha(bHover ? accent : 0xFF1B1E2C, alpha));
        }

        Render2DUtil.flush();

        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor != null) {
            for (int i = 0; i < filtered.size(); i++) {
                Item item = filtered.get(i);
                int col = i % cols;
                int row = i / cols;
                float curX = listX + col * (itemW + 6.0F);
                float curY = listY + row * (itemH + 4.0F) - customScroll;

                if (curY + 4.0F < listY || curY + 20.0F > listY + listH) continue;
                extractor.item(new ItemStack(item), (int) (curX + 4.0F), (int) (curY + 4.0F));
            }
        }

        for (int i = 0; i < filtered.size(); i++) {
            Item item = filtered.get(i);
            int col = i % cols;
            int row = i / cols;
            float curX = listX + col * (itemW + 6.0F);
            float curY = listY + row * (itemH + 4.0F) - customScroll;

            if (curY + itemH < listY || curY > listY + listH) continue;

            String title = UiChrome.ellipsize(getItemName(item), itemW - 68.0F - 26.0F, 8.0F);
            Fonts.drawString(Fonts.SF_MEDIUM, title, curX + 24.0F, curY + 7.5F, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

            float bW = 60.0F;
            float bX = curX + itemW - bW - 4.0F;
            float bY = curY + 4.5F;
            String text = "+ Настроить";
            float tw = Fonts.SF_MEDIUM.getWidth(text, 7.5F);

            Fonts.drawString(Fonts.SF_MEDIUM, text, bX + (bW - tw) / 2.0F, bY + 3.5F, 7.5F,
                    ColorUtil.multiplyAlpha(0xFFFFFFFF, alpha));
        }

        Render2D.popScissor();

        if (maxScroll > 0) {
            float sbW = 3.0F;
            float sbX = listX + listW - sbW;
            float sbH = Math.max(16.0F, (listH / totalHeight) * listH);
            float sbY = listY + (customScroll / maxScroll) * (listH - sbH);

            Render2D.drawRoundedRect(sbX, sbY, sbW, sbH, 1.5F, ColorUtil.multiplyAlpha(accent, alpha * 0.45F));
        }

        Render2DUtil.flush();
    }

    private void renderEditor(float windowX, float windowY, float windowW, float windowH, int mouseX, int mouseY, float alpha, int accent) {
        float startX = windowX + 16.0F;
        float startY = windowY + 32.0F;

        float backW = 55.0F;
        float backH = 17.0F;
        boolean backHover = mouseX >= startX && mouseX <= startX + backW && mouseY >= startY && mouseY <= startY + backH;
        Render2D.drawRoundedRect(startX, startY, backW, backH, 3.5F, ColorUtil.multiplyAlpha(backHover ? 0xFF232738 : 0xFF151722, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, "Назад", startX + 9.0F, startY + 4.0F, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

        Fonts.drawString(Fonts.SF_MEDIUM, editingItem.getDisplayName(), startX + backW + 10.0F, startY + 3.5F, 9.0F, ColorUtil.multiplyAlpha(accent, alpha));

        float cardX = startX;
        float cardY = startY + 24.0F;
        float cardW = windowW - 32.0F;
        float cardH = windowH - (cardY - windowY) - 12.0F;

        Render2D.drawRoundedRect(cardX, cardY, cardW, cardH, 5.0F, ColorUtil.multiplyAlpha(0xFF13151F, alpha));

        float inputW = cardW - 28.0F;
        float inputH = 17.0F;

        float f1Y = cardY + 10.0F;
        Fonts.drawString(Fonts.SF_MEDIUM, "Настройка проверки по Id", cardX + 14.0F, f1Y, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        float input1Y = f1Y + 11.0F;
        renderTextInput(cardX + 14.0F, input1Y, inputW, inputH, tempTagOrId, "любой id (например: minecraft:end_crystal)", 2, alpha, accent);

        float f2Y = input1Y + inputH + 7.0F;
        Fonts.drawString(Fonts.SF_MEDIUM, "Настройки проверки по названию предмета:", cardX + 14.0F, f2Y, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        float input2Y = f2Y + 11.0F;
        renderTextInput(cardX + 14.0F, input2Y, inputW, inputH, tempNameMatch, "любое название", 1, alpha, accent);

        float f3Y = input2Y + inputH + 8.0F;
        Fonts.drawString(Fonts.SF_MEDIUM, "Бинд для использования:", cardX + 14.0F, f3Y + 4.0F, 8.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

        boolean isListening = (listeningBind == editingItem.getBind());
        String bindText = isListening ? "..." : editingItem.getBind().getDisplayValue();
        float btnW = Math.max(55.0F, Fonts.SF_MEDIUM.getWidth(bindText, 8.0F) + 14.0F);
        float btnH = 17.0F;
        float btnX = cardX + 120.0F;
        float btnY = f3Y;

        int btnBg = isListening ? ColorUtil.withAlpha(accent, 140) : (editingItem.getBind().isBound() ? 0xFF242838 : 0xFF191C27);
        Render2D.drawRoundedRect(btnX, btnY, btnW, btnH, 3.5F, ColorUtil.multiplyAlpha(btnBg, alpha));
        float tw = Fonts.SF_MEDIUM.getWidth(bindText, 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, bindText, btnX + (btnW - tw) / 2.0F, btnY + 4.5F, 8.0F,
                ColorUtil.multiplyAlpha(isListening ? 0xFFFFFFFF : (editingItem.getBind().isBound() ? 0xFFE0E0E0 : Theme.TEXT_MUTED), alpha));

        float f4Y = f3Y + btnH + 8.0F;
        Fonts.drawString(Fonts.SF_MEDIUM, "Как", cardX + 14.0F, f4Y + 4.0F, 8.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

        float optW = 75.0F;
        float optH = 17.0F;
        float opt1X = cardX + 120.0F;
        float opt2X = opt1X + optW + 6.0F;

        boolean isUse = (tempAction == ItemAction.USE);
        boolean isHold = (tempAction == ItemAction.HOLD);

        int bgUse = isUse ? accent : 0xFF191C27;
        Render2D.drawRoundedRect(opt1X, f4Y, optW, optH, 3.5F, ColorUtil.multiplyAlpha(bgUse, alpha));
        float twUse = Fonts.SF_MEDIUM.getWidth("Использовать", 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, "Использовать", opt1X + (optW - twUse) / 2.0F, f4Y + 4.5F, 8.0F,
                ColorUtil.multiplyAlpha(isUse ? 0xFFFFFFFF : Theme.TEXT_MUTED, alpha));

        int bgHold = isHold ? accent : 0xFF191C27;
        Render2D.drawRoundedRect(opt2X, f4Y, optW, optH, 3.5F, ColorUtil.multiplyAlpha(bgHold, alpha));
        float twHold = Fonts.SF_MEDIUM.getWidth("Взять в руку", 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, "Взять в руку", opt2X + (optW - twHold) / 2.0F, f4Y + 4.5F, 8.0F,
                ColorUtil.multiplyAlpha(isHold ? 0xFFFFFFFF : Theme.TEXT_MUTED, alpha));

        float saveW = 85.0F;
        float saveH = 20.0F;
        float saveX = cardX + cardW - saveW - 14.0F;
        float saveY = cardY + cardH - saveH - 10.0F;
        boolean saveHover = mouseX >= saveX && mouseX <= saveX + saveW && mouseY >= saveY && mouseY <= saveY + saveH;
        Render2D.drawRoundedRect(saveX, saveY, saveW, saveH, 4.0F, ColorUtil.multiplyAlpha(saveHover ? ColorUtil.lerp(accent, 0xFFFFFFFF, 0.15F) : accent, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, "Сохранить", saveX + (saveW - Fonts.SF_MEDIUM.getWidth("Сохранить", 8.5F)) / 2.0F, saveY + 5.5F, 8.5F, 0xFFFFFFFF);

        if (editingItem.isCustom()) {
            float delW = 75.0F;
            float delH = 20.0F;
            float delX = saveX - delW - 8.0F;
            float delY = saveY;
            boolean delHover = mouseX >= delX && mouseX <= delX + delW && mouseY >= delY && mouseY <= delY + delH;
            Render2D.drawRoundedRect(delX, delY, delW, delH, 4.0F, ColorUtil.multiplyAlpha(delHover ? 0x66EF4444 : 0x33EF4444, alpha));
            Fonts.drawString(Fonts.SF_MEDIUM, "Удалить", delX + (delW - Fonts.SF_MEDIUM.getWidth("Удалить", 8.5F)) / 2.0F, delY + 5.5F, 8.5F, 0xFFEF4444);
        }

        Render2DUtil.flush();

        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor != null) {
            extractor.item(new ItemStack(editingItem.getItem()), (int) (cardX + cardW - 30.0F), (int) (cardY + 10.0F));
        }
    }

    private void renderTextInput(float boxX, float boxY, float boxW, float boxH, String currentText, String placeholder, int fieldId, float alpha, int accent) {
        boolean isFocused = (activeTextField == fieldId);
        int boxBg = ColorUtil.multiplyAlpha(isFocused ? 0xFF1C1F2E : 0xFF161824, alpha);
        Render2D.drawRoundedRect(boxX, boxY, boxW, boxH, 3.0F, boxBg);

        if (isFocused) {
            Render2D.drawRoundedOutline(boxX, boxY, boxW, boxH, 3.0F, 1.0F, ColorUtil.multiplyAlpha(accent, alpha * 0.75F));
        }

        boolean empty = currentText.isEmpty();
        boolean cursorVisible = isFocused && !selectedAll && ((System.currentTimeMillis() % 900) < 450);
        String renderText = empty && !isFocused ? placeholder : (currentText + (cursorVisible ? "|" : ""));

        Render2D.pushScissor(boxX + 2.0F, boxY, boxW - 4.0F, boxH);
        float renderedW = Fonts.SF_MEDIUM.getWidth(renderText, 8.0F);
        float offsetX = (isFocused && renderedW > boxW - 12.0F) ? (boxW - 12.0F - renderedW) : 0.0F;

        float textX = boxX + 6.0F + offsetX;
        float textY = boxY + (boxH - 8.0F) / 2.0F;

        if (isFocused && selectedAll && !currentText.isEmpty()) {
            float selW = Fonts.SF_MEDIUM.getWidth(currentText, 8.0F);
            int selBg = ColorUtil.multiplyAlpha(accent, alpha * 0.45F);
            Render2D.drawRoundedRect(textX - 1.0F, textY - 1.0F, selW + 2.0F, 10.0F, 1.5F, selBg);
        }

        int textCol = (empty && !isFocused)
                ? ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha * 0.65F)
                : ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha);

        Fonts.drawString(Fonts.SF_MEDIUM, renderText, textX, textY, 8.0F, textCol);
        Render2D.popScissor();
    }

    private void openEditor(BindableItem item) {
        this.editingItem = item;

        if (item.getCustomNameMatch() != null && !item.getCustomNameMatch().isEmpty()) {
            this.tempNameMatch = item.getCustomNameMatch();
        } else if (item.getNameFallback() != null && !item.getNameFallback().isEmpty()) {
            this.tempNameMatch = item.getNameFallback();
        } else {
            this.tempNameMatch = "";
        }

        if (item.getCustomTagOrId() != null && !item.getCustomTagOrId().isEmpty()) {
            this.tempTagOrId = item.getCustomTagOrId();
        } else if (item.getItem() != null) {
            this.tempTagOrId = BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
        } else {
            this.tempTagOrId = "";
        }

        this.tempAction = item.getAction() != null ? item.getAction() : ItemAction.USE;
        this.activeTextField = 0;
        this.selectedAll = false;
        this.listeningBind = null;

        this.editorAnim.setTarget(1.0F);
    }

    private void saveAndCloseEditor() {
        if (editingItem != null) {
            String trimmedName = tempNameMatch.trim();
            editingItem.setCustomNameMatch(trimmedName);
            editingItem.setNameFallback(trimmedName);

            String trimmedTag = tempTagOrId.trim();
            editingItem.setCustomTagOrId(trimmedTag);
            editingItem.setAction(tempAction);
        }

        this.editorAnim.setTarget(0.0F);
        this.activeTextField = 0;
        this.selectedAll = false;
        this.listeningBind = null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return true;

        float windowX = windowLeft(mc.getWindow().getGuiScaledWidth());
        float windowY = windowTop(mc.getWindow().getGuiScaledHeight());

        if (listeningBind != null) {
            listeningBind.setSingle(BindSetting.mouse(button));
            listeningBind = null;
            return true;
        }

        if (UiChrome.closeHit(windowX + WINDOW_W - CLOSE_SIZE - 12.0F, windowY + 10.0F, CLOSE_SIZE, (int) mouseX, (int) mouseY)) {
            close();
            return true;
        }

        if (editingItem != null && editorAnim.getTarget() == 1.0F) {
            float startX = windowX + 16.0F;
            float startY = windowY + 32.0F;
            float backW = 55.0F;
            float backH = 17.0F;

            if (mouseX >= startX && mouseX <= startX + backW && mouseY >= startY && mouseY <= startY + backH) {
                saveAndCloseEditor();
                return true;
            }

            float cardX = startX;
            float cardY = startY + 24.0F;
            float cardW = WINDOW_W - 32.0F;
            float cardH = WINDOW_H - (cardY - windowY) - 12.0F;
            float inputW = cardW - 28.0F;
            float inputH = 17.0F;

            float input1Y = cardY + 21.0F;
            float input2Y = input1Y + inputH + 18.0F;

            if (mouseX >= cardX + 14.0F && mouseX <= cardX + 14.0F + inputW && mouseY >= input1Y && mouseY <= input1Y + inputH) {
                if (activeTextField != 2) {
                    activeTextField = 2;
                    selectedAll = false;
                }
                return true;
            }

            if (mouseX >= cardX + 14.0F && mouseX <= cardX + 14.0F + inputW && mouseY >= input2Y && mouseY <= input2Y + inputH) {
                if (activeTextField != 1) {
                    activeTextField = 1;
                    selectedAll = false;
                }
                return true;
            }

            float f3Y = input2Y + inputH + 8.0F;
            String bindText = editingItem.getBind().getDisplayValue();
            float btnW = Math.max(55.0F, Fonts.SF_MEDIUM.getWidth(bindText, 8.0F) + 14.0F);
            float btnH = 17.0F;
            float btnX = cardX + 120.0F;
            float btnY = f3Y;

            if (mouseX >= btnX && mouseX <= btnX + btnW && mouseY >= btnY && mouseY <= btnY + btnH) {
                if (button == 0) {
                    listeningBind = editingItem.getBind();
                } else if (button == 1) {
                    editingItem.getBind().clear();
                }
                activeTextField = 0;
                selectedAll = false;
                return true;
            }

            float f4Y = f3Y + btnH + 8.0F;
            float optW = 75.0F;
            float optH = 17.0F;
            float opt1X = cardX + 120.0F;
            float opt2X = opt1X + optW + 6.0F;

            if (mouseY >= f4Y && mouseY <= f4Y + optH) {
                if (mouseX >= opt1X && mouseX <= opt1X + optW) {
                    tempAction = ItemAction.USE;
                    activeTextField = 0;
                    selectedAll = false;
                    return true;
                }
                if (mouseX >= opt2X && mouseX <= opt2X + optW) {
                    tempAction = ItemAction.HOLD;
                    activeTextField = 0;
                    selectedAll = false;
                    return true;
                }
            }

            float saveW = 85.0F;
            float saveH = 20.0F;
            float saveX = cardX + cardW - saveW - 14.0F;
            float saveY = cardY + cardH - saveH - 10.0F;
            if (mouseX >= saveX && mouseX <= saveX + saveW && mouseY >= saveY && mouseY <= saveY + saveH) {
                saveAndCloseEditor();
                return true;
            }

            if (editingItem.isCustom()) {
                float delW = 75.0F;
                float delX = saveX - delW - 8.0F;
                if (mouseX >= delX && mouseX <= delX + delW && mouseY >= saveY && mouseY <= saveY + saveH) {
                    module.allItems.remove(editingItem);
                    saveAndCloseEditor();
                    return true;
                }
            }

            activeTextField = 0;
            selectedAll = false;
            return true;
        }

        if (editorAnim.getTarget() != 0.0F || editorAnim.getValue() > 0.1F) {
            return false;
        }

        float tabX = windowX + 16.0F;
        float tabY = windowY + 28.0F;
        float tabH = 19.0F;

        for (int i = 0; i < tabs.length; i++) {
            float tW = Fonts.SF_MEDIUM.getWidth(tabs[i], 8.5F) + 14.0F;
            if (mouseX >= tabX && mouseX <= tabX + tW && mouseY >= tabY && mouseY <= tabY + tabH) {
                currentTab = i;
                listeningBind = null;
                searchFocused = false;
                return true;
            }
            tabX += tW + 5.0F;
        }

        if (currentTab == 4) {
            float searchW = 200.0F;
            float searchH = 18.0F;
            float searchX = windowX + (WINDOW_W - searchW) / 2.0F;
            float searchY = windowY + 54.0F;

            searchFocused = (mouseX >= searchX && mouseX <= searchX + searchW && mouseY >= searchY && mouseY <= searchY + searchH);
            if (searchFocused) selectedAll = false;

            float listX = windowX + 16.0F;
            float listY = searchY + searchH + 8.0F;
            float listW = WINDOW_W - 32.0F;
            float listH = WINDOW_H - (listY - windowY) - 10.0F;

            if (mouseX >= listX && mouseX <= listX + listW && mouseY >= listY && mouseY <= listY + listH) {
                List<Item> filtered = getAvailableCustomItems();

                int cols = 2;
                float itemW = (listW - 8.0F - 6.0F) / cols;
                float itemH = 24.0F;

                for (int i = 0; i < filtered.size(); i++) {
                    Item item = filtered.get(i);
                    int col = i % cols;
                    int row = i / cols;

                    float curX = listX + col * (itemW + 6.0F);
                    float curY = listY + row * (itemH + 4.0F) - customScroll;

                    float bW = 60.0F;
                    float bH = 15.0F;
                    float bX = curX + itemW - bW - 4.0F;
                    float bY = curY + 4.5F;

                    if (mouseX >= bX && mouseX <= bX + bW && mouseY >= bY && mouseY <= bY + bH) {
                        String itemName = getItemName(item);
                        BindableItem customItem = new BindableItem("custom_" + System.currentTimeMillis(), itemName, item, "Кастом", new BindSetting(itemName));
                        customItem.setCustomTagOrId(BuiltInRegistries.ITEM.getKey(item).toString());
                        module.allItems.add(customItem);

                        openEditor(customItem);
                        return true;
                    }
                }
            }
            return true;
        }

        List<BindableItem> list = getItemsForCurrentTab();
        float listX = windowX + 16.0F;
        float listY = windowY + 56.0F;
        float listW = WINDOW_W - 32.0F;
        int cols = 2;
        float cardW = (listW - 8.0F) / cols;
        float cardH = 26.0F;

        for (int i = 0; i < list.size(); i++) {
            BindableItem entry = list.get(i);
            int col = i % cols;
            int row = i / cols;

            float cardX = listX + col * (cardW + 8.0F);
            float cardY = listY + row * (cardH + 6.0F) - listScroll;

            String bindText = (listeningBind == entry.getBind()) ? "..." : entry.getBind().getDisplayValue();
            float btnW = Math.max(44.0F, Fonts.SF_MEDIUM.getWidth(bindText, 8.0F) + 10.0F);
            float btnH = 16.0F;
            float btnX = cardX + cardW - btnW - 5.0F;
            float btnY = cardY + 5.0F;

            float gearW = 16.0F;
            float gearX = btnX - gearW - 4.0F;
            float gearY = cardY + 5.0F;
            if (mouseX >= gearX && mouseX <= gearX + gearW && mouseY >= gearY && mouseY <= gearY + 16.0F) {
                openEditor(entry);
                return true;
            }

            if (mouseX >= btnX && mouseX <= btnX + btnW && mouseY >= btnY && mouseY <= btnY + btnH) {
                if (button == 0) {
                    listeningBind = (listeningBind == entry.getBind()) ? null : entry.getBind();
                } else if (button == 1) {
                    entry.getBind().clear();
                    listeningBind = null;
                }
                return true;
            }
        }

        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (closing) return true;

        if (listeningBind != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE) {
                listeningBind.clear();
            } else {
                listeningBind.setSingle(BindSetting.key(keyCode));
            }
            listeningBind = null;
            return true;
        }

        if (editingItem != null && editorAnim.getTarget() == 1.0F && activeTextField != 0) {
            boolean isCtrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 || (modifiers & GLFW.GLFW_MOD_SUPER) != 0;
            String currentBuffer = (activeTextField == 1) ? tempNameMatch : tempTagOrId;

            if (isCtrl) {
                if (keyCode == GLFW.GLFW_KEY_A) {
                    if (!currentBuffer.isEmpty()) {
                        selectedAll = true;
                    }
                    return true;
                } else if (keyCode == GLFW.GLFW_KEY_C) {
                    if (!currentBuffer.isEmpty()) {
                        mc.keyboardHandler.setClipboard(currentBuffer);
                    }
                    return true;
                } else if (keyCode == GLFW.GLFW_KEY_X) {
                    if (!currentBuffer.isEmpty()) {
                        mc.keyboardHandler.setClipboard(currentBuffer);
                        if (activeTextField == 1) tempNameMatch = "";
                        else tempTagOrId = "";
                        selectedAll = false;
                    }
                    return true;
                } else if (keyCode == GLFW.GLFW_KEY_V) {
                    String clip = mc.keyboardHandler.getClipboard();
                    if (clip != null && !clip.isEmpty()) {
                        String sanitized = clip.replaceAll("[\\r\\n]", "");
                        if (selectedAll) {
                            if (activeTextField == 1) tempNameMatch = sanitized;
                            else tempTagOrId = sanitized;
                            selectedAll = false;
                        } else {
                            if (activeTextField == 1) tempNameMatch += sanitized;
                            else tempTagOrId += sanitized;
                        }
                    }
                    return true;
                }
            }

            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                activeTextField = 0;
                selectedAll = false;
                return true;
            } else if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                if (selectedAll) {
                    selectedAll = false;
                } else {
                    activeTextField = 0;
                }
                return true;
            } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
                if (selectedAll) {
                    if (activeTextField == 1) tempNameMatch = "";
                    else tempTagOrId = "";
                    selectedAll = false;
                } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !currentBuffer.isEmpty()) {
                    if (activeTextField == 1) tempNameMatch = tempNameMatch.substring(0, tempNameMatch.length() - 1);
                    else tempTagOrId = tempTagOrId.substring(0, tempTagOrId.length() - 1);
                }
                return true;
            } else if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT) {
                selectedAll = false;
                return true;
            }
            return true;
        }
        if (searchFocused) {
            boolean isCtrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 || (modifiers & GLFW.GLFW_MOD_SUPER) != 0;
            if (isCtrl && keyCode == GLFW.GLFW_KEY_A) {
                selectedAll = true;
                return true;
            } else if (isCtrl && keyCode == GLFW.GLFW_KEY_V) {
                String clip = mc.keyboardHandler.getClipboard();
                if (clip != null && !clip.isEmpty()) {
                    String sanitized = clip.replaceAll("[\\r\\n]", "");
                    searchQuery = selectedAll ? sanitized : (searchQuery + sanitized);
                    selectedAll = false;
                    targetCustomScroll = 0.0F;
                }
                return true;
            }

            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) {
                searchFocused = false;
                selectedAll = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (selectedAll) {
                    searchQuery = "";
                    selectedAll = false;
                } else if (!searchQuery.isEmpty()) {
                    searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                }
                targetCustomScroll = 0.0F;
                return true;
            }
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (editingItem != null && editorAnim.getTarget() == 1.0F) {
                saveAndCloseEditor();
            } else {
                close();
            }
            return true;
        }

        return false;
    }

    @Override
    public void charTyped(int codePoint) {
        if (closing) return;
        char c = (char) codePoint;

        if (editingItem != null && editorAnim.getTarget() == 1.0F && activeTextField != 0) {
            if (c >= 32 && c != 127) {
                if (selectedAll) {
                    if (activeTextField == 1) tempNameMatch = "";
                    else tempTagOrId = "";
                    selectedAll = false;
                }
                if (activeTextField == 1) {
                    tempNameMatch += c;
                } else if (activeTextField == 2) {
                    tempTagOrId += c;
                }
            }
            return;
        }

        if (searchFocused && (Character.isLetterOrDigit(codePoint) || codePoint == ' ' || codePoint == '_' || codePoint == ':')) {
            if (selectedAll) {
                searchQuery = "";
                selectedAll = false;
            }
            searchQuery += c;
            targetCustomScroll = 0.0F;
        }
    }

    @Override
    public boolean isTyping() {
        return searchFocused || activeTextField != 0 || listeningBind != null;
    }

    @Override
    public void handleScroll(double deltaY) {
        if (closing || editorAnim.getTarget() == 1.0F) return;

        if (currentTab == 4) {
            targetCustomScroll -= (float) deltaY * 26.0F;
        } else {
            targetListScroll -= (float) deltaY * 26.0F;
        }
    }
}
