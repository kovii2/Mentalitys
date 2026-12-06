package cr7.mentality.kitty.display.mainmenu.popup.impl.module;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import org.lwjgl.glfw.GLFW;

public final class CrosshairNameModal extends AbstractModal {
    private static final float WIDTH = 260.0F;
    private static final float HEIGHT = 104.0F;
    private static final float PAD = 12.0F;
    private static final float FIELD_H = 20.0F;
    private static final float BUTTON_H = 20.0F;
    private static final int LIMIT = 24;

    private final CrosshairEditorModal editor;
    private float x;
    private float y;

    private String input = "";
    private boolean selectAll;

    public CrosshairNameModal(CrosshairEditorModal editor) {
        super(0.16F);
        this.editor = editor;
    }

    private float fieldY() {
        return y + 34.0F;
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float progress = update();
        if (finished) return;

        this.x = Math.round((screenWidth - WIDTH) / 2.0F);
        this.y = Math.round((screenHeight - HEIGHT) / 2.0F);
        float a = alpha * progress;

        Render2D.drawBlur(x - 8.0F, y - 8.0F, WIDTH + 16.0F, HEIGHT + 16.0F, 12.0F, 10,
                ColorUtil.multiplyAlpha(0x700C0E14, a), a);
        Render2D.drawRoundedRect(x, y, WIDTH, HEIGHT, 6.0F, ColorUtil.multiplyAlpha(0xE6141620, a));

        Fonts.drawString(Fonts.SF_MEDIUM, "Название прицела", x + PAD, y + 8.0F, 9.5F,
                ColorUtil.multiplyAlpha(ColorUtil.WHITE, a));
        Fonts.drawString(Fonts.SF_MEDIUM, "Enter — сохранить", x + PAD, y + 21.0F, 7.0F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, a));

        float fy = fieldY();
        Render2D.drawRoundedRect(x + PAD, fy, WIDTH - PAD * 2.0F, FIELD_H, 3.0F,
                ColorUtil.multiplyAlpha(0xFF1B1F30, a));

        String display = input.isEmpty() ? "Название" : input;
        if ((System.currentTimeMillis() / 450) % 2 == 0) display = display + "|";
        Fonts.drawString(Fonts.SF_MEDIUM, Fonts.SF_MEDIUM.trimToWidth(display, WIDTH - PAD * 2.0F - 10.0F, 8.0F),
                x + PAD + 5.0F, fy + 5.0F, 8.0F,
                ColorUtil.multiplyAlpha(input.isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT_MAIN, a));

        float by = y + HEIGHT - BUTTON_H - 9.0F;
        float bw = (WIDTH - PAD * 2.0F - 5.0F) / 2.0F;
        drawButton(x + PAD, by, bw, BUTTON_H, "Сохранить", true,
                !input.trim().isEmpty(), inside(mouseX, mouseY, x + PAD, by, bw, BUTTON_H), a);
        drawButton(x + PAD + bw + 5.0F, by, bw, BUTTON_H, "Отмена", false,
                true, inside(mouseX, mouseY, x + PAD + bw + 5.0F, by, bw, BUTTON_H), a);
    }

    private void drawButton(float bx, float by, float bw, float bh, String label, boolean accent,
                            boolean enabled, boolean hovered, float alpha) {
        int bg;
        if (accent) {
            bg = enabled ? Theme.getAccentWithAlpha(hovered ? 120 : 80) : 0xFF1A1C26;
        } else {
            bg = hovered ? 0xFF1E2130 : 0xFF15171F;
        }
        Render2D.drawRoundedRect(bx, by, bw, bh, 3.0F, ColorUtil.multiplyAlpha(bg, alpha));
        String text = Fonts.SF_MEDIUM.trimToWidth(label, bw - 6.0F, 8.0F);
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, text, bx + bw / 2.0F, by + bh / 2.0F - 4.0F, 8.0F,
                ColorUtil.multiplyAlpha(enabled ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return true;
        if (mouseX < x || mouseX > x + WIDTH || mouseY < y || mouseY > y + HEIGHT) {
            close();
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;

        float by = y + HEIGHT - BUTTON_H - 9.0F;
        float bw = (WIDTH - PAD * 2.0F - 5.0F) / 2.0F;
        if (inside(mouseX, mouseY, x + PAD, by, bw, BUTTON_H)) {
            submit();
            return true;
        }
        if (inside(mouseX, mouseY, x + PAD + bw + 5.0F, by, bw, BUTTON_H)) {
            close();
            return true;
        }
        if (inside(mouseX, mouseY, x + PAD, fieldY(), WIDTH - PAD * 2.0F, FIELD_H)) {
            selectAll = false;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (closing) return true;
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }

        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 || (modifiers & GLFW.GLFW_MOD_SUPER) != 0;
        if (ctrl) {
            if (keyCode == GLFW.GLFW_KEY_A) {
                selectAll = !input.isEmpty();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_C) {
                if (!input.isEmpty()) mc.keyboardHandler.setClipboard(input);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_X) {
                if (!input.isEmpty()) {
                    mc.keyboardHandler.setClipboard(input);
                    input = "";
                    selectAll = false;
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_V) {
                String clipboard = mc.keyboardHandler.getClipboard();
                if (clipboard != null && !clipboard.isEmpty()) {
                    String clean = clipboard.replaceAll("[\\r\\n]", "");
                    String next = selectAll ? clean : input + clean;
                    input = next.length() > LIMIT ? next.substring(0, LIMIT) : next;
                    selectAll = false;
                }
                return true;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
            if (selectAll) {
                input = "";
                selectAll = false;
            } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !input.isEmpty()) {
                input = input.substring(0, input.length() - 1);
            }
            return true;
        }
        return true;
    }

    @Override
    public void charTyped(int codePoint) {
        if (Character.isISOControl(codePoint)) return;
        if (selectAll) {
            input = String.valueOf((char) codePoint);
            selectAll = false;
            return;
        }
        if (input.length() < LIMIT) {
            input += (char) codePoint;
        }
    }

    private void submit() {
        String name = input.trim();
        if (name.isEmpty()) return;
        editor.savePreset(name);
        close();
    }

    @Override
    public boolean isTyping() {
        return !closing;
    }

    private static boolean inside(double mouseX, double mouseY, float ix, float iy, float iw, float ih) {
        return mouseX >= ix && mouseX <= ix + iw && mouseY >= iy && mouseY <= iy + ih;
    }
}
