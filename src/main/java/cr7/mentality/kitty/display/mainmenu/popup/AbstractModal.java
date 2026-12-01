package cr7.mentality.kitty.display.mainmenu.popup;

import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.math.Animation;
import lombok.Getter;
import org.lwjgl.glfw.GLFW;


public abstract class AbstractModal implements Modal, IMinecraft {
    private final Animation openAnim;
    @Getter
    protected boolean closing;
    protected boolean finished;

    protected AbstractModal() {
        this(0.22F);
    }

    protected AbstractModal(float speed) {
        if (speed > 0.0F) {
            this.openAnim = new Animation(0.0F, speed);
            this.openAnim.setValue(0.0F);
        } else {
            this.openAnim = null;
        }
    }

    protected float update() {
        if (openAnim == null) {
            if (closing) finished = true;
            return closing ? 0.0F : 1.0F;
        }
        openAnim.setTarget(closing ? 0.0F : 1.0F);
        openAnim.update();
        float value = openAnim.getValue();
        if (closing && value <= 0.01F) {
            finished = true;
        }
        return value;
    }

    protected float progress() {
        return openAnim == null ? 1.0F : openAnim.getValue();
    }

    protected float tick(float alpha) {
        return alpha * update();
    }

    public void close() {
        if (closing) return;
        closing = true;
        if (openAnim == null) {
            finished = true;
        }
    }

    @Override
    public boolean isFinished() {
        return finished;
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
    }

    @Override
    public void charTyped(int codePoint) {
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return false;
    }
}
