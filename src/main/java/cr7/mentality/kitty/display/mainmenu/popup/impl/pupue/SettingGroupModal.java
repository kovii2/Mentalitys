package cr7.mentality.kitty.display.mainmenu.popup.impl.pupue;

import com.mojang.blaze3d.vertex.PoseStack;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.panels.ModuleRenderUtil;
import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.CheckBox;

import java.util.ArrayList;
import java.util.List;


public class SettingGroupModal extends AbstractModal {
    private static final float WIDTH = 172.0F;
    private static final float HEADER_H = 22.0F;
    private static final float PAD = 4.0F;
    private static final float MAX_HEIGHT = 240.0F;
    private static final float CLOSE_SIZE = 8.0F;

    private final String title;
    private final List<SettingRenderer<?>> renderers = new ArrayList<>();

    private float x;
    private float y;
    private float height;
    private float scrollOffset;
    private float targetScroll;
    private float maxScroll;

    public SettingGroupModal(CheckBox group, float spawnX, float spawnY) {
        super(0.12F);
        this.title = Localization.get(group.getName());
        for (Setting<?> child : group.getGroupChildren()) {
            this.renderers.add(child.createRenderer());
        }
        this.x = spawnX;
        this.y = spawnY;
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float progress = update();
        if (finished) return;

        float eased = (float) (1.0 - Math.pow(1.0 - progress, 3));

        float totalH = ModuleRenderUtil.getSettingsTotalHeight(renderers);
        float idealH = HEADER_H + totalH + PAD;
        this.height = Math.min(idealH, MAX_HEIGHT);
        this.maxScroll = Math.max(0.0F, idealH - this.height);

        targetScroll = Math.max(0.0F, Math.min(targetScroll, maxScroll));
        scrollOffset += (targetScroll - scrollOffset) * 0.18F;
        if (Math.abs(targetScroll - scrollOffset) < 0.1F) {
            scrollOffset = targetScroll;
        }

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

        Render2D.drawBlur(x, y, WIDTH, height, 10.0F, 10, ColorUtil.multiplyAlpha(0x600C0E14, effectiveAlpha), effectiveAlpha);
        Render2D.drawRoundedRect(x, y, WIDTH, height, 10.0F, ColorUtil.multiplyAlpha(0xC4141620, effectiveAlpha));

        Fonts.drawString(Fonts.SF_MEDIUM, Fonts.SF_MEDIUM.trimToWidth(title, WIDTH - PAD * 2.0F - 16.0F, 9.0F),
                x + PAD + 4.0F, y + 4.5F, 9.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, effectiveAlpha));

        Fonts.drawIcon(IconUse.CROSS, x + WIDTH - PAD - CLOSE_SIZE, y + 4.0F, CLOSE_SIZE,
                ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, effectiveAlpha));

        Render2D.drawRect(x + 5.0F, y + HEADER_H - 2.0F, WIDTH - 10.0F, 0.5F,
                ColorUtil.multiplyAlpha(0x18FFFFFF, effectiveAlpha));

        Render2D.pushScissor(x, y + HEADER_H, WIDTH, Math.max(1.0F, height - HEADER_H - 2.0F));
        ModuleRenderUtil.renderSettingsList(renderers, x + 2.0F, y + HEADER_H - scrollOffset, WIDTH - 4.0F,
                mouseX, mouseY, effectiveAlpha);
        Render2D.popScissor();

        pose.popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return false;

        boolean inside = mouseX >= x && mouseX <= x + WIDTH && mouseY >= y && mouseY <= y + height;
        if (!inside) {
            closing = true;
            return false;
        }

        if (mouseX >= x + WIDTH - PAD - CLOSE_SIZE && mouseX <= x + WIDTH - PAD
                && mouseY >= y + 4.0F && mouseY <= y + 4.0F + CLOSE_SIZE) {
            closing = true;
            return true;
        }

        ModuleRenderUtil.clickSettingsList(renderers, x + 2.0F, y + HEADER_H - scrollOffset, WIDTH - 4.0F,
                (int) mouseX, (int) mouseY, button, y + HEADER_H, y + height);
        return true;
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
        for (SettingRenderer<?> sr : renderers) {
            sr.mouseReleased(mouseX, mouseY, button);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (super.keyPressed(keyCode, scanCode, modifiers)) return true;
        for (SettingRenderer<?> sr : renderers) {
            sr.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
    }

    @Override
    public void charTyped(int codePoint) {
        for (SettingRenderer<?> sr : renderers) {
            sr.charTyped(codePoint);
        }
    }

    @Override
    public void handleScroll(double deltaY) {
        this.targetScroll -= (float) deltaY * 16.0F;
        this.targetScroll = Math.max(0.0F, Math.min(this.targetScroll, maxScroll));
    }
}
