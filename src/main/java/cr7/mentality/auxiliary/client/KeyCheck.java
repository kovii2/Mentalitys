package cr7.mentality.auxiliary.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.IMinecraft;


public final class KeyCheck implements IMinecraft {

    private static final KeyCheck INSTANCE = new KeyCheck();

    public static boolean isPressed(KeyMapping keyMapping) {
        if (keyMapping == null) return false;
        InputConstants.Key key = InputConstants.getKey(keyMapping.saveString());
        long handle = INSTANCE.hwindow();

        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(handle, key.getValue()) == GLFW.GLFW_PRESS;
        } else {
            return GLFW.glfwGetKey(handle, key.getValue()) == GLFW.GLFW_PRESS;
        }
    }
}