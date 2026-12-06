package cr7.mentality.kitty.module.settings.render;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.math.MathUtil;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;

import java.util.Locale;


public class SliderRenderer extends SettingRenderer<SliderSetting> {
    private final Animation visualAnim = new Animation(0.0F, 0.25F);
    private final Animation scrollAnim = new Animation(0.0F, 0.18F);
    private boolean dragging;
    private boolean editing;
    private String editBuffer = "";
    private float lastX, lastY, lastW, lastH;
    private float lastValW;

    public SliderRenderer(SliderSetting setting) {
        super(setting);
        visualAnim.setValue(getPercent());
    }

    private float getPercent() {
        if (setting.getMax() <= setting.getMin()) return 0.0F;
        return (setting.getValue() - setting.getMin()) / (setting.getMax() - setting.getMin());
    }

    @Override
    public float getHeight() {
        return 20.0F * visAnim.getValue();
    }

    @Override
    public void render(float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        if (visAnim.getValue() <= 0.01F) return;

        this.lastX = x; this.lastY = y; this.lastW = width; this.lastH = height;
        float effectiveAlpha = alpha * visAnim.getValue();

        visualAnim.setTarget(getPercent());
        visualAnim.update();

        String format = "%." + setting.getDecimalPlaces() + "f";
        String valStr = editing ? editBuffer + "|" : String.format(Locale.US, format, setting.getValue());
        float valW = Fonts.SF_MEDIUM.getWidth(valStr, 9.0F);
        this.lastValW = valW;
        float valX = x + width - valW - 6.0F;

        String displayName = Localization.get(setting.getName());
        float textStartX = x + 6.0F;
        float maxTextW = Math.max(1.0F, valX - textStartX - 4.0F);
        float textW = Fonts.SF_MEDIUM.getWidth(displayName, 9.5F);
        float overflow = Math.max(0.0F, textW - maxTextW);

        boolean hovered = isHovered(mouseX, mouseY, x, y, width, height);
        scrollAnim.setTarget((hovered && overflow > 0.0F) ? 1.0F : 0.0F);
        scrollAnim.update();

        float scrollOffset = overflow * scrollAnim.getValue();
        Render2D.pushScissor(textStartX, y, maxTextW, 12.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, displayName, textStartX - scrollOffset, y + 1.0F, 9.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, effectiveAlpha));
        Render2D.popScissor();
        Fonts.drawString(Fonts.SF_MEDIUM, valStr, valX, y + 1.5F, 9.0F, editing ? ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, effectiveAlpha) : ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, effectiveAlpha * 0.85F));
        float barX = x + 6.0F;
        float barY = y + 13.0F;
        float barW = width - 12.0F;
        float barH = 2.0F;

        if (dragging) {
            if (!isLeftMouseDown()) {
                dragging = false;
            } else {
                float percent = MathUtil.clamp01((float) ((mouseX - barX) / barW));
                float newValue = setting.getMin() + (setting.getMax() - setting.getMin()) * percent;
                setting.setValue(newValue);
            }
        }

        Render2D.drawRoundedRect(barX, barY, barW, barH, 1.0F, ColorUtil.multiplyAlpha(0xFF1E202A, effectiveAlpha));

        float fillW = barW * visualAnim.getValue();
        Render2D.drawRoundedRect(barX, barY, fillW, barH, 1, ColorUtil.multiplyAlpha(Theme.getAccentColor(), effectiveAlpha));

        float thumbSize = 6.0F;
        float thumbX = barX + fillW - (thumbSize / 2.0F);
        float thumbY = barY + (barH - thumbSize) / 2.5F;
        Render2D.drawRoundedRect(thumbX, thumbY, thumbSize + 1.0F, thumbSize - 1.5f, 12, ColorUtil.multiplyAlpha(Theme.getAccentColor(), effectiveAlpha ));
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && visAnim.getValue() > 0.5F) {
            float clickW = Math.max(28.0F, lastValW + 6.0F);
            if (isHovered(mouseX, mouseY, lastX + lastW - clickW - 4.0F, lastY, clickW + 4.0F, 12.0F)) {
                editing = true;
                editBuffer = "";
                return;
            }
            if (isHovered(mouseX, mouseY, lastX + 4.0F, lastY + 8.0F, lastW - 8.0F, 12.0F)) {
                editing = false;
                dragging = true;
            }
        } else {
            editing = false;
        }
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
        this.dragging = false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaY) {
        if (visAnim.getValue() <= 0.5F) return false;
        if (!isHovered(mouseX, mouseY, lastX, lastY, lastW, lastH)) return false;
        if (Math.abs(deltaY) < 0.001) return false;
        setting.setValue(setting.getValue() + setting.getStep() * (float) Math.signum(deltaY));
        return true;
    }

    @Override
    public void keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!editing) return;
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            tryApply();
        } else if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            editing = false;
        } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !editBuffer.isEmpty()) {
            editBuffer = editBuffer.substring(0, editBuffer.length() - 1);
        }
    }

    @Override
    public void charTyped(int codePoint) {
        if (!editing) return;
        char c = (char) codePoint;
        if (Character.isDigit(c) || c == '.' || c == '-') {
            editBuffer += c;
        }
    }

    private static boolean isLeftMouseDown() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getWindow() == null) return false;
        return GLFW.glfwGetMouseButton(minecraft.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }

    private void tryApply() {
        try {
            float parsed = Float.parseFloat(editBuffer);
            setting.setValue(parsed);
        } catch (Exception ignored) {}
        editing = false;
    }
}