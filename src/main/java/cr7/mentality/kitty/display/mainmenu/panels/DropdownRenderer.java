package cr7.mentality.kitty.display.mainmenu.panels;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.math.anim.EaseAnimation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.PanelLapState;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.mainmenu.popup.impl.pupue.BindModeModal;
import cr7.mentality.kitty.display.mainmenu.tabs.PanelSections;
import cr7.mentality.kitty.display.mainmenu.tabs.PanelTab;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.sosiski.config.Configurable;
import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.stream.Collectors;

import static cr7.mentality.IMinecraft.mc;

public final class DropdownRenderer implements Configurable {

    public static DropdownRenderer INSTANCE;
    private static JsonObject cachedLayoutJson = null;

    public enum MainSection { MAIN, UI, OTHER }

    @Getter
    private MainSection activeSection = MainSection.MAIN;
    private final EaseAnimation topNavAnim = new EaseAnimation(240L, EaseAnimation.Easing.EASE_OUT_CUBIC);
    private float navPillX = 0.0F, navTargetX = 0.0F;
    private final EaseAnimation sectionFade = new EaseAnimation(220L, EaseAnimation.Easing.EASE_OUT_QUAD);
    private boolean searchOpen = false;
    private boolean searchFocused = false;
    private final EaseAnimation searchSlideAnim = new EaseAnimation(240L, EaseAnimation.Easing.EASE_OUT_CUBIC);
    private float searchScroll = 0.0F, targetSearchScroll = 0.0F, maxSearchScroll = 0.0F;
    private long lastCtrlFTime = 0L;
    private Module pendingShakeModule = null;
    private long pendingShakeTime = 0L;
    private int lastScreenWidth = -1, lastScreenHeight = -1;

    public DropdownRenderer() {
        INSTANCE = this;
        try {
            if (Client.INSTANCE != null && Client.INSTANCE.configManager != null) {
                Client.INSTANCE.configManager.register(this);
            }
        } catch (Throwable ignored) {}
    }

    public void triggerFind(PanelLapState state) {
        if (activeSection != MainSection.MAIN) return;

        lastCtrlFTime = System.currentTimeMillis();
        searchOpen = !searchOpen;
        searchFocused = searchOpen;
        if (state != null) {
            state.setSearchFocused(searchOpen);
        }
    }

    public void triggerFind() {
        triggerFind(null);
    }

    public boolean isSearchOpen() {
        return searchOpen && activeSection == MainSection.MAIN;
    }

    public void closeSearch() {
        searchOpen = false;
        searchFocused = false;
    }

    public boolean isSuppressingChar(char codePoint) {
        return System.currentTimeMillis() - lastCtrlFTime < 280L
                && (codePoint == 'f' || codePoint == 'F' || codePoint == 'а' || codePoint == 'А');
    }

    public static class CategoryColumn {
        public final Category category;
        public float defaultX, defaultY, x, y, width = 116.0F;
        public boolean dragging;
        public float dragOffsetX, dragOffsetY, scroll = 0.0F, targetScroll = 0.0F, maxScroll = 0.0F;
        public float revealY = Float.NaN;
        public int revealScreenHeight = -1;

        public final List<String> subCategories = new ArrayList<>();
        public String selectedSubCategory = "All";
        public final EaseAnimation swipeAnim = new EaseAnimation(240L, EaseAnimation.Easing.EASE_OUT_CUBIC);
        public float swipeDirection = 1.0F;
        public final EaseAnimation subPillAnim = new EaseAnimation(220L, EaseAnimation.Easing.EASE_OUT_CUBIC);
        public float curSubPillX, curSubPillY, curSubPillW, targetSubPillX, targetSubPillY, targetSubPillW;
        public boolean subPillInitialized = false;

        public CategoryColumn(Category category, float x, float y) {
            this.category = category;
            this.defaultX = this.x = x;
            this.defaultY = this.y = y;
            updateSubCategories();
            swipeAnim.animate(1.0F, 1.0F, 1L, EaseAnimation.Easing.EASE_OUT_CUBIC);
            subPillAnim.animate(1.0F, 1.0F, 1L, EaseAnimation.Easing.EASE_OUT_CUBIC);
        }

        public void updateSubCategories() {
            subCategories.clear();
            Set<String> subs = new LinkedHashSet<>();
            for (Module m : Client.INSTANCE.moduleManager.getByCategory(category)) {
                if (m.hasSubCategory() && !m.getSubCategory().trim().isEmpty()) subs.add(m.getSubCategory());
            }
            if (!subs.isEmpty()) {
                subCategories.addAll(subs);
                if (selectedSubCategory.equals("All") || !subCategories.contains(selectedSubCategory)) selectedSubCategory = subCategories.get(0);
            } else selectedSubCategory = "All";
        }

        public void update() {
            targetScroll = Math.max(0.0F, Math.min(targetScroll, maxScroll));
            scroll += (targetScroll - scroll) * 0.22F;
            if (Math.abs(targetScroll - scroll) < 0.1F) scroll = targetScroll;

            if (subPillInitialized) {
                curSubPillX += (targetSubPillX - curSubPillX) * 0.28F;
                curSubPillY += (targetSubPillY - curSubPillY) * 0.28F;
                curSubPillW += (targetSubPillW - curSubPillW) * 0.28F;
            }
        }

        public void resetPosition() {
            this.x = defaultX; this.y = defaultY;
            this.scroll = this.targetScroll = 0.0F;
        }
    }

    public static class TabWindow {
        public final PanelTab tab;
        public float defaultX, defaultY, x, y, width = 325.0F, height = 265.0F;
        public boolean open = false, dragging = false;
        public float dragOffsetX, dragOffsetY, scroll = 0.0F, targetScroll = 0.0F, maxScroll = 0.0F;

        public TabWindow(PanelTab tab, float x, float y) {
            this.tab = tab;
            this.defaultX = this.x = x;
            this.defaultY = this.y = y;
        }

        public void update() {
            targetScroll = Math.max(0.0F, Math.min(targetScroll, maxScroll));
            scroll += (targetScroll - scroll) * 0.22F;
            if (Math.abs(targetScroll - scroll) < 0.1F) scroll = targetScroll;
        }

        public void resetPosition() {
            this.x = defaultX; this.y = defaultY;
            this.scroll = this.targetScroll = 0.0F;
        }
    }

    private final List<CategoryColumn> columns = new ArrayList<>();
    private final List<TabWindow> tabWindows = new ArrayList<>();
    private boolean initialized = false;
    private float uiX = 0.0F, uiY = 62.0F, uiW = 320.0F, uiH = 300.0F;

    @FunctionalInterface
    private interface SubPillConsumer {
        void accept(int i, String name, float x, float y, float w, float h, boolean selected);
    }
    private void distributeRow(CategoryColumn col, int start, int end, float py, float gap, float availW, float fontSize, float pillH, SubPillConsumer consumer) {
        int count = end - start;
        if (count <= 0) return;
        float totalGap = (count - 1) * gap;
        float usableW = availW - totalGap;

        float[] textWidths = new float[count];
        float totalTextW = 0.0F;
        for (int i = 0; i < count; i++) {
            String name = Localization.get(col.subCategories.get(start + i));
            textWidths[i] = Fonts.SF_MEDIUM.getWidth(name, fontSize);
            totalTextW += textWidths[i];
        }

        float extra = Math.max(0.0F, (usableW - totalTextW) / (float) count);
        float curX = col.x + 3.0F;

        for (int i = 0; i < count; i++) {
            int idx = start + i;
            String sub = col.subCategories.get(idx);
            float pw = (usableW > totalTextW) ? (textWidths[i] + extra) : (usableW / (float) count);
            consumer.accept(idx, sub, curX, py, pw, pillH, col.selectedSubCategory.equalsIgnoreCase(sub));
            curX += pw + gap;
        }
    }

    private void forEachSubPill(CategoryColumn col, float headerH, SubPillConsumer consumer) {
        int count = col.subCategories.size();
        if (count == 0) return;

        float availW = col.width - 6.0F;
        float gap = 2.0F;
        boolean twoRows = count > 4;

        float fontSize = (count >= 4 || twoRows) ? 6.2F : 7.0F;
        float pillH = (count > 4) ? 12.0F : 13.0F;

        if (!twoRows) {
            distributeRow(col, 0, count, col.y + headerH, gap, availW, fontSize, pillH, consumer);
        } else {
            int half = (count + 1) / 2;
            float py1 = col.y + headerH;
            float py2 = py1 + 13.5F;
            distributeRow(col, 0, half, py1, gap, availW, fontSize, pillH, consumer);
            distributeRow(col, half, count, py2, gap, availW, fontSize, pillH, consumer);
        }
    }

    private void initLayout(int screenWidth, int screenHeight) {
        INSTANCE = this;
        columns.clear();
        tabWindows.clear();

        List<Category> cats = new ArrayList<>();
        for (Category cat : Category.values()) {
            if (cat != Category.COSMETICS) cats.add(cat);
        }
        float colW = 116.0F, gap = 8.0F;
        float totalColsW = (cats.size() * colW) + ((cats.size() - 1) * gap);
        float startX = (screenWidth - totalColsW) / 2.0F;

        for (Category cat : cats) {
            columns.add(new CategoryColumn(cat, startX, 48.0F));
            startX += colW + gap;
        }

        float winX = (screenWidth - 325.0F) / 2.0F, winY = (screenHeight - 265.0F) / 2.0F;
        for (PanelTab tab : PanelSections.windows()) {
            float offsetX = 0.0F, offsetY = 0.0F;
            switch (tab.getTab()) {
                case COSMETICS -> { offsetX = -60.0F; offsetY = 45.0F; }
                case ACCOUNTS -> { offsetX = -25.0F; offsetY = -20.0F; }
                case SETTINGS -> { offsetX = 25.0F; offsetY = 20.0F; }
                default -> { }
            }
            tabWindows.add(new TabWindow(tab, winX + offsetX, winY + offsetY));
        }

        updateNavPillTarget(screenWidth);
        navPillX = navTargetX;

        topNavAnim.animate(1.0F, 1.0F, 1L, EaseAnimation.Easing.EASE_OUT_CUBIC);
        sectionFade.animate(1.0F, 1.0F, 1L, EaseAnimation.Easing.EASE_OUT_QUAD);
        searchSlideAnim.animate(0.0F, 0.0F, 1L, EaseAnimation.Easing.EASE_OUT_CUBIC);

        lastScreenWidth = screenWidth;
        lastScreenHeight = screenHeight;
        initialized = true;

        if (cachedLayoutJson != null) applyLayoutJson(cachedLayoutJson);
    }

    private void updateNavPillTarget(int screenWidth) {
        float barX = (screenWidth - 192.0F) / 2.0F;
        navTargetX = switch (activeSection) {
            case MAIN -> barX + 3.0F;
            case UI -> barX + 53.0F;
            case OTHER -> barX + 103.0F;
        };
    }

    public void render(Minecraft mc, GuiGraphicsExtractor extractor, PanelLapState state, int screenWidth, int screenHeight, int mouseX, int mouseY, float openProgress) {
        if (!initialized) initLayout(screenWidth, screenHeight);
        else if (screenWidth != lastScreenWidth || screenHeight != lastScreenHeight) {
            lastScreenWidth = screenWidth; lastScreenHeight = screenHeight;
            updateNavPillTarget(screenWidth);
            navPillX = navTargetX;
        }

        if (activeSection != MainSection.MAIN && searchOpen) {
            closeSearch();
            state.setSearchFocused(false);
        } else if (state.isSearchFocused() && !searchOpen && activeSection == MainSection.MAIN) {
            searchOpen = true;
            searchFocused = true;
        }

        float alpha = openProgress;
        float searchTarget = (searchOpen && activeSection == MainSection.MAIN) ? 1.0F : 0.0F;
        if (searchSlideAnim.getDestination() != searchTarget) {
            searchSlideAnim.animate(searchSlideAnim.getValue(), searchTarget, searchOpen ? 220L : 200L, EaseAnimation.Easing.EASE_OUT_CUBIC);
        }

        targetSearchScroll = Math.max(0.0F, Math.min(targetSearchScroll, maxSearchScroll));
        searchScroll += (targetSearchScroll - searchScroll) * 0.24F;
        if (Math.abs(targetSearchScroll - searchScroll) < 0.1F) searchScroll = targetSearchScroll;

        if (pendingShakeModule != null && System.currentTimeMillis() >= pendingShakeTime) {
            pendingShakeModule.triggerShake();
            pendingShakeModule = null;
        }

        if (openProgress < 0.05F) {
            navPillX = navTargetX;
            sectionFade.animate(1.0F, 1.0F, 1L, EaseAnimation.Easing.EASE_OUT_QUAD);
            for (CategoryColumn col : columns) {
                if (col.subPillInitialized) {
                    col.curSubPillX = col.targetSubPillX;
                    col.curSubPillY = col.targetSubPillY;
                    col.curSubPillW = col.targetSubPillW;
                }
            }
        }

        boolean isLAltDown = GLFW.glfwGetKey(mc.getWindow().handle(), GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS;

        renderTopNavigation(screenWidth, mouseX, mouseY, alpha, openProgress);

        float secAlpha = alpha * sectionFade.getValue();
        if (activeSection == MainSection.UI) {
            renderUiSection(state, screenWidth, screenHeight, mouseX, mouseY, secAlpha);
        }

        if (activeSection == MainSection.MAIN) {
            for (CategoryColumn col : columns) {
                col.update();
                if (col.dragging && !state.isHoldActive()) {
                    col.x = mouseX - col.dragOffsetX;
                    col.y = mouseY - col.dragOffsetY;
                }
                renderCategoryColumn(col, state, screenHeight, mouseX, mouseY, secAlpha, isLAltDown, openProgress);
            }
        }

        if (activeSection == MainSection.OTHER) {
            for (TabWindow win : tabWindows) {
                if (!win.open) continue;
                win.update();
                if (win.dragging && !state.isHoldActive()) {
                    win.x = mouseX - win.dragOffsetX;
                    win.y = mouseY - win.dragOffsetY;
                }
                renderTabWindow(win, state, mouseX, mouseY, secAlpha);
            }
        }

        renderResetDragButton(screenWidth, screenHeight, mouseX, mouseY, alpha);

        if (activeSection == MainSection.MAIN && searchSlideAnim.getValue() > 0.01F) {
            renderSearchBoxAndResults(state, screenWidth, screenHeight, mouseX, mouseY, alpha);
        }
        renderTooltip(state, screenWidth, screenHeight, alpha);
    }

    private void renderTopNavigation(int screenWidth, int mouseX, int mouseY, float alpha, float openProgress) {
        float searchVal = searchSlideAnim.getValue();
        if (searchVal >= 0.99F && activeSection == MainSection.MAIN) return;

        float navAlpha = alpha * (1.0F - (activeSection == MainSection.MAIN ? searchVal : 0.0F));
        float barH = 18.0F, itemW = 50.0F, searchBtnW = 34.0F;
        float barW = (itemW * 3.0F) + searchBtnW + 8.0F;
        float barX = (screenWidth - barW) / 2.0F;
        float barY = 10.0F - (35.0F * (activeSection == MainSection.MAIN ? searchVal : 0.0F));

        Render2D.drawBlur(barX, barY, barW, barH, 6.0F, ColorUtil.multiplyAlpha(0x800C0E15, navAlpha), navAlpha);
        Render2D.drawRoundedRect(barX, barY, barW, barH, 5.0F, ColorUtil.multiplyAlpha(0x8511131C, navAlpha));

        float mX = barX + 3.0F, uX = mX + itemW, oX = uX + itemW, sX = oX + itemW + 2.0F;
        updateNavPillTarget(screenWidth);

        if (openProgress < 0.05F) navPillX = navTargetX;
        else navPillX += (navTargetX - navPillX) * 0.25F;

        Render2D.drawRoundedRect(navPillX, barY + 2.0F, itemW, barH - 4.0F, 3.5F, ColorUtil.multiplyAlpha(ColorUtil.lerp(0x35282B3D, Theme.getAccentColor(), 0.18F), navAlpha));

        Fonts.drawCenteredString(Fonts.SF_MEDIUM, Localization.get("Main"), mX + (itemW / 2.0F), barY + 4.5F, 8.0F, ColorUtil.multiplyAlpha(activeSection == MainSection.MAIN ? 0xFFFFFFFF : 0xFF8A90A2, navAlpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, Localization.get("Ui"), uX + (itemW / 2.0F), barY + 4.5F, 8.0F, ColorUtil.multiplyAlpha(activeSection == MainSection.UI ? 0xFFFFFFFF : 0xFF8A90A2, navAlpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, Localization.get("Other"), oX + (itemW / 2.0F), barY + 4.5F, 8.0F, ColorUtil.multiplyAlpha(activeSection == MainSection.OTHER ? 0xFFFFFFFF : 0xFF8A90A2, navAlpha));

        boolean canFind = activeSection == MainSection.MAIN;
        boolean searchHover = canFind && mouseX >= sX && mouseX <= sX + searchBtnW && mouseY >= barY && mouseY <= barY + barH;
        if (searchHover) Render2D.drawRoundedRect(sX, barY + 2.0F, searchBtnW, barH - 4.0F, 3.0F, ColorUtil.multiplyAlpha(0x18FFFFFF, navAlpha));
        int findColor = canFind ? (searchHover ? 0xFFFFFFFF : 0xFF8A90A2) : 0xFF4A4E5E;
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, "Find", sX + (searchBtnW / 2.0F), barY + 4.5F, 7.5F, ColorUtil.multiplyAlpha(findColor, navAlpha));

        if (activeSection == MainSection.OTHER) {
            float subBarH = 17.0F, subItemW = 60.0F;
            float subBarW = (tabWindows.size() * subItemW) + 6.0F;
            float subBarX = (screenWidth - subBarW) / 2.0F, subBarY = barY + barH + 4.0F;

            Render2D.drawBlur(subBarX, subBarY, subBarW, subBarH, 6.0F, ColorUtil.multiplyAlpha(0x800C0E15, navAlpha), navAlpha);
            Render2D.drawRoundedRect(subBarX, subBarY, subBarW, subBarH, 4.5F, ColorUtil.multiplyAlpha(0x8511131C, navAlpha));

            float curSubX = subBarX + 3.0F;
            for (TabWindow win : tabWindows) {
                boolean hovered = mouseX >= curSubX && mouseX <= curSubX + subItemW && mouseY >= subBarY && mouseY <= subBarY + subBarH;
                if (win.open) {
                    Render2D.drawRoundedRect(curSubX, subBarY + 1.5F, subItemW, subBarH - 3.0F, 3.0F, ColorUtil.multiplyAlpha(ColorUtil.lerp(0x35282B3D, Theme.getAccentColor(), 0.22F), navAlpha));
                } else if (hovered) {
                    Render2D.drawRoundedRect(curSubX, subBarY + 1.5F, subItemW, subBarH - 3.0F, 3.0F, ColorUtil.multiplyAlpha(0x15FFFFFF, navAlpha));
                }
                Fonts.drawCenteredString(Fonts.SF_MEDIUM, Localization.get(win.tab.getName()), curSubX + (subItemW / 2.0F), subBarY + 4.0F, 7.5F, ColorUtil.multiplyAlpha(win.open ? 0xFFFFFFFF : (hovered ? 0xFFCCD2E3 : 0xFF8A90A2), navAlpha));
                curSubX += subItemW;
            }
        }
    }

    private void renderSearchBoxAndResults(PanelLapState state, int screenWidth, int screenHeight, int mouseX, int mouseY, float alpha) {
        float progress = searchSlideAnim.getValue(), listAlpha = alpha * progress;
        float boxW = 194.0F, boxH = 20.0F;
        float boxX = (screenWidth - boxW) / 2.0F, boxY = 10.0F - ((1.0F - progress) * 32.0F);

        Render2D.drawBlur(boxX, boxY, boxW, boxH, 8.0F, ColorUtil.multiplyAlpha(0x950C0E15, listAlpha), listAlpha);
        Render2D.drawRoundedRect(boxX, boxY, boxW, boxH, 5.0F, ColorUtil.multiplyAlpha(0xFA12141D, listAlpha));
        Render2D.drawRoundedRect(boxX - 0.5F, boxY - 0.5F, boxW + 1.0F, boxH + 1.0F, 5.5F, ColorUtil.multiplyAlpha(0x1FFFFFFF, listAlpha));

        String query = state.getSearchQuery() != null ? state.getSearchQuery() : "";
        boolean cursor = searchFocused && (System.currentTimeMillis() / 460) % 2 == 0;

        if (query.isEmpty()) {
            Fonts.drawString(Fonts.SF_MEDIUM, "Type to search..." + (cursor ? "|" : ""), boxX + 8.0F, boxY + 5.5F, 8.0F, ColorUtil.multiplyAlpha(0xFF7E8496, listAlpha));
        } else {
            Fonts.drawString(Fonts.SF_MEDIUM, query + (cursor ? "|" : ""), boxX + 8.0F, boxY + 5.5F, 8.0F, ColorUtil.multiplyAlpha(0xFFFFFFFF, listAlpha));
        }

        float closeX = boxX + boxW - 14.0F, closeY = boxY + 6.0F;
        boolean closeHover = mouseX >= closeX - 4.0F && mouseX <= closeX + 11.0F && mouseY >= closeY - 4.0F && mouseY <= closeY + 11.0F;
        Fonts.drawIcon(IconUse.CROSS, closeX, closeY, 7.5F, ColorUtil.multiplyAlpha(closeHover ? 0xFFFFFFFF : 0xFF7E8496, listAlpha));

        if (query.trim().isEmpty()) return;

        List<Module> results = getAllMatchingModules(query);
        int count = results.size(), maxVisible = 8, visibleCount = Math.min(count, maxVisible);
        float itemH = 18.0F, dropH = (count == 0 ? itemH : visibleCount * itemH) + 4.0F, dropY = boxY + boxH + 4.0F;
        maxSearchScroll = Math.max(0.0F, (count * itemH) - (maxVisible * itemH));

        Render2D.drawBlur(boxX, dropY, boxW, dropH, 8.0F, ColorUtil.multiplyAlpha(0x950C0E15, listAlpha), listAlpha);
        Render2D.drawRoundedRect(boxX, dropY, boxW, dropH, 5.0F, ColorUtil.multiplyAlpha(0xFA12141D, listAlpha));
        Render2D.drawRoundedRect(boxX - 0.5F, dropY - 0.5F, boxW + 1.0F, dropH + 1.0F, 5.5F, ColorUtil.multiplyAlpha(0x18FFFFFF, listAlpha));

        Render2D.pushScissor(boxX, dropY + 2.0F, boxW, dropH - 4.0F);
        if (count == 0) {
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, "No modules found", boxX + (boxW / 2.0F), dropY + 5.5F, 7.5F, ColorUtil.multiplyAlpha(0xFF8A90A2, listAlpha));
        } else {
            float curItemY = dropY + 2.0F - searchScroll;
            for (Module m : results) {
                if (curItemY + itemH >= dropY && curItemY <= dropY + dropH) {
                    float btnX = boxX + 3.0F, btnW = boxW - 6.0F;
                    boolean hovered = mouseX >= btnX && mouseX <= btnX + btnW && mouseY >= curItemY && mouseY <= curItemY + itemH;
                    if (hovered) {
                        Render2D.drawRoundedRect(btnX, curItemY, btnW, itemH - 1.0F, 3.0F, ColorUtil.multiplyAlpha(0x15FFFFFF, listAlpha));
                        state.setHoveredModule(m);
                    }
                    Fonts.drawString(Fonts.SF_MEDIUM, m.getName(), btnX + 5.0F, curItemY + 4.5F, 8.0F, ColorUtil.multiplyAlpha(m.isState() ? 0xFFFFFFFF : (hovered ? 0xFFE2E6F2 : 0xFF8A90A2), listAlpha));

                    String cat = m.getCategory().getDisplayName() + (m.hasSubCategory() && !m.getSubCategory().trim().isEmpty() ? " • " + m.getSubCategory() : "");
                    Fonts.drawString(Fonts.SF_MEDIUM, cat, btnX + btnW - Fonts.SF_MEDIUM.getWidth(cat, 6.5F) - 4.0F, curItemY + 5.0F, 6.5F, ColorUtil.multiplyAlpha(0xFF6B7285, listAlpha));
                }
                curItemY += itemH;
            }
        }
        Render2D.popScissor();

        if (count > maxVisible) {
            float barTrackH = dropH - 8.0F;
            float thumbH = Math.max(10.0F, (barTrackH * (maxVisible * itemH)) / (count * itemH));
            float thumbY = dropY + 4.0F + ((barTrackH - thumbH) * (searchScroll / maxSearchScroll));
            Render2D.drawRoundedRect(boxX + boxW - 3.5F, thumbY, 1.5F, thumbH, 1.0F, ColorUtil.multiplyAlpha(0x40FFFFFF, listAlpha));
        }
    }

    private void renderCategoryColumn(CategoryColumn col, PanelLapState state, int screenHeight, int mouseX, int mouseY, float alpha, boolean isLAltDown, float openProgress) {
        List<Module> modules = getFilteredCategoryModules(col, "");
        float headerH = 20.0F;
        int subCount = col.subCategories.size();
        float subHeaderH = (subCount > 4 ? 2 : (subCount > 0 ? 1 : 0)) * 15.0F;
        float modH = 16.0F, modGap = 2.0F, contentH = 4.0F;

        for (Module m : modules) {
            m.getExpandAnim().setTarget(m.isExpanded() ? 1.0F : 0.0F);
            m.getExpandAnim().update();
            contentH += modH + (m.getExpandAnim().getValue() * ModuleRenderUtil.getSettingsTotalHeight(m)) + modGap;
        }

        float topOffset = headerH + subHeaderH;
        float visibleBodyH = visibleBodyHeight(contentH, col.y, topOffset, screenHeight);
        float totalH = topOffset + visibleBodyH;
        col.maxScroll = Math.max(0.0F, contentH - visibleBodyH);

        if (openProgress < 0.05F
                || Float.isNaN(col.revealY)
                || Math.abs(col.y - col.revealY) > 0.5F
                || col.revealScreenHeight != screenHeight) {
            col.revealY = col.y;
            col.revealScreenHeight = screenHeight;
            revealClippedExpanded(col, screenHeight, visibleBodyH);
            col.maxScroll = Math.max(0.0F, contentH - visibleBodyH);
        }

        Render2D.drawBlur(col.x, col.y, col.width, totalH, 6.0F, ColorUtil.multiplyAlpha(0x800C0E15, alpha), alpha);
        Render2D.drawRoundedRect(col.x, col.y, col.width, totalH, 6.0F, ColorUtil.multiplyAlpha(0x8511131C, alpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, Localization.get(col.category.getDisplayName()), col.x + (col.width / 2.0F), col.y + 5.5F, 8.5F, ColorUtil.multiplyAlpha(0xFFE2E6F2, alpha));

        if (subCount > 0) {
            forEachSubPill(col, headerH, (i, sub, bx, by, bw, bh, isCur) -> {
                if (isCur) {
                    col.targetSubPillX = bx;
                    col.targetSubPillY = by;
                    col.targetSubPillW = bw;
                    if (!col.subPillInitialized || openProgress < 0.05F) {
                        col.curSubPillX = bx;
                        col.curSubPillY = by;
                        col.curSubPillW = bw;
                        col.subPillInitialized = true;
                    }
                }
            });

            if (col.subPillInitialized && col.curSubPillW > 0.1F) {
                Render2D.drawRoundedRect(col.curSubPillX, col.curSubPillY, col.curSubPillW, subCount > 4 ? 12.0F : 13.0F, 2.5F, ColorUtil.multiplyAlpha(ColorUtil.lerp(0x35282B3D, Theme.getAccentColor(), 0.18F), alpha));
            }

            float fontSz = (subCount >= 4 || subCount > 4) ? 6.2F : 7.0F;
            forEachSubPill(col, headerH, (i, sub, bx, by, bw, bh, isCur) -> {
                Fonts.drawCenteredString(Fonts.SF_MEDIUM, Localization.get(sub), bx + (bw / 2.0F), by + (subCount > 4 ? 2.5F : 3.0F), fontSz, ColorUtil.multiplyAlpha(isCur ? 0xFFFFFFFF : 0xFF8A90A2, alpha));
            });
        }
        Render2D.pushScissor(col.x, col.y + topOffset, col.width, visibleBodyH);

        float swipeOffset = (1.0F - col.swipeAnim.getValue()) * (col.swipeDirection * 26.0F);
        float modAlpha = alpha * Math.max(0.05F, col.swipeAnim.getValue());
        float curY = col.y + topOffset + 2.0F - col.scroll;

        for (Module m : modules) {
            m.getBindAnim().setTarget(isLAltDown || m.isBinding() ? 1.0F : 0.0F);
            m.getBindAnim().update();

            float totalSetH = ModuleRenderUtil.getSettingsTotalHeight(m);
            float expandProgress = m.getExpandAnim().getValue();
            float fullCardH = modH + (expandProgress * totalSetH);
            float btnX = col.x + 3.0F + swipeOffset, btnW = col.width - 6.0F;

            boolean inView = curY + fullCardH >= col.y + topOffset && curY <= col.y + totalH;
            boolean hovered = inView && mouseX >= btnX && mouseX <= btnX + btnW && mouseY >= curY && mouseY <= curY + modH;

            if (hovered && !state.isHoldActive()) state.setHoveredModule(m);

            if (expandProgress > 0.01F) {
                int cardBg = ColorUtil.lerp(0x3511131C, 0x55161824, expandProgress);
                Render2D.drawRoundedRect(btnX, curY, btnW, fullCardH, 4.0F, ColorUtil.multiplyAlpha(cardBg, modAlpha));
                Render2D.drawRoundedRect(btnX - 0.5F, curY - 0.5F, btnW + 1.0F, fullCardH + 1.0F, 4.5F, ColorUtil.multiplyAlpha(0x18FFFFFF, modAlpha * expandProgress));
            }

            if (m.isState()) {
                Render2D.drawRoundedRect(btnX, curY, btnW, modH, 3.0F, ColorUtil.multiplyAlpha(ColorUtil.lerp(0x35282B3D, Theme.getAccentColor(), 0.18F), modAlpha));
            } else if (hovered) {
                Render2D.drawRoundedRect(btnX, curY, btnW, modH, 3.0F, ColorUtil.multiplyAlpha(0x12FFFFFF, modAlpha));
            }

            Fonts.drawCenteredString(Fonts.SF_MEDIUM, m.getName(), btnX + (btnW / 2.0F), curY + 4.0F, 8.0F, ColorUtil.multiplyAlpha(m.isState() ? 0xFFFFFFFF : 0xFF8A90A2, modAlpha));
            ModuleRenderUtil.renderBindBadge(m, btnX + btnW - 3.0F, curY + (modH / 2.0F), m.getBindAnim().getValue(), modAlpha);

            if (expandProgress > 0.02F) {
                ModuleRenderUtil.renderSettingsList(m, btnX, curY + modH + 1.0F, btnW, mouseX, mouseY, modAlpha * expandProgress);
            }

            curY += fullCardH + modGap;
        }

        Render2D.popScissor();
    }

    private void renderTabWindow(TabWindow win, PanelLapState state, int mouseX, int mouseY, float alpha) {
        Render2D.drawBlur(win.x, win.y, win.width, win.height, 6.0F, ColorUtil.multiplyAlpha(0x800C0E15, alpha), alpha);
        Render2D.drawRoundedRect(win.x, win.y, win.width, win.height, 6.0F, ColorUtil.multiplyAlpha(0x8511131C, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, Localization.get(win.tab.getName()), win.x + 8.0F, win.y + 5.5F, 8.5F, ColorUtil.multiplyAlpha(0xFFE2E6F2, alpha));

        float cx = win.x + win.width - 15.0F, cy = win.y + 6.0F;
        boolean ch = mouseX >= cx - 3.0F && mouseX <= cx + 11.0F && mouseY >= cy - 3.0F && mouseY <= cy + 11.0F;
        Fonts.drawIcon(IconUse.CROSS, cx, cy, 8.0F, ColorUtil.multiplyAlpha(ch ? Theme.getAccentColor() : 0xFF8A90A2, alpha));

        float bx = win.x + 4.0F, by = win.y + 22.0F, bw = win.width - 8.0F, bh = win.height - 26.0F;
        float oldScroll = state.getScrollOffset();
        state.setScrollOffset(win.scroll);

        Render2D.pushScissor(bx, by, bw, bh);
        win.tab.render(state, bx, by, bw, bh, mouseX, mouseY, alpha);
        Render2D.popScissor();

        win.maxScroll = state.getMaxScroll();
        state.setScrollOffset(oldScroll);
    }

    private void renderResetDragButton(int screenWidth, int screenHeight, int mouseX, int mouseY, float alpha) {
        float btnW = 68.0F, btnH = 17.0F, btnX = screenWidth - btnW - 10.0F, btnY = screenHeight - btnH - 10.0F;
        boolean h = mouseX >= btnX && mouseX <= btnX + btnW && mouseY >= btnY && mouseY <= btnY + btnH;

        Render2D.drawBlur(btnX, btnY, btnW, btnH, 5.0F, ColorUtil.multiplyAlpha(0x800C0E15, alpha), alpha);
        Render2D.drawRoundedRect(btnX, btnY, btnW, btnH, 4.0F, ColorUtil.multiplyAlpha(h ? ColorUtil.lerp(0x35282B3D, Theme.getAccentColor(), 0.20F) : 0x8511131C, alpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, "Reset Drag", btnX + (btnW / 2.0F), btnY + 4.5F, 7.0F, ColorUtil.multiplyAlpha(h ? 0xFFFFFFFF : 0xFF8A90A2, alpha));
    }

    private void renderTooltip(PanelLapState state, int screenWidth, int screenHeight, float alpha) {
        Module hovered = state.getHoveredModule();
        if (hovered == null) return;

        String desc = hovered.hasDescription() ? hovered.getDescription() : hovered.getName();
        String subTip = "[L-Alt] Binds • [R-Click] Settings";
        float tipW = Math.max(Fonts.SF_MEDIUM.getWidth(desc, 7.5F), Fonts.SF_MEDIUM.getWidth(subTip, 6.5F)) + 14.0F, tipH = 22.0F;
        float tipX = (screenWidth - tipW) / 2.0F, tipY = screenHeight - tipH - 10.0F;

        Render2D.drawBlur(tipX, tipY, tipW, tipH, 5.0F, ColorUtil.multiplyAlpha(0x800C0E15, alpha), alpha);
        Render2D.drawRoundedRect(tipX, tipY, tipW, tipH, 4.5F, ColorUtil.multiplyAlpha(0x8511131C, alpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, desc, tipX + (tipW / 2.0F), tipY + 3.5F, 7.5F, ColorUtil.multiplyAlpha(0xFFE2E6F2, alpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, subTip, tipX + (tipW / 2.0F), tipY + 12.0F, 6.5F, ColorUtil.multiplyAlpha(0xFF7E8496, alpha));
    }

    public boolean handleMouseButton(PanelLapState state, int mouseX, int mouseY, int button, int action) {
        if (action == GLFW.GLFW_RELEASE) {
            for (CategoryColumn col : columns) col.dragging = false;
            for (TabWindow win : tabWindows) { win.dragging = false; win.tab.mouseReleased(mouseX, mouseY, button); }
            PanelTab uiTab = PanelSections.get(PanelLapState.Tab.INTERFACE);
            if (uiTab != null) uiTab.mouseReleased(mouseX, mouseY, button);
            for (Module m : Client.INSTANCE.moduleManager.getModules()) {
                if (m.isExpanded()) for (SettingRenderer<?> sr : m.getSettingRenderers()) sr.mouseReleased(mouseX, mouseY, button);
            }
            return true;
        }

        if (action != GLFW.GLFW_PRESS) return true;
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        if (activeSection == MainSection.MAIN && searchSlideAnim.getValue() > 0.1F) {
            float boxW = 194.0F, boxH = 20.0F, boxX = (screenWidth - boxW) / 2.0F;
            float curBoxY = 10.0F - ((1.0F - searchSlideAnim.getValue()) * 32.0F);

            if (mouseX >= boxX + boxW - 19.0F && mouseX <= boxX + boxW - 1.0F && mouseY >= curBoxY + 1.0F && mouseY <= curBoxY + 19.0F) {
                if (state.getSearchQuery() != null && !state.getSearchQuery().isEmpty()) {
                    state.setSearchQuery("");
                } else {
                    closeSearch();
                    state.setSearchFocused(false);
                }
                return true;
            }

            if (mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= curBoxY && mouseY <= curBoxY + boxH) {
                searchFocused = true;
                state.setSearchFocused(true);
                return true;
            }

            String query = state.getSearchQuery();
            if (query != null && !query.trim().isEmpty()) {
                List<Module> results = getAllMatchingModules(query);
                float itemH = 18.0F, dropY = curBoxY + boxH + 4.0F;
                float dropH = (results.isEmpty() ? itemH : Math.min(results.size(), 8) * itemH) + 4.0F;

                if (mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= dropY && mouseY <= dropY + dropH) {
                    float curItemY = dropY + 2.0F - searchScroll;
                    for (Module m : results) {
                        if (mouseY >= curItemY && mouseY <= curItemY + itemH) {
                            jumpToModule(colByCategory(m.getCategory()), m, state, button);
                            return true;
                        }
                        curItemY += itemH;
                    }
                    return true;
                }
            }
            closeSearch();
            state.setSearchFocused(false);
        }

        if (mouseX >= screenWidth - 78.0F && mouseX <= screenWidth - 10.0F && mouseY >= screenHeight - 27.0F && mouseY <= screenHeight - 10.0F) {
            columns.forEach(CategoryColumn::resetPosition);
            tabWindows.forEach(TabWindow::resetPosition);
            return true;
        }

        float barW = 192.0F, barX = (screenWidth - barW) / 2.0F;
        if (searchSlideAnim.getValue() < 0.2F && mouseX >= barX && mouseX <= barX + barW && mouseY >= 10.0F && mouseY <= 28.0F) {
            if (mouseX <= barX + 53.0F) {
                if (activeSection != MainSection.MAIN) {
                    activeSection = MainSection.MAIN;
                    sectionFade.animate(0.2F, 1.0F, 220L, EaseAnimation.Easing.EASE_OUT_QUAD);
                }
            } else if (mouseX <= barX + 103.0F) {
                if (activeSection != MainSection.UI) {
                    activeSection = MainSection.UI;
                    closeSearch();
                    state.setSearchFocused(false);
                    state.resetScroll();
                    sectionFade.animate(0.2F, 1.0F, 220L, EaseAnimation.Easing.EASE_OUT_QUAD);
                }
            } else if (mouseX <= barX + 153.0F) {
                if (activeSection != MainSection.OTHER) {
                    activeSection = MainSection.OTHER;
                    closeSearch();
                    state.setSearchFocused(false);
                    sectionFade.animate(0.2F, 1.0F, 220L, EaseAnimation.Easing.EASE_OUT_QUAD);
                }
            } else {
                if (activeSection == MainSection.MAIN) {
                    triggerFind(state);
                }
            }
            return true;
        }

        if (activeSection == MainSection.UI) {
            PanelTab uiTab = PanelSections.get(PanelLapState.Tab.INTERFACE);
            if (uiTab != null) {
                uiTab.mouseClicked(state, uiX + 6.0F, uiY + 24.0F, uiW - 12.0F, uiH - 28.0F,
                        mouseX, mouseY, button);
                return true;
            }
            return true;
        }

        if (activeSection == MainSection.OTHER) {
            float subBarW = (tabWindows.size() * 60.0F) + 6.0F, subBarX = (screenWidth - subBarW) / 2.0F;
            if (searchSlideAnim.getValue() < 0.2F && mouseX >= subBarX && mouseX <= subBarX + subBarW && mouseY >= 32.0F && mouseY <= 49.0F) {
                float curSubX = subBarX + 3.0F;
                for (TabWindow win : tabWindows) {
                    if (mouseX >= curSubX && mouseX <= curSubX + 60.0F) {
                        win.open = !win.open;
                        if (win.open) { preventWindowOverlap(win); win.tab.open(state); }
                        return true;
                    }
                    curSubX += 60.0F;
                }
                return true;
            }

            for (TabWindow win : tabWindows) {
                if (!win.open) continue;
                if (mouseX >= win.x + win.width - 19.0F && mouseX <= win.x + win.width - 3.0F && mouseY >= win.y + 2.0F && mouseY <= win.y + 18.0F) {
                    win.open = false; return true;
                }
                if (mouseX >= win.x && mouseX <= win.x + win.width && mouseY >= win.y && mouseY <= win.y + 20.0F) {
                    win.dragging = true; win.dragOffsetX = mouseX - win.x; win.dragOffsetY = mouseY - win.y; return true;
                }
                if (mouseX >= win.x + 4.0F && mouseX <= win.x + win.width - 4.0F && mouseY >= win.y + 22.0F && mouseY <= win.y + win.height - 4.0F) {
                    float oldScroll = state.getScrollOffset();
                    state.setScrollOffset(win.scroll);
                    boolean clicked = win.tab.mouseClicked(state, win.x + 4.0F, win.y + 22.0F, win.width - 8.0F, win.height - 26.0F, mouseX, mouseY, button);
                    state.setScrollOffset(oldScroll);
                    return clicked;
                }
            }
        }

        if (activeSection == MainSection.MAIN) {
            for (CategoryColumn col : columns) {
                float headerH = 20.0F;
                if (mouseX >= col.x && mouseX <= col.x + col.width && mouseY >= col.y && mouseY <= col.y + headerH) {
                    col.dragging = true;
                    col.dragOffsetX = mouseX - col.x;
                    col.dragOffsetY = mouseY - col.y;
                    return true;
                }

                boolean[] clickedSub = {false};
                forEachSubPill(col, headerH, (i, sub, bx, by, bw, bh, isCur) -> {
                    if (!clickedSub[0] && mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh) {
                        selectSubCategory(col, sub, i);
                        clickedSub[0] = true;
                    }
                });
                if (clickedSub[0]) return true;

                List<Module> modules = getFilteredCategoryModules(col, "");
                int subCount = col.subCategories.size();
                float subHeaderH = (subCount > 4 ? 2 : (subCount > 0 ? 1 : 0)) * 15.0F;
                float topOffset = headerH + subHeaderH;
                float modH = 16.0F, modGap = 2.0F, contentH = 4.0F;

                for (Module m : modules) {
                    contentH += modH + (m.getExpandAnim().getValue() * ModuleRenderUtil.getSettingsTotalHeight(m)) + modGap;
                }

                float visibleBodyH = visibleBodyHeight(contentH, col.y, topOffset, screenHeight);
                float minY = col.y + topOffset;
                float maxY = col.y + topOffset + visibleBodyH;

                float curY = minY + 2.0F - col.scroll;

                for (Module m : modules) {
                    float totalSetH = ModuleRenderUtil.getSettingsTotalHeight(m);
                    float expandProgress = m.getExpandAnim().getValue();
                    float btnX = col.x + 3.0F, btnW = col.width - 6.0F;

                    if (mouseY >= minY && mouseY <= maxY && mouseX >= btnX && mouseX <= btnX + btnW && mouseY >= curY && mouseY <= curY + modH) {
                        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                            m.toggle();
                        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                            if (m.getSettingRenderers().isEmpty()) {
                                m.triggerShake();
                            } else {
                                boolean expanding = !m.isExpanded();
                                m.setExpanded(expanding);
                                if (expanding) revealExpandedModule(col, m, screenHeight);
                            }
                        } else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                            PanelRefractions.openModal(new BindModeModal(m, mouseX + 12.0F, mouseY + 12.0F));
                        }
                        return true;
                    }

                    if (m.isExpanded() && expandProgress > 0.05F) {
                        if (ModuleRenderUtil.clickSettingsList(m, btnX, curY + modH + 1.0F, btnW, mouseX, mouseY, button, minY, maxY)) {
                            return true;
                        }
                    }

                    curY += modH + (expandProgress * totalSetH) + modGap;
                }
            }
        }
        return true;
    }


    private static float visibleBodyHeight(float contentH, float colY, float topOffset, int screenHeight) {
        return Math.max(1.0F, Math.min(contentH, screenHeight - colY - topOffset - 8.0F));
    }


    private void revealClippedExpanded(CategoryColumn col, int screenHeight, float visibleBodyH) {
        float modH = 16.0F, modGap = 2.0F, cursor = 4.0F;
        Module clipped = null;
        float clippedBottom = 0.0F;

        for (Module m : getFilteredCategoryModules(col, "")) {
            float cardH = modH + (m.getExpandAnim().getValue() * ModuleRenderUtil.getSettingsTotalHeight(m));
            if (m.isExpanded() && cursor + cardH > visibleBodyH - 1.0F && cursor + cardH > clippedBottom) {
                clipped = m;
                clippedBottom = cursor + cardH;
            }
            cursor += cardH + modGap;
        }

        if (clipped != null) revealExpandedModule(col, clipped, screenHeight);
    }


    private void revealExpandedModule(CategoryColumn col, Module target, int screenHeight) {
        float headerH = 20.0F;
        int subCount = col.subCategories.size();
        float subHeaderH = (subCount > 4 ? 2 : (subCount > 0 ? 1 : 0)) * 15.0F;
        float topOffset = headerH + subHeaderH;
        float modH = 16.0F, modGap = 2.0F, contentH = 4.0F;
        float targetY = -1.0F, targetH = 0.0F;

        for (Module m : getFilteredCategoryModules(col, "")) {
            float setH = ModuleRenderUtil.getSettingsTotalHeight(m);
            float expandProgress = m == target ? 1.0F : m.getExpandAnim().getValue();
            if (m == target) {
                targetY = contentH;
                targetH = modH + setH;
            }
            contentH += modH + (expandProgress * setH) + modGap;
        }
        if (targetY < 0.0F) return;

        float visibleBodyH = visibleBodyHeight(contentH, col.y, topOffset, screenHeight);
        float maxScroll = Math.max(0.0F, contentH - visibleBodyH);
        if (visibleBodyH >= targetH + 6.0F) {
            return;
        }
        col.targetScroll = Math.max(0.0F, Math.min(targetY - 2.0F, maxScroll));
    }

    private void jumpToModule(CategoryColumn col, Module m, PanelLapState state, int button) {
        if (col == null || m == null) return;
        activeSection = MainSection.MAIN;

        if (m.hasSubCategory() && !m.getSubCategory().trim().isEmpty() && col.subCategories.contains(m.getSubCategory())) {
            selectSubCategory(col, m.getSubCategory(), col.subCategories.indexOf(m.getSubCategory()));
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !m.getSettingRenderers().isEmpty()) m.setExpanded(true);

        float accY = 0.0F;
        for (Module item : getFilteredCategoryModules(col, "")) {
            if (item == m) break;
            accY += 18.0F;
        }
        col.targetScroll = Math.max(0.0F, Math.min(accY - 30.0F, col.maxScroll));

        pendingShakeModule = m;
        pendingShakeTime = System.currentTimeMillis() + 260L;
        closeSearch();
        state.setSearchFocused(false);
    }

    private CategoryColumn colByCategory(Category c) {
        for (CategoryColumn col : columns) if (col.category == c) return col;
        return null;
    }

    private void selectSubCategory(CategoryColumn col, String subName, int newIndex) {
        if (!col.selectedSubCategory.equalsIgnoreCase(subName)) {
            col.swipeDirection = (newIndex >= col.subCategories.indexOf(col.selectedSubCategory)) ? 1.0F : -1.0F;
            col.selectedSubCategory = subName;
            col.scroll = col.targetScroll = 0.0F;
            col.swipeAnim.animate(0.0F, 1.0F, 240L, EaseAnimation.Easing.EASE_OUT_CUBIC);
            col.subPillAnim.animate(0.0F, 1.0F, 220L, EaseAnimation.Easing.EASE_OUT_CUBIC);
        }
    }

    private void preventWindowOverlap(TabWindow newWin) {
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        for (TabWindow o : tabWindows) {
            if (o != newWin && o.open && Math.abs(newWin.x - o.x) < 45.0F && Math.abs(newWin.y - o.y) < 45.0F) {
                newWin.x = (o.x + 35.0F + newWin.width > sw - 10.0F) ? 20.0F : o.x + 35.0F;
                newWin.y = (o.y + 26.0F + newWin.height > sh - 20.0F) ? 50.0F : o.y + 26.0F;
            }
        }
    }

    public boolean isMouseOverGui(int mouseX, int mouseY) {
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        if (mouseX >= screenWidth - 78.0F && mouseX <= screenWidth - 10.0F
                && mouseY >= screenHeight - 27.0F && mouseY <= screenHeight - 10.0F) {
            return true;
        }

        float navW = (50.0F * 3.0F) + 34.0F + 8.0F, navX = (screenWidth - navW) / 2.0F;
        float navY = 10.0F - (35.0F * (activeSection == MainSection.MAIN ? searchSlideAnim.getValue() : 0.0F));
        if (mouseX >= navX - 4.0F && mouseX <= navX + navW + 4.0F
                && mouseY >= navY - 4.0F && mouseY <= navY + 22.0F) {
            return true;
        }

        if (activeSection == MainSection.MAIN && searchSlideAnim.getValue() > 0.1F) {
            float boxW = 194.0F, boxX = (screenWidth - boxW) / 2.0F;
            float boxY = 10.0F - ((1.0F - searchSlideAnim.getValue()) * 32.0F);
            if (mouseX >= boxX - 3.0F && mouseX <= boxX + boxW + 3.0F
                    && mouseY >= boxY - 3.0F && mouseY <= boxY + 200.0F) {
                return true;
            }
        }

        if (activeSection == MainSection.UI) {
            return mouseX >= uiX - 3.0F && mouseX <= uiX + uiW + 3.0F
                    && mouseY >= uiY - 3.0F && mouseY <= uiY + uiH + 3.0F;
        }

        if (activeSection == MainSection.OTHER) {
            float subBarW = (tabWindows.size() * 60.0F) + 6.0F, subBarX = (screenWidth - subBarW) / 2.0F;
            if (mouseX >= subBarX - 4.0F && mouseX <= subBarX + subBarW + 4.0F
                    && mouseY >= navY + 18.0F && mouseY <= navY + 39.0F) {
                return true;
            }
            for (TabWindow win : tabWindows) {
                if (!win.open) continue;
                if (mouseX >= win.x && mouseX <= win.x + win.width
                        && mouseY >= win.y && mouseY <= win.y + win.height) {
                    return true;
                }
            }
            return false;
        }

        for (CategoryColumn col : columns) {
            if (mouseX >= col.x - 2.0F && mouseX <= col.x + col.width + 2.0F
                    && mouseY >= col.y - 2.0F && mouseY <= screenHeight - 8.0F) {
                return true;
            }
        }
        return false;
    }

    public void handleScroll(PanelLapState state, double deltaY, int mouseX, int mouseY) {
        if (activeSection == MainSection.UI) {
            PanelTab uiTab = PanelSections.get(PanelLapState.Tab.INTERFACE);
            if (uiTab != null && mouseX >= uiX && mouseX <= uiX + uiW && mouseY >= uiY && mouseY <= uiY + uiH) {
                uiTab.handleScroll(state, deltaY);
            }
            return;
        }

        if (activeSection == MainSection.MAIN && searchSlideAnim.getValue() > 0.4F && state.getSearchQuery() != null && !state.getSearchQuery().trim().isEmpty()) {
            float boxX = (mc.getWindow().getGuiScaledWidth() - 194.0F) / 2.0F;
            if (mouseX >= boxX && mouseX <= boxX + 194.0F) {
                targetSearchScroll = Math.max(0.0F, Math.min(targetSearchScroll - ((float) deltaY * 18.0F), maxSearchScroll));
                return;
            }
        }

        long win = mc.getWindow().handle();
        boolean ctrl = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
        if (ctrl) {
            float sy = (float) deltaY * 18.0F;
            if (activeSection == MainSection.MAIN) columns.forEach(c -> c.y += sy);
            else tabWindows.stream().filter(w -> w.open).forEach(w -> w.y += sy);
            return;
        }

        if (activeSection == MainSection.OTHER) {
            for (TabWindow w : tabWindows) {
                if (w.open && mouseX >= w.x && mouseX <= w.x + w.width && mouseY >= w.y && mouseY <= w.y + w.height) {
                    w.targetScroll = Math.max(0.0F, Math.min(w.targetScroll - ((float) deltaY * 18.0F), w.maxScroll));
                    return;
                }
            }
        } else {
            for (CategoryColumn col : columns) {
                if (mouseX >= col.x && mouseX <= col.x + col.width && mouseY >= col.y) {
                    if (scrollExpandedSettings(col, deltaY, mouseX, mouseY)) return;
                    col.targetScroll = Math.max(0.0F, Math.min(col.targetScroll - ((float) deltaY * 18.0F), col.maxScroll));
                    return;
                }
            }
        }
    }

    private boolean scrollExpandedSettings(CategoryColumn col, double deltaY, int mouseX, int mouseY) {
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        float headerH = 20.0F;
        int subCount = col.subCategories.size();
        float subHeaderH = (subCount > 4 ? 2 : (subCount > 0 ? 1 : 0)) * 15.0F;
        float topOffset = headerH + subHeaderH;
        float modH = 16.0F, modGap = 2.0F, contentH = 4.0F;

        for (Module m : getFilteredCategoryModules(col, "")) {
            contentH += modH + (m.getExpandAnim().getValue() * ModuleRenderUtil.getSettingsTotalHeight(m)) + modGap;
        }

        float visibleBodyH = visibleBodyHeight(contentH, col.y, topOffset, screenHeight);
        float curY = col.y + topOffset + 2.0F - col.scroll;

        for (Module m : getFilteredCategoryModules(col, "")) {
            float totalSetH = ModuleRenderUtil.getSettingsTotalHeight(m);
            float expandProgress = m.getExpandAnim().getValue();
            if (m.isExpanded() && expandProgress > 0.05F) {
                float btnX = col.x + 3.0F, btnW = col.width - 6.0F;
                if (mouseX >= btnX && mouseX <= btnX + btnW
                        && mouseY >= curY + modH && mouseY <= curY + modH + totalSetH) {
                    if (ModuleRenderUtil.scrollSettingsList(m, btnX, curY + modH + 1.0F, btnW, mouseX, mouseY, deltaY)) {
                        return true;
                    }
                }
            }
            curY += modH + (expandProgress * totalSetH) + modGap;
        }
        return false;
    }

    private void renderUiSection(PanelLapState state, int screenWidth, int screenHeight,
                                 int mouseX, int mouseY, float alpha) {
        PanelTab tab = PanelSections.get(PanelLapState.Tab.INTERFACE);
        if (tab == null) return;
        state.setHoveredModule(null);

        uiW = Math.min(200.0F, screenWidth - 40.0F);
        uiH = Math.min(300.0F, screenHeight - 90.0F);
        uiX = (screenWidth - uiW) / 2.0F;

        Render2D.drawBlur(uiX, uiY, uiW, uiH, 6.0F, ColorUtil.multiplyAlpha(0x800C0E15, alpha), alpha);
        Render2D.drawRoundedRect(uiX, uiY, uiW, uiH, 6.0F, ColorUtil.multiplyAlpha(0xE611131C, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, Localization.get(tab.getName()), uiX + 8.0F, uiY + 5.5F, 8.5F,
                ColorUtil.multiplyAlpha(0xFFE2E6F2, alpha));
        Render2D.drawRect(uiX + 8.0F, uiY + 18.0F, uiW - 16.0F, 0.5F, ColorUtil.multiplyAlpha(0x18FFFFFF, alpha));

        Render2D.pushScissor(uiX, uiY + 20.0F, uiW, uiH - 24.0F);
        tab.render(state, uiX + 6.0F, uiY + 24.0F, uiW - 12.0F, uiH - 28.0F, mouseX, mouseY, alpha);
        Render2D.popScissor();
    }

    private List<Module> getAllMatchingModules(String query) {
        if (query == null || query.trim().isEmpty()) return Collections.emptyList();
        String q = query.trim().toLowerCase();
        return Client.INSTANCE.moduleManager.getModules().stream()
                .filter(m -> m.getCategory() != Category.COSMETICS && !m.isHidden())
                .filter(m -> m.getName().toLowerCase().contains(q) || m.getCategory().getDisplayName().toLowerCase().contains(q))
                .collect(Collectors.toList());
    }

    private List<Module> getFilteredCategoryModules(CategoryColumn col, String searchQuery) {
        List<Module> list = Client.INSTANCE.moduleManager.getByCategory(col.category);
        if (!col.selectedSubCategory.equalsIgnoreCase("All")) {
            list = list.stream().filter(m -> m.hasSubCategory() && m.getSubCategory().equalsIgnoreCase(col.selectedSubCategory)).collect(Collectors.toList());
        }
        String q = searchQuery.trim().toLowerCase();
        if (q.isEmpty()) return list;

        return ModuleRenderUtil.filterByQuery(list, q);
    }


    @Override public String getConfigKey() { return "dropdown_layout"; }
    @Override public JsonObject saveConfig() { return saveLayout(); }
    @Override public void loadConfig(JsonObject jsonObject) { loadLayout(jsonObject); }

    public static JsonObject saveLayout() {
        JsonObject json = new JsonObject();
        if (INSTANCE == null) return cachedLayoutJson != null ? cachedLayoutJson : json;

        json.addProperty("activeSection", INSTANCE.activeSection.name());

        JsonArray colsArray = new JsonArray();
        for (CategoryColumn col : INSTANCE.columns) {
            JsonObject o = new JsonObject();
            o.addProperty("category", col.category.name());
            o.addProperty("x", col.x); o.addProperty("y", col.y);
            o.addProperty("sub", col.selectedSubCategory);
            colsArray.add(o);
        }
        json.add("columns", colsArray);

        JsonArray winsArray = new JsonArray();
        for (TabWindow win : INSTANCE.tabWindows) {
            JsonObject o = new JsonObject();
            o.addProperty("name", win.tab.getName());
            o.addProperty("x", win.x); o.addProperty("y", win.y);
            o.addProperty("open", win.open); o.addProperty("scroll", win.targetScroll);
            winsArray.add(o);
        }
        json.add("windows", winsArray);
        return json;
    }

    public static void loadLayout(JsonObject json) {
        if (json == null) return;
        cachedLayoutJson = json;
        if (INSTANCE != null && INSTANCE.initialized) INSTANCE.applyLayoutJson(json);
    }

    public void applyLayoutJson(JsonObject json) {
        try {
            if (json.has("activeSection")) {
                try { this.activeSection = MainSection.valueOf(json.get("activeSection").getAsString()); } catch (Exception ignored) {}
            }
            if (json.has("columns") && json.get("columns").isJsonArray()) {
                for (var elem : json.getAsJsonArray("columns")) {
                    JsonObject o = elem.getAsJsonObject();
                    String cat = o.get("category").getAsString();
                    for (CategoryColumn c : columns) {
                        if (c.category.name().equalsIgnoreCase(cat)) {
                            if (o.has("x")) c.x = o.get("x").getAsFloat();
                            if (o.has("y")) c.y = o.get("y").getAsFloat();
                            if (o.has("sub")) {
                                String sub = o.get("sub").getAsString();
                                if (c.subCategories.contains(sub)) c.selectedSubCategory = sub;
                            }
                            break;
                        }
                    }
                }
            }
            if (json.has("windows") && json.get("windows").isJsonArray()) {
                for (var elem : json.getAsJsonArray("windows")) {
                    JsonObject o = elem.getAsJsonObject();
                    String name = o.get("name").getAsString();
                    for (TabWindow w : tabWindows) {
                        if (w.tab.getName().equalsIgnoreCase(name)) {
                            if (o.has("x")) w.x = o.get("x").getAsFloat();
                            if (o.has("y")) w.y = o.get("y").getAsFloat();
                            if (o.has("open")) w.open = o.get("open").getAsBoolean();
                            if (o.has("scroll")) w.scroll = w.targetScroll = o.get("scroll").getAsFloat();
                            break;
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}