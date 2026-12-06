package cr7.mentality.kitty.display.mainmenu;

import cr7.mentality.enjoy.event.list.*;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.Client;
import cr7.mentality.IMinecraft;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.*;
import cr7.mentality.kitty.module.impl.render.ClickGui;


public final class PanelKeyBoardHandler implements IMinecraft {

    @EventTarget(priority = 1000)
    public void onKeyboardInput(KeyboardInputEvent event) {
        if (event.getKey() == GLFW.GLFW_KEY_F11) return;

        ClickGui clickGui = Client.INSTANCE.moduleManager.getClickGui();
        boolean isGuiKey = clickGui != null && clickGui.getBind().matches(event.getKey());

        if (clickGui != null && !clickGui.getBind().isBound() && event.getKey() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            isGuiKey = true;
        }

        if (event.getAction() == GLFW.GLFW_PRESS && isGuiKey) {
            if (PanelRefractions.toggle(mc)) {
                event.cancel();
                return;
            }
        }

        if (!PanelRefractions.isOpen()) {
            if (screen() == null && (event.getAction() == GLFW.GLFW_PRESS || event.getAction() == GLFW.GLFW_RELEASE)) {
                Client.INSTANCE.moduleManager.onKey(event.getKey(), event.getAction());
            }
            return;
        }

        boolean pressOrRepeat = event.getAction() == GLFW.GLFW_PRESS || event.getAction() == GLFW.GLFW_REPEAT;

        if (pressOrRepeat) {
            if (PanelRefractions.handleKey(event.getKey(), event.getScanCode(), event.getModifiers())) {
                event.cancel();
                return;
            }

            if (event.getKey() == GLFW.GLFW_KEY_ESCAPE) {
                if (PanelRefractions.closeTopmost()) {
                    event.cancel();
                    return;
                }

                PanelRefractions.close(mc);
                event.cancel();
                return;
            }
        }

        if (PanelRefractions.isTyping()) {
            if (event.getAction() != GLFW.GLFW_RELEASE) {
                event.cancel();
            }
        }
    }

    @EventTarget(priority = 1000)
    public void onCharacterInput(CharacterInputEvent event) {
        if (PanelRefractions.isOpen()) {
            PanelRefractions.handleChar(event.getCodePoint());
            if (PanelRefractions.isTyping()) {
                event.cancel();
            }
        }
    }

    @EventTarget(priority = 1000)
    public void onMouseInput(MouseInputEvent event) {
        ClickGui clickGui = Client.INSTANCE.moduleManager.getClickGui();
        boolean isGuiMouse = clickGui != null && clickGui.getBind().matchesMouse(event.getButton());

        if (isGuiMouse && event.getAction() == GLFW.GLFW_PRESS) {
            if (PanelRefractions.toggle(mc)) {
                event.cancel();
                return;
            }
        }

        if (!PanelRefractions.isOpen()) {
            if (screen() == null && (event.getAction() == GLFW.GLFW_PRESS || event.getAction() == GLFW.GLFW_RELEASE)) {
                Client.INSTANCE.moduleManager.onMouse(event.getButton(), event.getAction());
            }
            return;
        }

        PanelRefractions.handleMouseButton(mc, event.getButton(), event.getAction());
        event.cancel();
    }

    @EventTarget(priority = 1000)
    public void onScreenKey(ScreenKeyEvent event) {
        if (PanelRefractions.isTyping()) event.cancel();
    }

    @EventTarget(priority = 1000)
    public void onScreenMouseButton(ScreenMouseButtonEvent event) {
        if (PanelRefractions.isOpen()) event.cancel();
    }
}