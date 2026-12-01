package cr7.mentality.kitty.module.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import lombok.Getter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.KeyboardInputEvent;
import cr7.mentality.enjoy.event.list.MenuRenderEvent;
import cr7.mentality.enjoy.event.list.MouseInputEvent;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.ButtonSetting;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.util.Locale;


public final class ViewModel extends Module {

    public static ViewModel INSTANCE;

    public final ModeSetting mode = mode("Режим", "Menu", "Menu", "Classic");

    public final ButtonSetting openMenuBtn = button("Настроить руки", () -> startEditor()).visible(() -> mode.is("Menu"));
    public final CheckBox previewItems = checkbox("Предметы при настройке", true).visible(() -> mode.is("Menu"));
    public final CheckBox classicFakeItems = checkbox("Заменять предметы", true).visible(() -> mode.is("Classic"));
    private final HeaderSetting as = header("Левая").visible(() -> mode.is("Classic"));
    public final SliderSetting leftX = slider("Левая рука X", 0.0F, -2.0F, 2.0F, 0.05F).visible(() -> mode.is("Classic"));
    public final SliderSetting leftY = slider("Левая рука Y", 0.0F, -2.0F, 2.0F, 0.05F).visible(() -> mode.is("Classic"));
    public final SliderSetting leftZ = slider("Левая рука Z", 0.0F, -2.0F, 2.0F, 0.05F).visible(() -> mode.is("Classic"));
    public final SliderSetting leftScale = slider("Размер левой руки", 1.0F, 0.1F, 2.5F, 0.05F).visible(() -> mode.is("Classic"));
    private final HeaderSetting ass = header("Правая").visible(() -> mode.is("Classic"));
    public final SliderSetting rightX = slider("Правая рука X", 0.0F, -2.0F, 2.0F, 0.05F).visible(() -> mode.is("Classic"));
    public final SliderSetting rightY = slider("Правая рука Y", 0.0F, -2.0F, 2.0F, 0.05F).visible(() -> mode.is("Classic"));
    public final SliderSetting rightZ = slider("Правая рука Z", 0.0F, -2.0F, 2.0F, 0.05F).visible(() -> mode.is("Classic"));
    public final SliderSetting rightScale = slider("Размер правой руки", 1.0F, 0.1F, 2.5F, 0.05F).visible(() -> mode.is("Classic"));
    public final ButtonSetting resetBtn = button("Сбросить руки", () -> resetHands()).visible(() -> mode.is("Classic"));
    @Getter
    private boolean editorOpen = false;
    private SliderSetting draggingSlider = null;
    private boolean wasLmbDown = false;

    private ItemStack fakeSword = null;
    private ItemStack fakeHead = null;

    public ViewModel() {
        super("ViewModel", "Кастомизация смещение и размер рук", Category.RENDER);sub("Cosmetic");
        INSTANCE = this;
    }

    public boolean shouldReplaceItems() {
        if (!isEnabled()) return false;
        if (mode.is("Menu")) {
            return editorOpen && previewItems.getValue();
        } else if (mode.is("Classic")) {
            return classicFakeItems.getValue() && PanelRefractions.isOpen();
        }
        return false;
    }


    public ItemStack getReplacementItem(InteractionHand hand, ItemStack original) {
        if (!shouldReplaceItems()) {
            return original;
        }

        HumanoidArm mainArm = mc.player != null ? mc.player.getMainArm() : HumanoidArm.RIGHT;
        HumanoidArm arm = (hand == InteractionHand.MAIN_HAND) ? mainArm : mainArm.getOpposite();

        if (arm == HumanoidArm.RIGHT) {
            if (fakeSword == null || fakeSword.isEmpty()) {
                fakeSword = new ItemStack(Items.NETHERITE_SWORD);
            }
            return fakeSword;
        } else {
            if (fakeHead == null || fakeHead.isEmpty()) {
                fakeHead = new ItemStack(Items.PLAYER_HEAD);
                if (mc.player != null) {
                    try {
                        fakeHead.set(DataComponents.PROFILE, ResolvableProfile.createResolved(mc.player.getGameProfile()));
                    } catch (Throwable ignored) {}
                }
            }
            return fakeHead;
        }
    }
    public static void applyTransforms(PoseStack poseStack, HumanoidArm arm) {
        if (INSTANCE == null || !INSTANCE.isEnabled()) {
            return;
        }

        if (arm == HumanoidArm.RIGHT) {
            poseStack.translate(INSTANCE.rightX.getValue(), INSTANCE.rightY.getValue(), INSTANCE.rightZ.getValue());
            float scale = INSTANCE.rightScale.getValue();
            poseStack.scale(scale, scale, scale);
        } else {
            poseStack.translate(INSTANCE.leftX.getValue(), INSTANCE.leftY.getValue(), INSTANCE.leftZ.getValue());
            float scale = INSTANCE.leftScale.getValue();
            poseStack.scale(scale, scale, scale);
        }
    }
    private void startEditor() {
        if (!isEnabled()) {
            toggle();
        }
        PanelRefractions.close(mc);
        editorOpen = true;
        wasLmbDown = true;
        fakeHead = null;
        if (mc.mouseHandler.isMouseGrabbed()) {
            mc.mouseHandler.releaseMouse();
        }
    }

    private void closeEditor(boolean reopenGui) {
        editorOpen = false;
        draggingSlider = null;
        if (reopenGui) {
            PanelRefractions.open(mc);
        } else {
            if (mc.level != null && mc.player != null && mc.gui.screen() == null) {
                mc.mouseHandler.grabMouse();
            }
        }
    }

    private void resetHands() {
        leftX.setValue(0.0F);
        leftY.setValue(0.0F);
        leftZ.setValue(0.0F);
        leftScale.setValue(1.0F);

        rightX.setValue(0.0F);
        rightY.setValue(0.0F);
        rightZ.setValue(0.0F);
        rightScale.setValue(1.0F);
    }

    @Override
    public void onDisable() {
        if (editorOpen) {
            closeEditor(false);
        }
        fakeSword = null;
        fakeHead = null;
    }

    @EventTarget
    public void onKeyboardInput(KeyboardInputEvent event) {
        if (!editorOpen) return;

        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE) {
            event.setCancelled(true);
            if (event.getAction() == GLFW.GLFW_PRESS) {
                closeEditor(false);
            }
        }
    }

    @EventTarget
    public void onMouseInput(MouseInputEvent event) {
        if (!editorOpen) return;

        event.setCancelled(true);

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT && event.getAction() == GLFW.GLFW_RELEASE) {
            draggingSlider = null;
        }
    }

    @EventTarget
    public void onMenuRender(MenuRenderEvent event) {
        if (!editorOpen) return;
        if (PanelRefractions.isOpen()) {
            editorOpen = false;
            draggingSlider = null;
            return;
        }

        long window = mc.getWindow().handle();

        if (mc.mouseHandler.isMouseGrabbed()) {
            mc.mouseHandler.releaseMouse();
        }

        RenderExtend.enter2D(event.getGui(), event.getGuiGraphicsExtractor(), event.getDeltaTracker());
        try {
            Render2DUtil.beginFrame();

            GuiGraphicsExtractor extractor = event.getGuiGraphicsExtractor();
            if (extractor != null) {
                extractor.nextStratum();
            }

            double mouseX = mc.mouseHandler.getScaledXPos(mc.getWindow());
            double mouseY = mc.mouseHandler.getScaledYPos(mc.getWindow());
            boolean lmbDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            boolean lmbJustClicked = lmbDown && !wasLmbDown;
            wasLmbDown = lmbDown;

            float screenW = mc.getWindow().getGuiScaledWidth();
            float panelW = 490.0F;
            float panelH = 126.0F;
            float panelX = (screenW - panelW) / 2.0F;
            float panelY = 14.0F;

            int accent = Theme.getAccentColor();
            int panelBg = ColorUtil.lerp(0xFF0C0D13, accent, 0.03F);

            Render2D.drawBlur(panelX, panelY, panelW, panelH, 10.0F, ColorUtil.multiplyAlpha(panelBg, 0.88F), 1.0F);
            Render2D.drawRoundedRect(panelX, panelY, panelW, panelH, 7.0F, ColorUtil.multiplyAlpha(panelBg, 0.94F));
            Render2D.drawShadow(panelX,panelY,panelW,panelH,10,8,ColorUtil.multiplyAlpha(panelBg,0.28f));


            Fonts.drawString(Fonts.SF_MEDIUM, "ViewModel", panelX + 12.0F, panelY + 9.0F, 8.5F, Theme.TEXT_MAIN);
        //    Fonts.drawString(Fonts.SF_MEDIUM, "Редактирование рук", panelX + 66.0F, panelY + 10.0F, 6.8F, Theme.TEXT_MUTED);

            float btnY = panelY + 6.0F;
            float btnH = 15.0F;

            float resetW = 36.0F;
            float resetX = panelX + panelW - resetW - 92;
            boolean resetHov = mouseX >= resetX && mouseX <= resetX + resetW && mouseY >= btnY && mouseY <= btnY + btnH;
            Render2D.drawRoundedRect(resetX, btnY, resetW, btnH, 3.5F, resetHov ? 0x35FFFFFF : 0x18FFFFFF);
            Fonts.drawString(Fonts.SF_MEDIUM, "Сброс", resetX + 8, btnY + 4.0F, 7.0F, resetHov ? 0xFFFFFFFF : Theme.TEXT_MUTED);

            float fakeW = 58;
            float fakeX = resetX - fakeW - 6.0F;
            boolean fakeHov = mouseX >= fakeX && mouseX <= fakeX + fakeW && mouseY >= btnY && mouseY <= btnY + btnH;
            boolean activeFake = previewItems.getValue();
            Render2D.drawRoundedRect(fakeX, btnY, fakeW, btnH, 3.5F, fakeHov ? 0x35FFFFFF : (activeFake ? ColorUtil.withAlpha(accent, 40) : 0x18FFFFFF));
            Render2D.drawRoundedRect(fakeX + 5.0F, btnY + 4, 8.0F, 8.0F, 2.0F, activeFake ? accent : 0x35FFFFFF);
            if (activeFake) {
                Render2D.drawCircle(fakeX + 9.0F, btnY + 8, 1.8F, 0xFFFFFFFF);
            }
            Fonts.drawString(Fonts.SF_MEDIUM, "Предметы", fakeX + 17.0F, btnY + 4.0F, 7.0F, activeFake ? 0xFFFFFFFF : Theme.TEXT_MUTED);

            float guiW = 40;
            float guiX = panelX + panelW - guiW - 48;
            boolean guiHov = mouseX >= guiX && mouseX <= guiX + guiW && mouseY >= btnY && mouseY <= btnY + btnH;
            Render2D.drawRoundedRect(guiX, btnY, guiW, btnH, 3.5F, guiHov ? 0x35FFFFFF : 0x18FFFFFF);
            Fonts.drawString(Fonts.SF_MEDIUM, "В меню", guiX + 9, btnY + 4.0F, 7.0F, guiHov ? 0xFFFFFFFF : Theme.TEXT_MUTED);

            float doneW = 38;
            float doneX = panelX + panelW - doneW - 6.0F;
            boolean doneHov = mouseX >= doneX && mouseX <= doneX + doneW && mouseY >= btnY && mouseY <= btnY + btnH;
            Render2D.drawRoundedRect(doneX, btnY, doneW, btnH, 3.5F, doneHov ? ColorUtil.withAlpha(accent, 240) : ColorUtil.withAlpha(accent, 180));
            Fonts.drawString(Fonts.SF_MEDIUM, "Готово", doneX + 9.0F, btnY + 4.0F, 7.0F, 0xFFFFFFFF);

            if (lmbJustClicked) {
                if (fakeHov) {
                    previewItems.setValue(!previewItems.getValue());
                } else if (resetHov) {
                    resetHands();
                } else if (guiHov) {
                    closeEditor(true);
                    return;
                } else if (doneHov) {
                    closeEditor(false);
                    return;
                }
            }

            Render2D.drawRect(panelX + 10.0F, panelY + 24.0F, panelW - 20.0F, 1.0F, 0x15FFFFFF);

            float colW = (panelW - 24.0F - 12.0F) / 2.0F;
            float col1X = panelX + 12.0F;
            float col2X = col1X + colW + 12.0F;
            float startY = panelY + 28.0F;
            float rowH = 23.0F;

            renderLiveSlider("Смещение X Левая", leftX, col1X, startY, colW, accent, mouseX, mouseY, lmbDown, lmbJustClicked);
            renderLiveSlider("Смещение Y Левая", leftY, col1X, startY + rowH, colW, accent, mouseX, mouseY, lmbDown, lmbJustClicked);
            renderLiveSlider("Смещение Z Левая", leftZ, col1X, startY + rowH * 2.0F, colW, accent, mouseX, mouseY, lmbDown, lmbJustClicked);
            renderLiveSlider("Размер Левая", leftScale, col1X, startY + rowH * 3.0F, colW, accent, mouseX, mouseY, lmbDown, lmbJustClicked);

            renderLiveSlider("Смещение X Правая", rightX, col2X, startY, colW, accent, mouseX, mouseY, lmbDown, lmbJustClicked);
            renderLiveSlider("Смещение Y Правая", rightY, col2X, startY + rowH, colW, accent, mouseX, mouseY, lmbDown, lmbJustClicked);
            renderLiveSlider("Смещение Z Правая", rightZ, col2X, startY + rowH * 2.0F, colW, accent, mouseX, mouseY, lmbDown, lmbJustClicked);
            renderLiveSlider("Размер Правая", rightScale, col2X, startY + rowH * 3.0F, colW, accent, mouseX, mouseY, lmbDown, lmbJustClicked);

            if (!lmbDown) {
                draggingSlider = null;
            }

            Render2DUtil.flush();
        } finally {
            RenderExtend.exit2D();
        }
    }

    private void renderLiveSlider(String label, SliderSetting slider, float x, float y, float w, int accent,
                                  double mouseX, double mouseY, boolean lmbDown, boolean lmbJustClicked) {
        Render2D.drawRoundedRect(x, y, w, 20.0F, 3.5F, 0x1E12141D);
        Fonts.drawString(Fonts.SF_MEDIUM, label, x + 6.0F, y + 6.0F, 6.8F, Theme.TEXT_MUTED);

        String valStr = String.format(Locale.ROOT, "%.2f", slider.getValue());
        float valW = Fonts.SF_MEDIUM.getWidth(valStr, 6.6F);
        float badgeW = valW + 6.0F;
        float badgeH = 10.0F;
        float badgeX = x + w - badgeW - 5.0F;
        float badgeY = y + 5.0F;

        Render2D.drawRoundedRect(badgeX, badgeY, badgeW, badgeH, 2.5F, ColorUtil.withAlpha(accent, 45));
        Fonts.drawString(Fonts.SF_MEDIUM, valStr, badgeX + 3.0F, badgeY + 2.0F, 6.6F, accent);

        float trackX = x + 85.0F;
        float trackW = badgeX - trackX - 6.0F;
        float trackY = y + 9.0F;
        float trackH = 2.5F;

        float ratio = Mth.clamp((slider.getValue() - slider.getMin()) / (slider.getMax() - slider.getMin()), 0.0F, 1.0F);

        if (lmbJustClicked && mouseX >= trackX - 4.0F && mouseX <= trackX + trackW + 4.0F && mouseY >= y && mouseY <= y + 20.0F) {
            draggingSlider = slider;
        }

        if (draggingSlider == slider && lmbDown) {
            float newRatio = Mth.clamp(((float) mouseX - trackX) / trackW, 0.0F, 1.0F);
            float newVal = slider.getMin() + newRatio * (slider.getMax() - slider.getMin());
            slider.setValue(Math.round(newVal * 20.0F) / 20.0F);
            ratio = newRatio;
        }

        Render2D.drawRoundedRect(trackX, trackY, trackW, trackH, 1.25F, 0x30FFFFFF);
        Render2D.drawRoundedRect(trackX, trackY, trackW * ratio, trackH, 1.25F, accent);
        Render2D.drawCircle(trackX + trackW * ratio, trackY + 1.25F, 3.2F, 0xFFFFFFFF);
    }
}