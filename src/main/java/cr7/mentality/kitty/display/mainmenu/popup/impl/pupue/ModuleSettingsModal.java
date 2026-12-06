package cr7.mentality.kitty.display.mainmenu.popup.impl.pupue;

import com.mojang.blaze3d.vertex.PoseStack;
import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import lombok.Getter;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.display.mainmenu.panels.ModuleRenderUtil;
import cr7.mentality.kitty.module.Module;

public class ModuleSettingsModal extends AbstractModal {
    private static final float HEADER_H = 22.0F;

    @Getter
    private final Module module;
    private float x, y;
    private final float width = 168.0F;
    private float height;

    private float scrollOffset = 0.0F;
    private float targetScroll = 0.0F;
    private float maxScroll = 0.0F;

    public ModuleSettingsModal(Module module, float spawnX, float spawnY) {
        super(0.12F);
        this.module = module;
        this.x = spawnX;
        this.y = spawnY;
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float progress = update();
        if (finished) return;

        float eased = (float) (1.0 - Math.pow(1.0 - progress, 3));

        float totalSetH = ModuleRenderUtil.getSettingsTotalHeight(module);
        float idealH = HEADER_H + totalSetH + 6.0F;
        this.height = Math.min(idealH, 220.0F);
        this.maxScroll = Math.max(0.0F, idealH - this.height);

        targetScroll = Math.max(0.0F, Math.min(targetScroll, maxScroll));
        scrollOffset += (targetScroll - scrollOffset) * 0.18F;
        if (Math.abs(targetScroll - scrollOffset) < 0.1F) {
            scrollOffset = targetScroll;
        }

        if (x + width > screenWidth - 10.0F) x = screenWidth - width - 10.0F;
        if (y + height > screenHeight - 10.0F) y = screenHeight - height - 10.0F;
        if (x < 10.0F) x = 10.0F;
        if (y < 10.0F) y = 10.0F;

        float effectiveAlpha = alpha * eased;
        float scale = 0.92F + (0.08F * eased);
        float centerX = x + (width / 2.0F);
        float centerY = y + (height / 2.0F);

        PoseStack pose = new PoseStack();
        pose.pushPose();
        pose.translate(centerX, centerY, 0.0F);
        pose.scale(scale, scale, 1.0F);
        pose.translate(-centerX, -centerY, 0.0F);

        Render2D.drawBlur(x, y, width, height, 8.0F, 10, ColorUtil.multiplyAlpha(0x600C0E14, effectiveAlpha), effectiveAlpha);
        Render2D.drawRoundedRect(x, y, width, height, 8.0F, ColorUtil.multiplyAlpha(0xC4141620, effectiveAlpha));
        Fonts.drawString(Fonts.SF_MEDIUM, Localization.get(module.getName()), x + 8.0F, y + 6.0F, 9.5F, ColorUtil.multiplyAlpha(0xFFFFFFFF, effectiveAlpha));
        Render2D.drawRect(x + 6.0F, y + HEADER_H - 1.5F, width - 12.0F, 0.5F, ColorUtil.multiplyAlpha(0x18FFFFFF, effectiveAlpha));

        Render2D.pushScissor(x, y + HEADER_H, width, height - HEADER_H - 3.0F);
        ModuleRenderUtil.renderSettingsList(module, x + 2.0F, y + HEADER_H - scrollOffset, width - 4.0F,
                mouseX, mouseY, effectiveAlpha);
        Render2D.popScissor();

        pose.popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return false;

        if (mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + height) {
            closing = true;
            return false;
        }

        ModuleRenderUtil.clickSettingsList(module, x + 2.0F, y + HEADER_H - scrollOffset, width - 4.0F,
                (int) mouseX, (int) mouseY, button, y + HEADER_H, y + height);
        return true;
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
        for (var sr : module.getSettingRenderers()) {
            sr.mouseReleased(mouseX, mouseY, button);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (super.keyPressed(keyCode, scanCode, modifiers)) return true;
        for (var sr : module.getSettingRenderers()) {
            sr.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
    }

    @Override
    public void charTyped(int codePoint) {
        for (var sr : module.getSettingRenderers()) {
            sr.charTyped(codePoint);
        }
    }

    @Override
    public void handleScroll(double deltaY) {
        this.targetScroll -= (float) deltaY * 16.0F;
        this.targetScroll = Math.max(0.0F, Math.min(this.targetScroll, maxScroll));
    }
}
