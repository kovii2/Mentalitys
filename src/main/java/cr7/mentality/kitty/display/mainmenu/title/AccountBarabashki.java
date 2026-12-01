package cr7.mentality.kitty.display.mainmenu.title;

import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Skins;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.render.IsometricPlayerRenderer;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.kitty.sosiski.account.AccountManager;
import lombok.Getter;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class AccountBarabashki implements IMinecraft {


    @Getter
    private boolean open = false;
    private final Animation modalAnim = new Animation(0.0F, 0.16F);
    private String inputQuery = "";
    private boolean inputFocused = false;
    private boolean selectAll = false;
    private float accountScroll = 0.0F;
    private float maxAccountScroll = 0.0F;
    private String selectedAccount = null;
    private float previewYaw = -0.35F;
    private boolean previewRotating = false;
    private float lastPreviewMouseX = 0.0F;

    public void open() {
        this.open = true;
        this.inputQuery = "";
        this.inputFocused = false;
        this.selectAll = false;
        this.previewRotating = false;
        if (this.selectedAccount == null && mc.getUser() != null) {
            this.selectedAccount = mc.getUser().getName();
        }
    }

    public void close() {
        this.open = false;
        this.inputFocused = false;
        this.selectAll = false;
        this.previewRotating = false;
    }

    public float getAnimValue() {
        return this.modalAnim.getValue();
    }

    public void update() {
        this.modalAnim.setTarget(this.open ? 1.0F : 0.0F);
        this.modalAnim.update();
    }

    public void render(int screenWidth, int screenHeight, int mouseX, int mouseY, float globalAlpha) {
        update();

        float anim = this.modalAnim.getValue() * globalAlpha;
        if (anim <= 0.005F) return;

        if (this.previewRotating) {
            boolean isMouseDown = KeyUtil.isKeyDown(KeyUtil.fromMouseButton(GLFW.GLFW_MOUSE_BUTTON_LEFT));
            if (isMouseDown) {
                float dx = (float) mouseX - this.lastPreviewMouseX;
                this.previewYaw += dx * 0.02F;
                this.lastPreviewMouseX = (float) mouseX;
            } else {
                this.previewRotating = false;
            }
        }

        int themeAccent = Theme.getAccentColor();
        if (themeAccent == 0) themeAccent = 0xFF5B7EFF;

        Render2D.drawRect(0, 0, screenWidth, screenHeight, ColorUtil.multiplyAlpha(0xAA000000, anim));

        float modalW = 460.0F;
        float modalH = 320.0F;
        float modalX = (screenWidth - modalW) / 2.0F;
        float modalY = (screenHeight - modalH) / 2.0F;
            int a = ColorUtil.interpolateColor(themeAccent,Theme.BG_COLOR,0.1f);
         Render2D.drawShadow(modalX, modalY, modalW, modalH, 10, 20, ColorUtil.multiplyAlpha(a, anim * 0.18F));
       // Render2D.drawRoundedRect(modalX, modalY, modalW, modalH, 8.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, anim));
        Render2D.drawBlur(modalX,modalY,modalW,modalH,1,20,ColorUtil.multiplyAlpha(Theme.DIVIDER_COLOR,anim*0.18f),1);
        Fonts.drawString(Fonts.SF_MEDIUM, "Аки букаки", modalX + 16.0F, modalY + 12.0F, 11.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, anim));

        float closeX = modalX + modalW - 22.0F;
        float closeY = modalY + 11.0F;
        boolean closeHover = mouseX >= closeX - 2 && mouseX <= closeX + 12 && mouseY >= closeY - 2 && mouseY <= closeY + 12;
        Fonts.drawIcon(IconUse.CROSS, closeX, closeY, 10.0F, ColorUtil.multiplyAlpha(closeHover ? 0xFFEF4444 : Theme.TEXT_MUTED, anim));

        float contentY = modalY + 34.0F;
        float colH = modalH - 46.0F;

        float col1X = modalX + 14.0F;
        float col1W = 220.0F;
        renderAccountsColumn(col1X, contentY, col1W, colH, mouseX, mouseY, anim, themeAccent);

        Render2D.drawRect(col1X + col1W + 12.0F, contentY + 4.0F, 1.0F, colH - 8.0F, ColorUtil.multiplyAlpha(0x20FFFFFF, anim));

        float col2X = col1X + col1W + 24.0F;
        float col2W = modalW - (col2X - modalX) - 14.0F;
        renderPlayerColumn(col2X, contentY, col2W, colH, mouseX, mouseY, anim, themeAccent);
    }

    private void renderAccountsColumn(float x, float y, float w, float h, int mouseX, int mouseY, float alpha, int accent) {
        float inputY = y + 14.0F;
        float inputH = 22.0F;
        float addBtnW = 24.0F;
        float fieldW = w - addBtnW - 4.0F;

        Render2D.drawRoundedRect(x, inputY, fieldW, inputH, 4.0F, ColorUtil.multiplyAlpha(0x401E2230, alpha));
        if (inputFocused) {
            Render2D.drawRoundedOutline(x, inputY, fieldW, inputH, 4.0F, 1.0F, ColorUtil.multiplyAlpha(accent, alpha));
        }

        float addBtnX = x + fieldW + 4.0F;
        boolean addBtnHover = mouseX >= addBtnX && mouseX <= addBtnX + addBtnW && mouseY >= inputY && mouseY <= inputY + inputH;
        Render2D.drawRoundedRect(addBtnX, inputY, addBtnW, inputH, 4.0F,
                ColorUtil.multiplyAlpha(addBtnHover ? accent : Theme.BG_ELEMENT, alpha));
        Render2D.drawRoundedOutline(addBtnX, inputY, addBtnW, inputH, 4.0F, 0.8F,
                ColorUtil.multiplyAlpha(accent, 0.4F * alpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, "+", addBtnX + addBtnW / 2.0F, inputY + 3.5f, 12,
                ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));

        float textX = x + 6.0F;
        float textY = inputY + 6.5F;
        float fontSize = 8.5F;

        if (inputQuery.isEmpty() && !inputFocused) {
            Fonts.drawString(Fonts.SF_MEDIUM, "Введите никнейм", textX, textY, fontSize, ColorUtil.multiplyAlpha(0xFF65687A, alpha));
        } else {
            float textWidth = Fonts.SF_MEDIUM.getWidth(inputQuery, fontSize);

            if (this.selectAll && !this.inputQuery.isEmpty()) {
                Render2D.drawRoundedRect(textX - 2.0F, inputY + 3.0F, textWidth + 4.0F, inputH - 6.0F, 2.0F,
                        ColorUtil.multiplyAlpha(accent, 0.50F * alpha));
            }

            Fonts.drawString(Fonts.SF_MEDIUM, inputQuery, textX, textY, fontSize, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

            if (inputFocused && !this.selectAll && (System.currentTimeMillis() / 450) % 2 == 0) {
                Fonts.drawString(Fonts.SF_MEDIUM, "|", textX + textWidth + 1.0F, textY, fontSize, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));
            }
        }

        float listY = inputY + inputH + 8.0F;
        float listH = h - (listY - y);

        Render2D.pushScissor(x, listY, w, listH);
        List<String> accounts = AccountManager.getInstance().getSortedAccounts();
        float cardH = 24.0F;
        float cardY = listY - this.accountScroll;

        String currentUserName = mc.getUser() != null ? mc.getUser().getName() : "";

        for (String acc : accounts) {
            boolean isCur = acc.equalsIgnoreCase(currentUserName);
            boolean isSelected = acc.equalsIgnoreCase(this.selectedAccount);
            boolean isHovered = mouseX >= x && mouseX <= x + w && mouseY >= cardY && mouseY <= cardY + cardH && mouseY >= listY && mouseY <= listY + listH;

            int bg = isCur ? ColorUtil.multiplyAlpha(accent, 0.22F * alpha) : (isSelected ? 0x30FFFFFF : (isHovered ? 0x22FFFFFF : 0x10FFFFFF));
            Render2D.drawRoundedRect(x, cardY, w, cardH, 4.0F, bg);
            if (isSelected) {
                Render2D.drawRoundedOutline(x, cardY, w, cardH, 4.0F, 0.8F, ColorUtil.multiplyAlpha(accent, 0.50F * alpha));
            }

            Identifier skin = Skins.getSkin(acc);
            Render2D.drawHead(skin, x + 4.0F, cardY + 3.0F, 18.0F, 2.0F);

            Fonts.drawString(Fonts.SF_MEDIUM, acc, x + 26.0F, cardY + 7.5F, 9.0F, isCur ? accent : ColorUtil.WHITE);

            float delX = x + w - 16.0F;
            boolean delHover = mouseX >= delX - 2 && mouseX <= delX + 12 && mouseY >= cardY + 4 && mouseY <= cardY + 18;
            Fonts.drawIcon(IconUse.CROSS, delX, cardY + 7.0F, 9.0F, ColorUtil.multiplyAlpha(delHover ? 0xFFEF4444 : 0x55FFFFFF, alpha));

            cardY += cardH + 4.0F;
        }

        Render2D.popScissor();
        this.maxAccountScroll = Math.max(0.0F, ((cardY + this.accountScroll) - listY) - listH);
    }

    private void renderPlayerColumn(float x, float y, float w, float h, int mouseX, int mouseY, float alpha, int accent) {
        float boxY = y + 14.0F;
        float boxH = h - 14.0F;

        Render2D.drawRoundedRect(x, boxY, w, boxH, 6.0F, ColorUtil.multiplyAlpha(0x35141722, alpha));
        Render2D.drawRoundedOutline(x, boxY, w, boxH, 6.0F, 0.8F, ColorUtil.multiplyAlpha(accent, 0.20F * alpha));

        String targetAcc = this.selectedAccount != null ? this.selectedAccount : (mc.getUser() != null ? mc.getUser().getName() : "Player");
        float centerX = x + w / 2.0F;

        boolean isCurrent = mc.getUser() != null && targetAcc.equalsIgnoreCase(mc.getUser().getName());
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, targetAcc, centerX, boxY + 12.0F, 10.0F, ColorUtil.multiplyAlpha(isCurrent ? accent : ColorUtil.WHITE, alpha));

        float shadowY = boxY + boxH - 32.0F;
        Render2D.drawShadow(centerX - 30.0F, shadowY, 60.0F, 10.0F, 6.0F, 6.0F, ColorUtil.multiplyAlpha(0x95000000, alpha));

        Render2DUtil.flush();

        float modelCenterY = boxY + (boxH / 2.0F) + 2.0F;
        IsometricPlayerRenderer.draw(targetAcc, centerX, modelCenterY, 7.2F, this.previewYaw, alpha);

        boolean isHovered = mouseX >= x && mouseX <= x + w && mouseY >= boxY && mouseY <= boxY + boxH;
        if (isHovered && !this.previewRotating) {
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, "Потяни для вращения", centerX, boxY + boxH - 10, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha * 0.7F));
        }


    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (!this.open || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

        float modalW = 460.0F;
        float modalH = 320.0F;
        float modalX = (mc.getWindow().getGuiScaledWidth() - modalW) / 2.0F;
        float modalY = (mc.getWindow().getGuiScaledHeight() - modalH) / 2.0F;

        if (mx < modalX || mx > modalX + modalW || my < modalY || my > modalY + modalH || (mx >= modalX + modalW - 24.0F && my <= modalY + 24.0F)) {
            close();
            return true;
        }

        float col1X = modalX + 14.0F;
        float inputY = modalY + 48.0F;
        float addBtnW = 24.0F;
        float fieldW = 220.0F - addBtnW - 4.0F;

        if (mx >= col1X && mx <= col1X + fieldW && my >= inputY && my <= inputY + 22.0F) {
            this.inputFocused = true;
            this.selectAll = false;
            return true;
        } else {
            this.inputFocused = false;
            this.selectAll = false;
        }

        float addBtnX = col1X + fieldW + 4.0F;
        if (mx >= addBtnX && mx <= addBtnX + addBtnW && my >= inputY && my <= inputY + 22.0F) {
            confirmAddAccount();
            return true;
        }

        float listY = inputY + 30.0F;
        float listH = modalH - 78.0F;
        if (mx >= col1X && mx <= col1X + 220.0F && my >= listY && my <= listY + listH) {
            float cardH = 24.0F;
            float cardY = listY - this.accountScroll;
            for (String acc : AccountManager.getInstance().getSortedAccounts()) {
                if (my >= cardY && my <= cardY + cardH) {
                    if (mx >= col1X + 220.0F - 20.0F) {
                        AccountManager.getInstance().removeAccount(acc);
                        if (acc.equalsIgnoreCase(this.selectedAccount)) {
                            this.selectedAccount = mc.getUser() != null ? mc.getUser().getName() : null;
                        }
                    } else {
                        this.selectedAccount = acc;
                        AccountManager.getInstance().setSession(acc);
                    }
                    return true;
                }
                cardY += cardH + 4.0F;
            }
        }

        float col2X = col1X + 220.0F + 24.0F;
        float col2W = modalW - (col2X - modalX) - 14.0F;
        float boxY = modalY + 48.0F;
        float boxH = modalH - 60.0F;

        if (mx >= col2X && mx <= col2X + col2W && my >= boxY && my <= boxY + boxH) {
            this.previewRotating = true;
            this.lastPreviewMouseX = (float) mx;

            if (this.selectedAccount != null) {
                AccountManager.getInstance().setSession(this.selectedAccount);
            }
            return true;
        }

        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (!this.open) return false;
        this.accountScroll = Mth.clamp(this.accountScroll - (float) amount * 16.0F, 0.0F, this.maxAccountScroll);
        return true;
    }

    public boolean keyPressed(KeyEvent event) {
        if (!this.open) return false;

        int key = event.key();

        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (this.selectAll) {
                this.selectAll = false;
                return true;
            }
            close();
            return true;
        }

        if (this.inputFocused) {
            boolean isCtrl = KeyUtil.isKeyDown(GLFW.GLFW_KEY_LEFT_CONTROL)
                    || KeyUtil.isKeyDown(GLFW.GLFW_KEY_RIGHT_CONTROL)
                    || (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
            if (isCtrl && key == GLFW.GLFW_KEY_A) {
                if (!this.inputQuery.isEmpty()) {
                    this.selectAll = true;
                }
                return true;
            }

            if (isCtrl && key == GLFW.GLFW_KEY_C) {
                if (!this.inputQuery.isEmpty()) {
                    mc.keyboardHandler.setClipboard(this.inputQuery);
                }
                return true;
            }
            if (isCtrl && key == GLFW.GLFW_KEY_X) {
                if (!this.inputQuery.isEmpty()) {
                    mc.keyboardHandler.setClipboard(this.inputQuery);
                    this.inputQuery = "";
                    this.selectAll = false;
                }
                return true;
            }

            if (isCtrl && key == GLFW.GLFW_KEY_V) {
                String clipboard = mc.keyboardHandler.getClipboard();
                if (clipboard != null && !clipboard.isEmpty()) {
                    StringBuilder sb = new StringBuilder(this.selectAll ? "" : this.inputQuery);
                    for (char c : clipboard.toCharArray()) {
                        if (sb.length() >= 16) break;
                        if (isValidChar(c)) {
                            sb.append(c);
                        }
                    }
                    this.inputQuery = sb.toString();
                    this.selectAll = false;
                }
                return true;
            }

            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                confirmAddAccount();
                return true;
            }

            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (this.selectAll) {
                    this.inputQuery = "";
                    this.selectAll = false;
                } else if (!this.inputQuery.isEmpty()) {
                    this.inputQuery = this.inputQuery.substring(0, this.inputQuery.length() - 1);
                }
                return true;
            }

            if (key == GLFW.GLFW_KEY_DELETE && this.selectAll) {
                this.inputQuery = "";
                this.selectAll = false;
                return true;
            }

            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
                this.selectAll = false;
            }
        }

        return false;
    }

    public boolean onChar(int codePoint) {
        if (!this.open || !this.inputFocused) return false;
        if (Character.isISOControl(codePoint)) return false;

        char c = (char) codePoint;
        if (isValidChar(c)) {
            if (this.selectAll) {
                this.inputQuery = String.valueOf(c);
                this.selectAll = false;
                return true;
            }
            if (this.inputQuery.length() < 16) {
                this.inputQuery += c;
                return true;
            }
        }
        return false;
    }

    private boolean isValidChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '-';
    }

    private void confirmAddAccount() {
        String trimmed = this.inputQuery.trim();
        if (!trimmed.isEmpty()) {
            AccountManager.getInstance().addAccount(trimmed);
            AccountManager.getInstance().setSession(trimmed);
            this.selectedAccount = trimmed;
            this.inputQuery = "";
            this.selectAll = false;
            this.inputFocused = false;
        }
    }
}