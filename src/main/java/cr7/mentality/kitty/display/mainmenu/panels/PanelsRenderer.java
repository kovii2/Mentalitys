package cr7.mentality.kitty.display.mainmenu.panels;

import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.PanelLapState;
import cr7.mentality.kitty.display.mainmenu.PanelLapSuperimposition;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.mainmenu.popup.ModuleSettingsModal;
import cr7.mentality.kitty.display.mainmenu.tabs.AccountsTab;
import cr7.mentality.kitty.display.mainmenu.tabs.AutoBuyTab;
import cr7.mentality.kitty.display.mainmenu.tabs.CosmeticsTab;
import cr7.mentality.kitty.display.mainmenu.tabs.PanelTab;
import cr7.mentality.kitty.display.mainmenu.tabs.SettingsTab;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.stream.Collectors;

import static cr7.mentality.IMinecraft.mc;

public final class PanelsRenderer {
    private boolean dragging;
    private float dragOffsetX, dragOffsetY;
    private static final int CARD_BG_INACTIVE = 0xFF111218;
    private static final int CARD_BG_ACTIVE_BASE = 0xFF181A26;
    private static final Identifier NYA_IMAGE = Identifier.fromNamespaceAndPath("mentality", "images/ui/nya.png");
    private String lastAppliedMode = "";

    private final List<PanelTab> customTabs = List.of(new CosmeticsTab(), new AutoBuyTab(), new AccountsTab(), new SettingsTab());

    private PanelTab getActiveTab(PanelLapState state) {
        for (PanelTab tab : customTabs) {
            if (tab.getTab() == state.getCurrentTab()) return tab;
        }
        return null;
    }

    private static class LayoutCard {
        final boolean isGroup;
        final String groupName;
        final List<Module> modules = new ArrayList<>();
        final Module singleModule;

        LayoutCard(Module singleModule) {
            this.isGroup = false;
            this.groupName = null;
            this.singleModule = singleModule;
            this.modules.add(singleModule);
        }

        LayoutCard(String groupName, List<Module> groupModules) {
            this.isGroup = true;
            this.groupName = groupName;
            this.singleModule = null;
            this.modules.addAll(groupModules);
        }
    }

    private List<LayoutCard> buildLayoutCards(PanelLapState state) {
        List<Module> list = getFilteredModules(state);
        List<LayoutCard> cards = new ArrayList<>();
        Map<String, List<Module>> grouped = new LinkedHashMap<>();

        for (Module m : list) {
            if (m.hasSubCategory()) grouped.computeIfAbsent(m.getSubCategory(), k -> new ArrayList<>()).add(m);
            else cards.add(new LayoutCard(m));
        }
        grouped.forEach((key, val) -> cards.add(0, new LayoutCard(key, val)));
        return cards;
    }


    @FunctionalInterface
    private interface CardConsumer {
        void accept(LayoutCard card, float x, float y, float width, float height);
    }

    private void forEachCard(PanelLapState state, float startX, float startY, float totalWidth, boolean isSearching, CardConsumer consumer) {
        int columns = 2;
        float colGap = 5.0F;
        float colWidth = (totalWidth - ((columns - 1) * colGap)) / (float) columns;
        float baseCardH = 22.5F;
        float currentScroll = state.getScrollOffset();

        float[] colYs = new float[columns];
        Arrays.fill(colYs, startY - currentScroll);

        for (LayoutCard card : buildLayoutCards(state)) {
            int targetCol = (colYs[1] < colYs[0]) ? 1 : 0;
            float cardX = startX + (targetCol * (colWidth + colGap));
            float cardY = colYs[targetCol];
            float cardH;

            if (!card.isGroup) {
                float totalSetH = ModuleRenderUtil.getSettingsTotalHeight(card.singleModule);
                cardH = baseCardH + (card.singleModule.getExpandAnim().getValue() * (totalSetH + 2.0F));
            } else {
                Animation subAnim = state.getSubCategoryAnim(card.groupName);
                float expand = isSearching ? 1.0F : subAnim.getValue();
                cardH = baseCardH + (((card.modules.size() * 17.5F) + 3.0F) * expand);
            }

            consumer.accept(card, cardX, cardY, colWidth, cardH);
            colYs[targetCol] += cardH + 4.0F;
        }

        float totalContentH = Math.max(colYs[0], colYs[1]) + currentScroll - startY;
        state.setMaxScroll(Math.max(0.0F, totalContentH - 240.0F + 10.0F));
    }

    public void render(Minecraft mc, GuiGraphicsExtractor extractor, PanelLapState state, int screenWidth, int screenHeight, int mouseX, int mouseY, float openProgress) {
        String mode = Theme.getModePanel();
        float targetW = mode.equals("Mode 2") ? 450.0F : 410.0F;
        float targetH = mode.equals("Mode 2") ? 285.0F : 255.0F;

        if (!mode.equals(lastAppliedMode) || !state.isPositionInitialized()) {
            state.setPanelWidth(targetW);
            state.setPanelHeight(targetH);
            state.setPanelX((screenWidth - targetW) / 2.0F);
            state.setPanelY((screenHeight - targetH) / 2.0F);
            state.setPositionInitialized(true);
            lastAppliedMode = mode;
        }

        if (dragging && !state.isHoldActive()) {
            state.setPanelX(mouseX - dragOffsetX);
            state.setPanelY(mouseY - dragOffsetY);
        }

        float x = state.getPanelX(), y = state.getPanelY(), w = state.getPanelWidth(), h = state.getPanelHeight();
        float centerX = x + (w / 2.0F), centerY = y + (h / 2.0F);
        float scale = 0.94F + (0.06F * openProgress);

        extractor.pose().pushMatrix();
        extractor.pose().translate(centerX, centerY);
        extractor.pose().scale(scale, scale);
        extractor.pose().translate(-centerX, -centerY);

        float holdProgress = state.getHoldAnim().getValue();
        float mainGuiAlpha = openProgress * (1.0F - holdProgress);

        if (mainGuiAlpha > 0.01F) {
            renderDescription(state, centerX, y - 18.0F, mainGuiAlpha);
            int accent1 = Theme.getAccentColor(0);
            int accent2 = Theme.getColorMode().equals("2 Colors") ? Theme.getAccentColor(500) : accent1;
            float panelAlpha = 0.65F * mainGuiAlpha;

            int col1 = ColorUtil.multiplyAlpha(ColorUtil.lerp(0xFF141620, accent1, 0.14F), panelAlpha);
            int col2 = ColorUtil.multiplyAlpha(ColorUtil.lerp(0xFF0B0C10, accent2, 0.14F), panelAlpha);

            Render2D.drawBlur(x, y, w, h, 10.0F, col2, mainGuiAlpha);
            Render2D.drawGradientRound(x, y, w, h, 8.0F, col1, col1, col2, col2);

            renderSidebar(state, x, y, h, mainGuiAlpha, mode);
            renderSearchAndHints(state, centerX, y + h + 6, mainGuiAlpha);
        }

        float sideW = mode.equals("Mode 2") ? 88.0F : 80.0F;
        float contentX = x + sideW + 8.0F, contentY = y + 18.0F;
        float contentW = w - sideW - 16.0F, contentH = h - 26.0F;

        float catProgress = state.getCategoryAnim().getValue();
        float contentAlpha = openProgress * catProgress;
        float slideY = (1.0F - catProgress) * (state.getCategoryDirection() * 12.0F);

        state.setHoveredModule(null);
        Render2D.pushScissor(contentX, contentY, contentW, contentH);

        PanelTab currentTab = getActiveTab(state);
        if (currentTab != null) {
            if (mainGuiAlpha > 0.01F) currentTab.render(state, contentX, contentY + slideY, contentW, contentH, mouseX, mouseY, contentAlpha * (1.0F - holdProgress));
        } else {
            renderModules(state, contentX, contentY + slideY, contentW, contentH, mouseX, mouseY, contentAlpha);
        }

        Render2D.popScissor();
        extractor.pose().popMatrix();
    }

    private void renderSidebar(PanelLapState state, float x, float y, float h, float alpha, String mode) {
        float sideW = mode.equals("Mode 2") ? 88.0F : 80.0F;
        Render2D.drawRect(x + sideW, y + 10, 1.0F, h - 20, ColorUtil.multiplyAlpha(0xFFFFFFFF, 0.04F * alpha));

        float catY = y + 12.0F;
        if (mode.equals("Mode 2")) {
            Render2D.drawTexture(NYA_IMAGE, x + (sideW - 38.0F) / 2.0F, y + 10.0F, 38.0F, 38.0F, ColorUtil.multiplyAlpha(0xFFFFFFFF, alpha));
            catY = y + 58.0F;
        }

        for (Category category : Category.values()) {
            if (category == Category.COSMETICS) continue;
            boolean active = state.getCurrentTab() == PanelLapState.Tab.CATEGORY && category == state.getCurrentCategory();
            if (active) Render2D.drawRoundedRect(x + 5, catY, sideW - 10, 19, 3.5F, ColorUtil.multiplyAlpha(Theme.getAccentWithAlpha(40), alpha));
            int col = active ? Theme.getAccentColor() : Theme.TEXT_MUTED;
            Fonts.drawIcon(PanelLapSuperimposition.getCategoryIcon(category), x + 9, catY + 4.0F, 10.0F, ColorUtil.multiplyAlpha(col, alpha));
            Fonts.drawString(Fonts.SF_MEDIUM, Localization.get(category.getDisplayName()), x + 23, catY + 4.5F, 10.0F, ColorUtil.multiplyAlpha(active ? Theme.TEXT_MAIN : Theme.TEXT_MUTED, alpha));
            catY += 21.5F;
        }

        for (PanelTab tab : customTabs) {
            boolean active = state.getCurrentTab() == tab.getTab();
            if (active) Render2D.drawRoundedRect(x + 5, catY, sideW - 10, 19, 3.5F, ColorUtil.multiplyAlpha(Theme.getAccentWithAlpha(40), alpha));
            int col = active ? Theme.getAccentColor() : Theme.TEXT_MUTED;
            Fonts.drawIcon(tab.getIcon(), x + 9, catY + 4.5F, 10.0F, ColorUtil.multiplyAlpha(col, alpha));
            Fonts.drawString(Fonts.SF_MEDIUM, Localization.get(tab.getName()), x + 23, catY + 4.5F, 10.0F, ColorUtil.multiplyAlpha(active ? Theme.TEXT_MAIN : Theme.TEXT_MUTED, alpha));
            catY += 21.5F;
        }
    }

    private void renderModules(PanelLapState state, float startX, float startY, float totalWidth, float totalHeight, int mouseX, int mouseY, float alpha) {
        boolean isLAltDown = GLFW.glfwGetKey(mc.getWindow().handle(), GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS;
        boolean isSearching = !state.getSearchQuery().trim().isEmpty();

        forEachCard(state, startX, startY, totalWidth, isSearching, (card, cardX, cardY, colW, cardH) -> {
            if (!card.isGroup) {
                renderSingleModuleCard(card.singleModule, cardX, cardY, colW, cardH, startY, totalHeight, mouseX, mouseY, alpha, isLAltDown, state);
            } else {
                renderGroupCard(card, cardX, cardY, colW, cardH, startY, totalHeight, mouseX, mouseY, alpha, isLAltDown, isSearching, state);
            }
        });
    }

    private void renderSingleModuleCard(Module module, float cardX, float cardY, float colW, float cardH, float startY, float totalHeight, int mouseX, int mouseY, float alpha, boolean isLAltDown, PanelLapState state) {
        module.updatePosition(cardX, cardY);
        float modX = module.getPosXAnim().getValue() + module.getShakeOffset();
        float modY = module.getPosYAnim().getValue();

        module.getExpandAnim().setTarget(module.isExpanded() ? 1.0F : 0.0F);
        module.getExpandAnim().update();
        module.getBindAnim().setTarget(isLAltDown || module.isBinding() ? 1.0F : 0.0F);
        module.getBindAnim().update();

        boolean inVisibleArea = mouseY >= startY && mouseY <= startY + totalHeight;
        boolean hovered = inVisibleArea && mouseX >= modX && mouseX <= modX + colW && mouseY >= modY && mouseY <= modY + cardH;

        if (hovered && !state.isHoldActive()) {
            if (module.hasDescription()) state.setHoveredModule(module);
            else module.triggerShake();
        }

        float modAlpha = state.isHoldActive() ? state.getOpenAnimation().getValue() : alpha;
        int activeCardBg = ColorUtil.lerp(CARD_BG_ACTIVE_BASE, Theme.getAccentColor(), 0.18F);
        int cardBg = module.isState() ? activeCardBg : CARD_BG_INACTIVE;
        float cardAlpha = module.isState() ? 0.65F : 0.45F;

        if (state.isHoldActive()) {
            Render2D.drawBlur(modX, modY, colW, cardH, 10.0F, 0x880C0D14, modAlpha);
            Render2D.drawRoundedOutline(modX, modY, colW, cardH, 4.0F, 1.0F, ColorUtil.multiplyAlpha(Theme.getAccentColor(), modAlpha * 0.8F));
            cardBg = 0xEE11131C; cardAlpha = 0.95F;
        }

        Render2D.drawRoundedRect(modX, modY, colW, cardH, 4.0F, ColorUtil.multiplyAlpha(cardBg, modAlpha * cardAlpha));
        float expandProgress = module.getExpandAnim().getValue();
        if (expandProgress > 0.01F) {
            Render2D.drawRoundedOutline(modX, modY, colW, cardH, 4.0F, 1.0F, ColorUtil.multiplyAlpha(Theme.getAccentColor(), 0.28F * expandProgress * modAlpha));
        }

        Fonts.drawString(Fonts.SF_MEDIUM, module.getName(), modX + 6.5F, modY + 6.0F, 9.0F, ColorUtil.multiplyAlpha(module.isState() ? Theme.TEXT_MAIN : Theme.TEXT_MUTED, modAlpha));
        ModuleRenderUtil.renderBindBadge(module, modX + colW - 5.0F, modY + 11.0F, module.getBindAnim().getValue(), modAlpha);

        if (expandProgress > 0.02F) {
            ModuleRenderUtil.renderSettingsList(module, modX + 2, modY + 22.5F, colW - 4, mouseX, mouseY, modAlpha * expandProgress);
        }
    }

    private void renderGroupCard(LayoutCard card, float cardX, float cardY, float colW, float cardH, float startY, float totalHeight, int mouseX, int mouseY, float alpha, boolean isLAltDown, boolean isSearching, PanelLapState state) {
        Animation subAnim = state.getSubCategoryAnim(card.groupName);
        subAnim.setTarget((state.isSubCategoryCollapsed(card.groupName) && !isSearching) ? 0.0F : 1.0F);
        subAnim.update();
        float expandProgress = subAnim.getValue();

        Render2D.drawRoundedRect(cardX, cardY, colW, cardH, 4.0F, ColorUtil.multiplyAlpha(CARD_BG_INACTIVE, alpha * 0.45F));
        Fonts.drawString(Fonts.SF_MEDIUM, Localization.get(card.groupName), cardX + 6.5F, cardY + 6.0F, 9.0F, ColorUtil.multiplyAlpha(0xFF7D8296, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, expandProgress > 0.5F ? "-" : "+", cardX + colW - 12.0F, cardY + 6.0F, 8.5F, ColorUtil.multiplyAlpha(0xFF7D8296, alpha * 0.70F));

        if (expandProgress > 0.01F) {
            Render2D.drawRect(cardX + 6.0F, cardY + 21.5F, colW - 12.0F, 0.5F, ColorUtil.multiplyAlpha(0x10FFFFFF, alpha * expandProgress));
            Render2D.pushScissor(cardX, cardY + 22.5F, colW, Math.max(1.0F, (card.modules.size() * 17.5F + 3.0F) * expandProgress));

            float curRowY = cardY + 23.5F;
            for (Module mod : card.modules) {
                mod.getBindAnim().setTarget(isLAltDown || mod.isBinding() ? 1.0F : 0.0F);
                mod.getBindAnim().update();

                boolean inVisible = mouseY >= startY && mouseY <= startY + totalHeight;
                boolean rowHover = inVisible && mouseX >= cardX && mouseX <= cardX + colW && mouseY >= curRowY && mouseY <= curRowY + 17.5F;

                if (rowHover) {
                    Render2D.drawRoundedRect(cardX + 2.0F, curRowY, colW - 4.0F, 17.5F, 2.5F, ColorUtil.multiplyAlpha(0x10FFFFFF, alpha * expandProgress));
                    if (mod.hasDescription()) state.setHoveredModule(mod);
                }

                Fonts.drawString(Fonts.SF_MEDIUM, mod.getName(), cardX + 7.0F, curRowY + 4.0F, 8.5F, ColorUtil.multiplyAlpha(mod.isState() ? 0xFFFFFFFF : 0xFF787C8D, alpha * expandProgress));

                boolean hasSettings = !mod.getSettingRenderers().isEmpty();
                if (hasSettings) {
                    float arrowX = cardX + colW - 12.0F;
                    boolean arrowHover = inVisible && mouseX >= arrowX - 4.0F && mouseX <= arrowX + 10.0F && mouseY >= curRowY && mouseY <= curRowY + 17.5F;
                    Fonts.drawString(Fonts.Sf_Da, "›", arrowX, curRowY + 2.5F, 10.5F, ColorUtil.multiplyAlpha(arrowHover ? Theme.getAccentColor() : 0xFF65697A, alpha * expandProgress));
                }

                ModuleRenderUtil.renderBindBadge(mod, cardX + colW - (hasSettings ? 16.0F : 6.0F), curRowY + 8.7F, mod.getBindAnim().getValue(), alpha * expandProgress);
                curRowY += 17.5F;
            }
            Render2D.popScissor();
        }
    }

    private void renderDescription(PanelLapState state, float centerX, float targetY, float alpha) {
        float descProgress = state.getDescAnim().getValue();
        if (descProgress <= 0.01F || state.getLastDescription().isEmpty()) return;

        float effectiveAlpha = alpha * descProgress;
        float slideOffset = (1.0F - descProgress) * 4.0F;
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, Localization.get(state.getLastDescription()), centerX, targetY - slideOffset + 3.0F, 9.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, effectiveAlpha));
    }

    private void renderSearchAndHints(PanelLapState state, float centerX, float startY, float alpha) {
        float currentW = state.getSearchWidthAnim().getValue();
        float searchH = 15.0F;
        float drawX = centerX - (currentW / 2.0F);

        if (currentW > 4.0F) {
            Render2D.drawBlur(drawX, startY, currentW, searchH, 6.0F, ColorUtil.multiplyAlpha(0xFF0C0D14, alpha * 0.7F), alpha);
            Render2D.drawRoundedRect(drawX, startY, currentW, searchH, 3.5F, ColorUtil.multiplyAlpha(state.isSearchFocused() ? 0xCC0E1018 : 0x880E1018, alpha));
            Fonts.drawIcon(IconUse.SEARCH, drawX + 5, startY + 3.0F, 8.5F, ColorUtil.multiplyAlpha(state.isSearchFocused() ? Theme.getAccentColor() : Theme.TEXT_MUTED, alpha));
            Fonts.drawString(Fonts.SF_MEDIUM, state.getSearchQuery() + (state.isSearchFocused() ? "|" : ""), drawX + 17, startY + 2.0F, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));
        } else {
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, Localization.get("Ctrl + F to Search"), centerX, startY + 2.5F, 8.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha * 0.95F));
        }
        String hint = (state.getCurrentTab() == PanelLapState.Tab.ACCOUNTS) ? Localization.get("Double click to select & relogin") : Localization.get("Hold Left Alt to inspect");
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, hint, centerX, startY + 17.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha * 0.85F));
    }

    public void handleScroll(PanelLapState state, double deltaY, int mouseX, int mouseY) {
        float sideW = Theme.getModePanel().equals("Mode 2") ? 88.0F : 80.0F;
        if (mouseX >= state.getPanelX() + sideW && mouseX <= state.getPanelX() + state.getPanelWidth() && mouseY >= state.getPanelY() && mouseY <= state.getPanelY() + state.getPanelHeight()) {
            PanelTab currentTab = getActiveTab(state);
            if (currentTab != null) currentTab.handleScroll(state, deltaY);
            else state.scroll((float) deltaY * 18.0F);
        }
    }

    public boolean handleMouseButton(PanelLapState state, int mouseX, int mouseY, int button, int action) {
        float x = state.getPanelX(), y = state.getPanelY(), w = state.getPanelWidth(), h = state.getPanelHeight();

        if (action == GLFW.GLFW_RELEASE) {
            dragging = false;
            PanelTab currentTab = getActiveTab(state);
            if (currentTab != null) currentTab.mouseReleased(mouseX, mouseY, button);
            for (Module m : Client.INSTANCE.moduleManager.getModules()) {
                if (m.isExpanded()) for (SettingRenderer<?> sr : m.getSettingRenderers()) sr.mouseReleased(mouseX, mouseY, button);
            }
            return true;
        }

        if (action != GLFW.GLFW_PRESS) return true;

        float sideW = Theme.getModePanel().equals("Mode 2") ? 88.0F : 80.0F;

        if (!state.isHoldActive() && mouseX >= x + sideW && mouseX <= x + w && mouseY >= y && mouseY <= y + 16) {
            dragging = true;
            dragOffsetX = mouseX - x;
            dragOffsetY = mouseY - y;
            return true;
        }

        float catY = Theme.getModePanel().equals("Mode 2") ? (y + 58.0F) : (y + 12.0F);

        for (Category category : Category.values()) {
            if (category == Category.COSMETICS) continue;
            if (mouseX >= x + 5 && mouseX <= x + sideW - 5 && mouseY >= catY && mouseY <= catY + 19) {
                state.switchCategory(category);
                return true;
            }
            catY += 21.5F;
        }

        for (PanelTab tab : customTabs) {
            if (mouseX >= x + 5 && mouseX <= x + sideW - 5 && mouseY >= catY && mouseY <= catY + 19) {
                tab.open(state);
                return true;
            }
            catY += 21.5F;
        }

        float centerX = x + (w / 2.0F);
        float curW = Math.max(80.0F, state.getSearchWidthAnim().getValue());
        state.setSearchFocused(mouseX >= centerX - (curW / 2.0F) && mouseX <= centerX + (curW / 2.0F) && mouseY >= y + h + 6 && mouseY <= y + h + 21);

        float cXStart = x + sideW + 8.0F, cXEnd = x + w - 8.0F, cYStart = y + 18.0F, cYEnd = y + h - 8.0F;
        if (mouseY < cYStart || mouseY > cYEnd || mouseX < cXStart || mouseX > cXEnd) return true;

        PanelTab currentTab = getActiveTab(state);
        if (currentTab != null) return currentTab.mouseClicked(state, cXStart, cYStart, cXEnd - cXStart, cYEnd - cYStart, mouseX, mouseY, button);

        boolean[] handled = {false};
        boolean isSearching = !state.getSearchQuery().trim().isEmpty();

        forEachCard(state, cXStart, cYStart, cXEnd - cXStart, isSearching, (card, cardX, cardY, colW, cardH) -> {
            if (handled[0]) return;

            if (!card.isGroup) {
                Module m = card.singleModule;
                float modX = m.getPosXAnim().getValue() + m.getShakeOffset();
                float modY = m.getPosYAnim().getValue();

                if (mouseX >= modX && mouseX <= modX + colW && mouseY >= modY && mouseY <= modY + 22.5F) {
                    if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) m.toggle();
                    else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                        if (m.getSettingRenderers().isEmpty()) m.triggerShake();
                        else m.setExpanded(!m.isExpanded());
                    } else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) m.setBinding(true);
                    handled[0] = true;
                    return;
                }

                if (m.isExpanded() && mouseX >= modX && mouseX <= modX + colW) {
                    if (ModuleRenderUtil.clickSettingsList(m, modX + 2, modY + 22.5F, colW - 4, mouseX, mouseY, button, cYStart, cYEnd)) {
                        handled[0] = true;
                    }
                }
            } else {
                if (mouseX >= cardX && mouseX <= cardX + colW && mouseY >= cardY && mouseY <= cardY + 22.5F) {
                    state.toggleSubCategory(card.groupName);
                    handled[0] = true;
                    return;
                }

                float curRowY = cardY + 23.5F;
                for (Module mod : card.modules) {
                    if (mouseY >= curRowY && mouseY <= curRowY + 17.5F && mouseX >= cardX && mouseX <= cardX + colW) {
                        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                            mod.setBinding(true);
                        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT || (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && mouseX >= cardX + colW - 16.0F)) {
                            if (!mod.getSettingRenderers().isEmpty()) {
                                float popupX = (cardX + colW + 8.0F > x + w + 100.0F) ? (cardX - 172.0F) : (cardX + colW + 6.0F);
                                PanelRefractions.openModal(new ModuleSettingsModal(mod, popupX, curRowY - 6.0F));
                            } else mod.triggerShake();
                        } else if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                            mod.toggle();
                        }
                        handled[0] = true;
                        return;
                    }
                    curRowY += 17.5F;
                }
            }
        });

        return true;
    }

    private List<Module> getFilteredModules(PanelLapState state) {
        String query = state.getSearchQuery().trim().toLowerCase();
        if (query.isEmpty()) return Client.INSTANCE.moduleManager.getByCategory(state.getCurrentCategory());
        List<Module> pool = Client.INSTANCE.moduleManager.getModules().stream()
                .filter(m -> m.getCategory() != Category.COSMETICS)
                .collect(Collectors.toList());
        return ModuleRenderUtil.filterByQuery(pool, query);
    }
}