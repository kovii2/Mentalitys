package cr7.mentality.kitty.display.mainmenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import cr7.mentality.kitty.display.mainmenu.popup.Modal;
import cr7.mentality.kitty.module.impl.render.ClickGui;

import static cr7.mentality.IMinecraft.mc;

public final class PanelRefractions {
    private static final PanelLapState STATE = new PanelLapState();
    private static final PanelLapSuperimposition RENDERER = new PanelLapSuperimposition();

    public static boolean toggle(Minecraft mc) {
        if (STATE.isInteractive()) {
            close(mc);
            return true;
        }
        open(mc);
        return true;
    }

    public static void open(Minecraft mc) {
        if (STATE.isInteractive()) return;

        STATE.open();
        RENDERER.resetButtons();
        if (mc.mouseHandler.isMouseGrabbed()) {
            mc.mouseHandler.releaseMouse();
        }

        ClickGui.playGuiOpen();
    }

    public static boolean suspendForReload(Minecraft minecraft) {
        if (!STATE.isInteractive()) {
            return false;
        }
        STATE.suspend();
        return true;
    }

    public static void close(Minecraft mc) {
        if (!STATE.isOpen() || STATE.isClosing()) return;
        STATE.setHoldActive(false);
        STATE.beginClose();
        if (mc.level != null && mc.player != null && mc.gui.screen() == null) {
            mc.mouseHandler.grabMouse();
        }

        ClickGui.playGuiClose();
    }

    public static boolean closeTopmost() {
        if (STATE.getActiveModal() != null) {
            STATE.closeTopmostModal();
            return true;
        }
        if (STATE.isAccountAddOpen()) {
            STATE.setAccountAddOpen(false);
            STATE.setAccountAddQuery("");
            return true;
        }
        if (STATE.isSearchFocused()) {
            STATE.setSearchFocused(false);
            return true;
        }
        return false;
    }

    public static void openModal(Modal modal) {
        STATE.openModal(modal);
    }

    public static boolean isOpen() {
        return STATE.isInteractive();
    }

    public static boolean isTyping() {
        if (!STATE.isInteractive()) return false;

        if (STATE.getActiveModal() != null) {
            return STATE.getActiveModal().isTyping();
        }

        if (cr7.mentality.kitty.display.mainmenu.tabs.CosmeticsTab.INSTANCE != null
                && cr7.mentality.kitty.display.mainmenu.tabs.CosmeticsTab.INSTANCE.isTyping()) {
            return true;
        }

        return STATE.isSearchFocused() || STATE.isAccountAddOpen();
    }

    public static boolean blocksInput() {
        return STATE.isInteractive();
    }

    public static boolean isMouseOverGui(int mouseX, int mouseY) {
        if (!STATE.isInteractive()) return false;
        return RENDERER.isMouseOverGui(STATE, mouseX, mouseY);
    }

    public static boolean handleMouseButton(Minecraft mc, int button, int action) {
        if (!STATE.isInteractive()) return false;
        int mouseX = (int) Math.round(mc.mouseHandler.getScaledXPos(mc.getWindow()));
        int mouseY = (int) Math.round(mc.mouseHandler.getScaledYPos(mc.getWindow()));

        if (ClickGui.INSTANCE != null && ClickGui.INSTANCE.handlePictureMouse(mouseX, mouseY, button, action)) {
            return true;
        }

        return RENDERER.handleMouseButton(STATE, mouseX, mouseY, button, action);
    }

    public static boolean handleKey(int key, int scanCode, int modifiers) {
        return STATE.isInteractive() && RENDERER.handleKey(STATE, key, scanCode, modifiers);
    }

    public static void handleChar(int codePoint) {
        if (STATE.isInteractive()) {
            RENDERER.handleChar(STATE, codePoint);
        }
    }

    public static void handleScroll(double vertical) {
        if (!STATE.isInteractive()) return;
        int mouseX = (int) Math.round(mc.mouseHandler.getScaledXPos(mc.getWindow()));
        int mouseY = (int) Math.round(mc.mouseHandler.getScaledYPos(mc.getWindow()));
        RENDERER.handleScroll(STATE, vertical, mouseX, mouseY);
    }

    public static void render(Minecraft mc, GuiGraphicsExtractor extractor, int screenWidth, int screenHeight) {
        int mouseX = (int) Math.round(mc.mouseHandler.getScaledXPos(mc.getWindow()));
        int mouseY = (int) Math.round(mc.mouseHandler.getScaledYPos(mc.getWindow()));

        RENDERER.render(mc, extractor, STATE, screenWidth, screenHeight, mouseX, mouseY);

        if (ClickGui.INSTANCE != null) {
            ClickGui.INSTANCE.renderPicture(mouseX, mouseY, screenWidth, screenHeight);
        }
    }
}