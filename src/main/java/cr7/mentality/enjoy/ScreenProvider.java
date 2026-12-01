package cr7.mentality.enjoy;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import cr7.mentality.IMinecraft;


public interface ScreenProvider extends IMinecraft {
    default Screen currentScreen() {
        return screen();
    }
    default AbstractContainerScreen<?> containerScreen() {
        return currentScreen() instanceof AbstractContainerScreen<?> containerScreen ? containerScreen : null;
    }
}
