package cr7.mentality.kitty.display.mainmenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.auxiliary.client.clients.TextInput;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.panels.DropdownRenderer;
import cr7.mentality.kitty.display.mainmenu.popup.impl.pupue.BindModeModal;
import cr7.mentality.kitty.display.mainmenu.tabs.CosmeticsTab;
import cr7.mentality.kitty.display.mainmenu.panels.PanelsRenderer;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.render.ClickGui;
import cr7.mentality.kitty.module.impl.render.CustomKnife;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.sosiski.account.AccountManager;

import static cr7.mentality.IMinecraft.mc;

public final class PanelLapSuperimposition {
    private final PanelsRenderer panelsRenderer = new PanelsRenderer();
    private final DropdownRenderer dropdownRenderer = new DropdownRenderer();
    private final boolean[] heldButtons = new boolean[GLFW.GLFW_MOUSE_BUTTON_LAST + 1];

    public boolean isDropdownMode() {
        return "Dropdown".equalsIgnoreCase(Theme.getModePanel());
    }

    public void render(Minecraft mc, GuiGraphicsExtractor extractor, PanelLapState state, int screenWidth, int screenHeight, int mouseX, int mouseY) {
        ClickGui clickGui = Client.INSTANCE.moduleManager.getClickGui();
        boolean isHoldDown = clickGui != null && clickGui.isHoldKeyPressed(mc.getWindow().handle());
        state.setHoldActive(isHoldDown);

        state.update();
        float openProgress = state.getOpenAnimation().getValue();
        if (openProgress <= 0.001F) return;

        if (isDropdownMode()) {
            dropdownRenderer.render(mc, extractor, state, screenWidth, screenHeight, mouseX, mouseY, openProgress);
        } else {
            panelsRenderer.render(mc, extractor, state, screenWidth, screenHeight, mouseX, mouseY, openProgress);
        }

        if (state.getActiveModal() != null) {
            state.getActiveModal().render(mouseX, mouseY, screenWidth, screenHeight, openProgress);
            if (state.getActiveModal().isFinished()) {
                state.setActiveModal(null);
            }
        }
    }

    public boolean isMouseOverGui(PanelLapState state, int mouseX, int mouseY) {
        return isDropdownMode()
                ? dropdownRenderer.isMouseOverGui(mouseX, mouseY)
                : panelsRenderer.isMouseOverGui(state, mouseX, mouseY);
    }

    public void handleScroll(PanelLapState state, double deltaY, int mouseX, int mouseY) {
        if (state.getActiveModal() != null) {
            state.getActiveModal().handleScroll(deltaY);
            return;
        }
        if (isDropdownMode()) {
            dropdownRenderer.handleScroll(state, deltaY, mouseX, mouseY);
        } else {
            panelsRenderer.handleScroll(state, deltaY, mouseX, mouseY);
        }
    }

    public boolean handleMouseButton(PanelLapState state, int mouseX, int mouseY, int button, int action) {
        if (state.getActiveModal() != null) {
            if (action == GLFW.GLFW_PRESS) {
                state.getActiveModal().mouseClicked(mouseX, mouseY, button);
            } else if (action == GLFW.GLFW_RELEASE) {
                state.getActiveModal().mouseReleased(mouseX, mouseY, button);
            }
            return true;
        }

        boolean tracked = button >= 0 && button < heldButtons.length;

        if (action == GLFW.GLFW_RELEASE) {
            boolean wasHeld = tracked && heldButtons[button];
            if (tracked) heldButtons[button] = false;
            if (isDropdownMode()) {
                dropdownRenderer.handleMouseButton(state, mouseX, mouseY, button, action);
            } else {
                panelsRenderer.handleMouseButton(state, mouseX, mouseY, button, action);
            }
            return wasHeld;
        }

        if (action != GLFW.GLFW_PRESS) {
            return tracked && heldButtons[button];
        }

        CustomKnife knife = CustomKnife.INSTANCE;
        if (knife != null && knife.isBindingInspect()) {
            knife.setInspectBind(KeyUtil.fromMouseButton(button));
            if (tracked) heldButtons[button] = true;
            return true;
        }
        for (Module m : Client.INSTANCE.moduleManager.getModules()) {
            if (m.isBinding()) {
                m.getBind().setSingle(KeyUtil.fromMouseButton(button));
                m.setBinding(false);
                PanelRefractions.openModal(new BindModeModal(m, mouseX + 10.0F, mouseY + 10.0F));
                if (tracked) heldButtons[button] = true;
                return true;
            }
        }

        boolean handled = isDropdownMode()
                ? dropdownRenderer.handleMouseButton(state, mouseX, mouseY, button, action)
                : panelsRenderer.handleMouseButton(state, mouseX, mouseY, button, action);
        if (tracked) heldButtons[button] = handled;
        return handled;
    }

    public void resetButtons() {
        java.util.Arrays.fill(heldButtons, false);
    }

    public boolean handleKey(PanelLapState state, int key, int scanCode, int modifiers) {
        if (state.getActiveModal() != null) {
            return state.getActiveModal().keyPressed(key, scanCode, modifiers);
        }

        if (state.isAccountAddOpen()) {
            if (key == GLFW.GLFW_KEY_ENTER) {
                String name = state.getAccountAddQuery().trim();
                if (!name.isEmpty()) AccountManager.getInstance().addAccount(name);
                state.setAccountAddQuery("");
                state.setAccountAddOpen(false);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                state.setAccountAddOpen(false);
                state.setAccountAddQuery("");
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                state.setAccountAddQuery(TextInput.backspace(state.getAccountAddQuery()));
                return true;
            }
            if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && key == GLFW.GLFW_KEY_V) {
                state.setAccountAddQuery(TextInput.append(state.getAccountAddQuery(),
                        TextInput.sanitizeNickname(mc.keyboardHandler.getClipboard()), 16));
                return true;
            }
            return false;
        }

        if (CosmeticsTab.INSTANCE != null
                && CosmeticsTab.INSTANCE.keyPressed(key, scanCode, modifiers)) {
            return true;
        }

        CustomKnife knife = CustomKnife.INSTANCE;
        if (knife != null && knife.isBindingInspect()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                knife.cancelInspectBind();
            } else if (key == GLFW.GLFW_KEY_DELETE) {
                knife.clearInspectBind();
            } else {
                knife.setInspectBind(key);
            }
            return true;
        }

        for (Module m : Client.INSTANCE.moduleManager.getModules()) {
            if (m.isBinding()) {
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    m.setBinding(false);
                } else if (key == GLFW.GLFW_KEY_DELETE) {
                    m.getBind().clear();
                    m.setBinding(false);
                } else {
                    m.getBind().setSingle(key);
                    m.setBinding(false);
                    int mouseX = (int) Math.round(mc.mouseHandler.getScaledXPos(mc.getWindow()));
                    int mouseY = (int) Math.round(mc.mouseHandler.getScaledYPos(mc.getWindow()));
                    PanelRefractions.openModal(new BindModeModal(m, mouseX + 10.0F, mouseY + 10.0F));
                }
                return true;
            }
        }

        boolean isCtrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 || (modifiers & GLFW.GLFW_MOD_SUPER) != 0;
        boolean isF = (key == GLFW.GLFW_KEY_F || key == 70 || scanCode == 33);

        if (isCtrl && isF) {
            if (isDropdownMode()) {
                if (dropdownRenderer.getActiveSection() != DropdownRenderer.MainSection.OTHER) {
                    dropdownRenderer.triggerFind(state);
                }
            } else if (state.getCurrentTab() == PanelLapState.Tab.CATEGORY) {
                state.setSearchFocused(true);
            }
            return true;
        }

        boolean isSearching = isDropdownMode() ? (dropdownRenderer.getActiveSection() != DropdownRenderer.MainSection.OTHER && dropdownRenderer.isSearchOpen()) : state.isSearchFocused();

        if (isSearching) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                state.setSearchFocused(false);
                if (isDropdownMode()) dropdownRenderer.closeSearch();
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER) {
                state.setSearchFocused(false);
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                state.setSearchQuery(TextInput.backspace(state.getSearchQuery()));
                state.resetScroll();
                return true;
            }
            return true;
        }

        for (Module module : Client.INSTANCE.moduleManager.getModules()) {
            if (module.isExpanded()) {
                for (SettingRenderer<?> sr : module.getSettingRenderers()) {
                    sr.keyPressed(key, scanCode, modifiers);
                }
            }
        }
        return false;
    }

    public void handleChar(PanelLapState state, int codePoint) {
        if (state.getActiveModal() != null) {
            state.getActiveModal().charTyped(codePoint);
            return;
        }

        if (state.isAccountAddOpen()) {
            state.setAccountAddQuery(TextInput.appendCodePoint(state.getAccountAddQuery(), codePoint, 16));
            return;
        }

        if (CosmeticsTab.INSTANCE != null && CosmeticsTab.INSTANCE.isTyping()) {
            CosmeticsTab.INSTANCE.charTyped(codePoint);
            return;
        }

        boolean isSearching = isDropdownMode() ? (dropdownRenderer.getActiveSection() != DropdownRenderer.MainSection.OTHER && dropdownRenderer.isSearchOpen()) : state.isSearchFocused();

        if (isSearching) {
            if (isDropdownMode() && dropdownRenderer.isSuppressingChar((char) codePoint)) {
                return;
            }
            String cur = state.getSearchQuery() != null ? state.getSearchQuery() : "";
            state.setSearchQuery(cur + (char) codePoint);
            state.resetScroll();
            return;
        }

        for (Module module : Client.INSTANCE.moduleManager.getModules()) {
            if (module.isExpanded()) {
                for (SettingRenderer<?> sr : module.getSettingRenderers()) {
                    sr.charTyped(codePoint);
                }
            }
        }
    }

    public static IconUse getCategoryIcon(Category cat) {
        return switch (cat) {
            case COMBAT -> IconUse.FIGHT;
            case MOVEMENT -> IconUse.MOVEMENT;
            case RENDER -> IconUse.RENDER;
            case UTILITY -> IconUse.MISC;
            case COSMETICS -> IconUse.PLAYER;
        };
    }
}