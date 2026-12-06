package cr7.mentality.kitty.display.mainmenu.popup.impl.pupue;

import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import org.lwjgl.glfw.GLFW;
import com.mojang.blaze3d.vertex.PoseStack;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.BindMode;
import cr7.mentality.kitty.module.settings.impl.BindSetting;

public class BindModeModal extends AbstractModal {
    private static final float WIDTH = 102.0F;
    private static final float HEADER_H = 15.0F;
    private static final float FIELD_H = 16.0F;
    private static final float ROW_H = 15.0F;
    private static final float PAD = 5.0F;
    private static final float GAP = 4.0F;

    private final Module module;
    private float x, y;
    private final float height = HEADER_H + FIELD_H + GAP + ROW_H + PAD;

    private boolean listening;

    public BindModeModal(Module module, float spawnX, float spawnY) {
        super(0.16F);
        this.module = module;
        this.x = spawnX;
        this.y = spawnY;
    }

    private float fieldY() {
        return y + HEADER_H;
    }

    private float rowY() {
        return fieldY() + FIELD_H + GAP;
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float progress = update();
        if (finished) return;

        float eased = (float) (1.0 - Math.pow(1.0 - progress, 3));

        if (x + WIDTH > screenWidth - 8.0F) x = screenWidth - WIDTH - 8.0F;
        if (y + height > screenHeight - 8.0F) y = screenHeight - height - 8.0F;
        if (x < 8.0F) x = 8.0F;
        if (y < 8.0F) y = 8.0F;

        float effectiveAlpha = alpha * eased;
        float scale = 0.92F + (0.08F * eased);
        float centerX = x + (WIDTH / 2.0F);
        float centerY = y + (height / 2.0F);

        PoseStack pose = new PoseStack();
        pose.pushPose();
        pose.translate(centerX, centerY, 0.0F);
        pose.scale(scale, scale, 1.0F);
        pose.translate(-centerX, -centerY, 0.0F);

        int accent = Theme.getAccentColor();
        BindSetting bind = module.getBind();

        Render2D.drawBlur(x, y, WIDTH, height, 10.0F, 10, ColorUtil.multiplyAlpha(0x600C0E14, effectiveAlpha), effectiveAlpha);
        Render2D.drawRoundedRect(x, y, WIDTH, height, 10.0F, ColorUtil.multiplyAlpha(0xC4141620, effectiveAlpha));

        Fonts.drawString(Fonts.SF_MEDIUM, "BIND", x + PAD + 1.0F, y + 4.5F, 7.5F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, effectiveAlpha));

        boolean closeHover = mouseX >= x + WIDTH - 15.0F && mouseX <= x + WIDTH - 3.0F && mouseY >= y + 2.0F && mouseY <= y + 14.0F;
        Fonts.drawIcon(IconUse.CROSS, x + WIDTH - 14.0F, y + 4.0F, 8.0F,
                ColorUtil.multiplyAlpha(closeHover ? 0xFFFFFFFF : Theme.TEXT_MUTED, effectiveAlpha));

        Render2D.drawRect(x + 5.0F, y + HEADER_H - 2.0F, WIDTH - 10.0F, 0.5F, ColorUtil.multiplyAlpha(0x18FFFFFF, effectiveAlpha));

        float fx = x + PAD;
        float fw = WIDTH - PAD * 2.0F;
        boolean fieldHover = mouseX >= fx && mouseX <= fx + fw && mouseY >= fieldY() && mouseY <= fieldY() + FIELD_H;

        int fieldBg = listening ? ColorUtil.withAlpha(accent, 60) : (fieldHover ? 0xFF232634 : 0xFF1C1E26);
        Render2D.drawRoundedRect(fx, fieldY(), fw, FIELD_H, 3.0F, ColorUtil.multiplyAlpha(fieldBg, effectiveAlpha));
        if (listening) {
            Render2D.drawRoundedOutline(fx, fieldY(), fw, FIELD_H, 3.0F, 1.0F, ColorUtil.multiplyAlpha(accent, effectiveAlpha * 0.8F));
        }

        String fieldText;
        if (listening) {
            int dots = (int) ((System.currentTimeMillis() / 220L) % 3L) + 1;
            fieldText = ".".repeat(dots);
        } else {
            fieldText = bind.isBound() ? bind.getDisplayValue() : "NONE";
        }
        int fieldTextColor = listening ? 0xFFFFFFFF : (bind.isBound() ? Theme.TEXT_MAIN : Theme.TEXT_MUTED);
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, fieldText, fx + (fw / 2.0F), fieldY() + 4.0F, 8.0F,
                ColorUtil.multiplyAlpha(fieldTextColor, effectiveAlpha));

        BindMode current = bind.getMode(0, BindMode.TOGGLE);
        float btnW = (fw - GAP) / 2.0F;
        drawModeButton(BindMode.TOGGLE, BindMode.TOGGLE.displayName(), fx, rowY(), btnW, current, mouseX, mouseY, effectiveAlpha, accent);
        drawModeButton(BindMode.HOLD, BindMode.HOLD.displayName(), fx + btnW + GAP, rowY(), btnW, current, mouseX, mouseY, effectiveAlpha, accent);

        pose.popPose();
    }

    private void drawModeButton(BindMode mode, String label, float btnX, float btnY, float btnW, BindMode current,
                                int mouseX, int mouseY, float alpha, int accent) {
        boolean hovered = mouseX >= btnX && mouseX <= btnX + btnW && mouseY >= btnY && mouseY <= btnY + ROW_H;
        boolean selected = mode == current;

        int bg = selected ? ColorUtil.withAlpha(accent, 200) : (hovered ? 0xFF232634 : 0xFF1C1E26);
        Render2D.drawRoundedRect(btnX, btnY, btnW, ROW_H, 3.0F, ColorUtil.multiplyAlpha(bg, alpha));

        int textColor = selected ? 0xFFFFFFFF : (hovered ? Theme.TEXT_MAIN : Theme.TEXT_MUTED);
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, label, btnX + (btnW / 2.0F), btnY + 4.0F, 7.5F,
                ColorUtil.multiplyAlpha(textColor, alpha));
    }

    private boolean inside(double mouseX, double mouseY) {
        return mouseX >= x && mouseX <= x + WIDTH && mouseY >= y && mouseY <= y + height;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return false;

        if (!inside(mouseX, mouseY)) {
            closing = true;
            return false;
        }

        BindSetting bind = module.getBind();

        if (listening) {
            bind.setSingle(BindSetting.mouse(button));
            listening = false;
            return true;
        }

        if (mouseX >= x + WIDTH - 15.0F && mouseX <= x + WIDTH - 3.0F && mouseY >= y + 2.0F && mouseY <= y + 14.0F) {
            closing = true;
            return true;
        }

        float fx = x + PAD;
        float fw = WIDTH - PAD * 2.0F;
        if (mouseX >= fx && mouseX <= fx + fw && mouseY >= fieldY() && mouseY <= fieldY() + FIELD_H) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                listening = true;
            } else {
                bind.setSingle(BindSetting.mouse(button));
            }
            return true;
        }

        float btnW = (fw - GAP) / 2.0F;
        if (mouseY >= rowY() && mouseY <= rowY() + ROW_H) {
            if (mouseX >= fx && mouseX <= fx + btnW) {
                bind.setAllModes(BindMode.TOGGLE);
            } else if (mouseX >= fx + btnW + GAP && mouseX <= fx + fw) {
                bind.setAllModes(BindMode.HOLD);
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (listening) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                listening = false;
                return true;
            }
            BindSetting bind = module.getBind();
            if (keyCode == GLFW.GLFW_KEY_DELETE) {
                bind.clear();
            } else {
                bind.setSingle(keyCode);
            }
            listening = false;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
