package cr7.mentality.kitty.module.settings.render;

import org.lwjgl.glfw.GLFW;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.TextSetting;


public class TextRenderer extends SettingRenderer<TextSetting> {
    private final Animation focusAnim = new Animation(0.0F, 0.2F);
    private final Animation scrollAnim = new Animation(0.0F, 0.18F);
    private boolean editing = false;
    private boolean selectedAll = false;
    private String editBuffer = "";
    private float lastX, lastY, lastW, lastH;

    public TextRenderer(TextSetting setting) {
        super(setting);
    }

    @Override
    public float getHeight() {
        return 22.0F * visAnim.getValue();
    }

    @Override
    public void render(float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        if (visAnim.getValue() <= 0.01F) return;

        this.lastX = x; this.lastY = y; this.lastW = width; this.lastH = height;
        float effectiveAlpha = alpha * visAnim.getValue();

        focusAnim.setTarget(editing ? 1.0F : 0.0F);
        focusAnim.update();

        String displayName = Localization.get(setting.getName());
        float textStartX = x + 6.0F;
        float boxW = Math.min(105.0F, width * 0.52F);
        float boxH = 13.5F;
        float boxX = x + width - boxW - 6.0F;
        float boxY = y + (height - boxH) / 2.0F;

        float maxLabelW = Math.max(1.0F, boxX - textStartX - 5.0F);
        float labelW = Fonts.SF_MEDIUM.getWidth(displayName, 9.0F);
        float overflow = Math.max(0.0F, labelW - maxLabelW);

        boolean hovered = isHovered(mouseX, mouseY, x, y, width, height);
        scrollAnim.setTarget((hovered && overflow > 0.0F) ? 1.0F : 0.0F);
        scrollAnim.update();

        float scrollOffset = overflow * scrollAnim.getValue();

        Render2D.pushScissor(textStartX, y, maxLabelW, height);
        Fonts.drawString(Fonts.SF_MEDIUM, displayName, textStartX - scrollOffset, y + (height - 9.0F) / 2.0F, 9.0F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, effectiveAlpha));
        Render2D.popScissor();

        int boxBg = ColorUtil.multiplyAlpha(0xFF161822, effectiveAlpha);
        int borderCol = ColorUtil.lerp(ColorUtil.rgba(255, 255, 255, 15), Theme.getAccentColor(), focusAnim.getValue());
        borderCol = ColorUtil.multiplyAlpha(borderCol, effectiveAlpha);

        Render2D.drawRoundedRect(boxX, boxY, boxW, boxH, 2.5F, boxBg);

        String currentText = editing ? editBuffer : setting.getValue();
        boolean empty = currentText.isEmpty();
        String renderText = empty && !editing ? setting.getPlaceholder() : currentText;

        if (editing && !selectedAll) {
            Render2D.drawRoundedRect(boxX, boxY, boxW, boxH, 2.5F, ColorUtil.multiplyAlpha(Theme.getAccentColor(),alpha*0.4f));
            boolean cursorVisible = (System.currentTimeMillis() % 900) < 450;
            renderText = editBuffer + (cursorVisible ? "|" : "");
        }

        int textCol = (empty && !editing)
                ? ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, effectiveAlpha * 0.65F)
                : ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, effectiveAlpha);

        float textX = boxX + 4.5F;
        float textY = boxY + (boxH - 8.5F) / 2.0F ;

        Render2D.pushScissor(boxX + 2.0F, boxY, boxW - 4.0F, boxH);
        float renderedW = Fonts.SF_MEDIUM.getWidth(renderText, 8.5F);
        float offsetX = (editing && renderedW > boxW - 8.0F) ? (boxW - 8.0F - renderedW) : 0.0F;

        if (editing && selectedAll && !editBuffer.isEmpty()) {
            float selW = Fonts.SF_MEDIUM.getWidth(editBuffer, 8.5F);
            int selBg = ColorUtil.multiplyAlpha(Theme.getAccentColor(), effectiveAlpha * 0.45F);
            Render2D.drawRoundedRect(textX + offsetX - 1.0F, textY - 1.0F, selW + 2.0F, 10.5F, 1.5F, selBg);
        }

        Fonts.drawString(Fonts.SF_MEDIUM, renderText, textX + offsetX, textY, 8.5F, textCol);
        Render2D.popScissor();
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && visAnim.getValue() > 0.5F) {
            float boxW = Math.min(105.0F, lastW * 0.52F);
            float boxX = lastX + lastW - boxW - 6.0F;
            float boxY = lastY + (lastH - 13.5F) / 2.0F;

            if (isHovered(mouseX, mouseY, boxX, boxY, boxW, 13.5F)) {
                if (!editing) {
                    editing = true;
                    editBuffer = setting.getValue();
                }
                selectedAll = false;
                return;
            }
        }

        if (editing) {
            apply();
        }
    }

    @Override
    public void keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!editing) return;

        boolean isCtrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 || (modifiers & GLFW.GLFW_MOD_SUPER) != 0;

        if (isCtrl) {
            if (keyCode == GLFW.GLFW_KEY_A) {
                if (!editBuffer.isEmpty()) {
                    selectedAll = true;
                }
                return;
            }
            else if (keyCode == GLFW.GLFW_KEY_C) {
                if (!editBuffer.isEmpty()) {
                    IMinecraft.mc.keyboardHandler.setClipboard(editBuffer);
                }
                return;
            }
            else if (keyCode == GLFW.GLFW_KEY_X) {
                if (!editBuffer.isEmpty()) {
                    IMinecraft.mc.keyboardHandler.setClipboard(editBuffer);
                    editBuffer = "";
                    selectedAll = false;
                }
                return;
            }
            else if (keyCode == GLFW.GLFW_KEY_V) {
                String clip = IMinecraft.mc.keyboardHandler.getClipboard();
                if (clip != null && !clip.isEmpty()) {
                    String sanitized = clip.replaceAll("[\\r\\n]", "");
                    if (selectedAll) {
                        editBuffer = sanitized;
                        selectedAll = false;
                    } else {
                        editBuffer += sanitized;
                    }
                }
                return;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            apply();
        } else if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (selectedAll) {
                selectedAll = false;
            } else {
                editing = false;
            }
        } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
            if (selectedAll) {
                editBuffer = "";
                selectedAll = false;
            } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !editBuffer.isEmpty()) {
                editBuffer = editBuffer.substring(0, editBuffer.length() - 1);
            }
        } else if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT) {
            selectedAll = false;
        }
    }

    @Override
    public void charTyped(int codePoint) {
        if (!editing) return;
        char c = (char) codePoint;
        if (c >= 32 && c != 127) {
            if (selectedAll) {
                editBuffer = "";
                selectedAll = false;
            }
            editBuffer += c;
        }
    }

    private void apply() {
        setting.setValue(editBuffer.trim());
        editing = false;
        selectedAll = false;
    }
}