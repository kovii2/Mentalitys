package cr7.mentality.kitty.display.hud;

import cr7.mentality.Client;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.module.impl.render.Interface;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.MouseInputEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.descrimention.HudConfig;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.hud.descrimention.HudDraggable;
import cr7.mentality.kitty.display.hud.descrimention.HudSnapHelper;
import cr7.mentality.kitty.display.hud.impl.*;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class HudManager implements IMinecraft {
    private static final HudManager INSTANCE = new HudManager();

    @Getter
    private final List<HudElement> elements = new ArrayList<>();

    private HudElement draggedElement = null;

    @Getter
    @Setter
    private boolean collisionsEnabled = true;

    @Getter
    @Setter
    private boolean snappingEnabled = true;

    @Getter
    @Setter
    private boolean showGuidelines = true;

    @Getter
    @Setter
    private float hudScale = 1.0F;
    @Getter
    @Setter
    private float hudalpha = 1.0f;
    @Getter
    @Setter
    private float hudSaturation = 0.0F;

    private HudElement contextMenuElement = null;
    private boolean contextMenuOpen = false;
    private float contextMenuX = 0.0F;
    private float contextMenuY = 0.0F;
    private final Animation menuFadeAnim = new Animation(0.0F, 0.22F);

    private int tuningSlider = 0;
    private boolean tuningDragging = false;
    private float tuningDragOffsetX = 0.0F, tuningDragOffsetY = 0.0F;
    private float tuningX = Float.NaN, tuningY = Float.NaN, tuningW = 112.0F, tuningH = 40.0F;
    private float alphaBarX = 0.0F, alphaBarY = 0.0F, alphaBarW = 0.0F;
    private float satBarX = 0.0F, satBarY = 0.0F, satBarW = 0.0F;

    private float lastScreenWidth = -1;
    private float lastScreenHeight = -1;
    private float lastHudScale = -1;

    private HudManager() {
        register(new WatermarkHud());
        register(new InfoHud());
        register(new TargetHud());
        register(new KeybindsHud());
        register(new PotionsHud());
        register(new NotificationHud());
        register(new MusicPlayerHud());
        register(new ArmorHud());
        register(new ScoreboardHud());
        register(new ArrayListHud());
        register(new CooldownsHud());
        register(new StaffHud());
    }

    public static HudManager getInstance() {
        return INSTANCE;
    }

    public void register(HudElement element) {
        this.elements.add(element);
    }

    public HudElement getElement(String idOrName) {
        for (HudElement el : elements) {
            if (el.getName().equalsIgnoreCase(idOrName) || el.getName().replace(" ", "").equalsIgnoreCase(idOrName) || el.getId().equalsIgnoreCase(idOrName)) {
                return el;
            }
        }
        return null;
    }

    public boolean isElementEnabled(String idOrName) {
        HudElement el = getElement(idOrName);
        return el != null && el.isEnabled();
    }

    public boolean isDraggableScreenOpen() {
        if (mc.gui != null && mc.gui.screen() instanceof ChatScreen) return true;
        return PanelRefractions.isOpen();
    }

    private boolean isChatEditMode() {
        return mc.gui != null && mc.gui.screen() instanceof ChatScreen;
    }

    public static double getMouseX() {
        return mc.mouseHandler.xpos() / (double) mc.getWindow().getGuiScale();
    }

    public static double getMouseY() {
        return mc.mouseHandler.ypos() / (double) mc.getWindow().getGuiScale();
    }

    public boolean isElementHovered(HudElement el, double mouseX, double mouseY) {
        return el.isHovered(mouseX, mouseY);
    }

    public List<HudElement.Box> getAllCollisionBoxes(Object excludeHandle) {
        List<HudElement.Box> boxes = new ArrayList<>();
        for (HudElement el : elements) {
            if (!el.isEnabled()) continue;
            for (HudElement.Box b : el.getCollisionBoxes()) {
                if (b.handle() != excludeHandle && el != excludeHandle) {
                    boxes.add(new HudElement.Box(b.x(), b.y(), b.width() * hudScale, b.height() * hudScale, b.handle()));
                }
            }
        }
        return boxes;
    }

    public void renderHud(Render2DEvent event) {
        if (mc == null || mc.getWindow() == null) return;

        if (Client.INSTANCE != null && Client.INSTANCE.moduleManager != null) {
            Interface ui = Client.INSTANCE.moduleManager.anInterface;
            if (ui != null) ui.applyHudState();
        }

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();
        if (screenW <= 0 || screenH <= 0) return;

        HudConfig.applyPositionsIfReady(screenW, screenH);

        for (HudElement el : elements) {
            el.getDraggable().setScale(hudScale);
        }

        if (lastScreenWidth != screenW || lastScreenHeight != screenH || lastHudScale != hudScale) {
            lastScreenWidth = screenW;
            lastScreenHeight = screenH;
            lastHudScale = hudScale;
            for (HudElement el : elements) {
                el.getDraggable().updatePositionFromAnchor(screenW, screenH);
            }
        }

        boolean isEditMode = isDraggableScreenOpen();
        double mouseX = getMouseX();
        double mouseY = getMouseY();

        if (!isEditMode && draggedElement != null) {
            draggedElement.getDraggable().stopDragging(screenW, screenH);
            draggedElement = null;
            HudConfig.save();
        }

        if (isEditMode) {
            HudSnapHelper.resetSnapLines();

            if (draggedElement != null && draggedElement.getDraggable().isDragging()) {
                updateElementDragging(draggedElement, mouseX, mouseY, screenW, screenH);
            }

            if (showGuidelines) {
                int whiteLine = ColorUtil.rgba(255, 255, 255, 110);
                if (HudSnapHelper.getActiveSnapX() >= 0) {
                    Render2D.drawRoundedRect(HudSnapHelper.getActiveSnapX() - 0.5F, 0.0F, 1.0F, screenH, 0.5F, whiteLine);
                }
                if (HudSnapHelper.getActiveSnapY() >= 0) {
                    Render2D.drawRoundedRect(0.0F, HudSnapHelper.getActiveSnapY() - 0.5F, screenW, 1.0F, 0.5F, whiteLine);
                }
            }
        }

        for (HudElement element : elements) {
            boolean visible = element.isEnabled() && (element.shouldRender() || isEditMode);
            element.getFadeAnim().setTarget(visible ? 1.0F : 0.0F);
            element.getFadeAnim().update();

            float animVal = element.getFadeAnim().getValue();
            if (animVal <= 0.001F) continue;

            float popScale = 0.90F + 0.10F * animVal;
            float totalScale = popScale * hudScale;

            var extractor = event.getGuiGraphicsExtractor();
            if (extractor != null) {
                Render2DUtil.flush();
                float x = element.getX();
                float y = element.getY();

                extractor.pose().pushMatrix();
                extractor.pose().translate(x, y);
                extractor.pose().scale(totalScale, totalScale);
                extractor.pose().translate(-x, -y);
                element.draw(event);
                extractor.pose().popMatrix();
            } else {
                element.draw(event);
            }

            if (isEditMode && element == draggedElement) {
                Render2D.drawRoundedOutline(element.getX() - 1.0F, element.getY() - 1.0F,
                        element.getWidth() * hudScale + 2.0F, element.getHeight() * hudScale + 2.0F, 3.5F, 1.0F,
                        ColorUtil.rgba(255, 255, 255, 160));
            }
        }

        menuFadeAnim.setTarget((isEditMode && contextMenuOpen && contextMenuElement != null && contextMenuElement.isEnabled()) ? 1.0F : 0.0F);
        menuFadeAnim.update();

        float animVal = menuFadeAnim.getValue();
        if (animVal > 0.01F && contextMenuElement != null && contextMenuElement.isEnabled()) {
            float pop = 0.94F + 0.06F * animVal;
            var extractor = event.getGuiGraphicsExtractor();
            if (extractor != null) {
                Render2DUtil.flush();
                extractor.pose().pushMatrix();
                extractor.pose().translate(contextMenuX, contextMenuY);
                extractor.pose().scale(pop, pop);
                extractor.pose().translate(-contextMenuX, -contextMenuY);

                contextMenuElement.drawContextMenu(contextMenuX, contextMenuY, mouseX, mouseY, animVal);
                extractor.pose().popMatrix();
            }
        } else if (animVal <= 0.01F && !contextMenuOpen) {
            contextMenuElement = null;
        }


    }


    private int tuningSliderAt(double mouseX, double mouseY) {
        if (mouseY >= alphaBarY - 5.0F && mouseY <= alphaBarY + 7.0F
                && mouseX >= alphaBarX - 4.0F && mouseX <= alphaBarX + alphaBarW + 4.0F) {
            return 1;
        }
        if (mouseY >= satBarY - 5.0F && mouseY <= satBarY + 7.0F
                && mouseX >= satBarX - 4.0F && mouseX <= satBarX + satBarW + 4.0F) {
            return 2;
        }
        return 0;
    }

    private static boolean strokeInside(double mouseX, double mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    private void applyTuningValue(int slider, double mouseX) {
        float barX = slider == 1 ? alphaBarX : satBarX;
        float barW = slider == 1 ? alphaBarW : satBarW;
        if (barW <= 0.0F) return;
        float pct = Mth.clamp((float) ((mouseX - barX) / barW), 0.0F, 1.0F);
        if (slider == 1) setHudalpha(pct);
        else setHudSaturation(pct);
        syncTuningToInterface();
    }

    private void syncTuningToInterface() {
        if (Client.INSTANCE == null || Client.INSTANCE.moduleManager == null) return;
        Interface ui = Client.INSTANCE.moduleManager.anInterface;
        if (ui == null) return;
        ui.proz.setValue(hudalpha);
        ui.saturation.setValue(hudSaturation);
    }

    private void updateElementDragging(HudElement target, double mouseX, double mouseY, float screenW, float screenH) {
        HudDraggable drag = target.getDraggable();
        drag.setScale(hudScale);

        float desiredX = (float) mouseX - drag.getClickOffsetX();
        float desiredY = (float) mouseY - drag.getClickOffsetY();

        float scaledW = drag.getWidth() * hudScale;
        float scaledH = drag.getHeight() * hudScale;

        List<HudElement.Box> otherBoxes = getAllCollisionBoxes(target);

        if (snappingEnabled) {
            desiredX = HudSnapHelper.applySnappingX(target, desiredX, scaledW, screenW, otherBoxes);
            desiredY = HudSnapHelper.applySnappingY(target, desiredY, scaledH, screenH, otherBoxes);
        }

        float maxX = Math.max(0.0F, screenW - scaledW);
        float maxY = Math.max(0.0F, screenH - scaledH);

        desiredX = Mth.clamp(desiredX, 0.0F, maxX);
        desiredY = Mth.clamp(desiredY, 0.0F, maxY);

        if (collisionsEnabled) {
            float originalX = drag.getX();
            float originalY = drag.getY();

            drag.setX(desiredX);
            if (HudSnapHelper.checkOverlap(drag.getX(), drag.getY(), scaledW, scaledH, target, otherBoxes)) {
                drag.setX(originalX);
            }

            drag.setY(desiredY);
            if (HudSnapHelper.checkOverlap(drag.getX(), drag.getY(), scaledW, scaledH, target, otherBoxes)) {
                drag.setY(originalY);
            }
        } else {
            drag.setX(desiredX);
            drag.setY(desiredY);
        }
        drag.calculateAnchor(screenW, screenH);
    }

    @EventTarget(priority = 500)
    public void onMouseInput(MouseInputEvent event) {
        if (!isDraggableScreenOpen()) {
            if (draggedElement != null) {
                float screenW = mc.getWindow().getGuiScaledWidth();
                float screenH = mc.getWindow().getGuiScaledHeight();
                draggedElement.getDraggable().stopDragging(screenW, screenH);
                draggedElement = null;
                HudConfig.save();
            }
            contextMenuOpen = false;
            return;
        }

        double mouseX = getMouseX();
        double mouseY = getMouseY();
        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();

        boolean overGui = PanelRefractions.isMouseOverGui((int) Math.round(mouseX), (int) Math.round(mouseY));


        if (contextMenuOpen && contextMenuElement != null && event.getAction() == GLFW.GLFW_PRESS && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (contextMenuElement.handleContextMenuClick(contextMenuX, contextMenuY, mouseX, mouseY, event.getButton())) {
                HudConfig.save();
                event.cancel();
                return;
            }
            contextMenuOpen = false;
        }

        if (event.getAction() == GLFW.GLFW_PRESS && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !overGui) {
            for (int i = elements.size() - 1; i >= 0; i--) {
                HudElement el = elements.get(i);
                if (!el.isEnabled()) continue;

                if (isElementHovered(el, mouseX, mouseY) && el.hasContextMenu()) {
                    contextMenuElement = el;
                    contextMenuOpen = true;

                    float menuW = el.getContextMenuWidth();
                    float menuH = el.getContextMenuHeight();
                    contextMenuX = (float) Math.min(mouseX, screenW - menuW - 6.0F);
                    contextMenuY = (float) Math.min(mouseY, screenH - menuH - 6.0F);

                    event.cancel();
                    return;
                }
            }
            contextMenuOpen = false;
            return;
        }

        if (event.getAction() == GLFW.GLFW_PRESS && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT && !overGui) {
            for (int i = elements.size() - 1; i >= 0; i--) {
                HudElement el = elements.get(i);
                if (!el.isEnabled()) continue;
                if (isElementHovered(el, mouseX, mouseY)) {
                    draggedElement = el;
                    el.getDraggable().startDragging(mouseX, mouseY);
                    event.cancel();
                    return;
                }
            }
        }

        if (event.getAction() == GLFW.GLFW_RELEASE && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (contextMenuOpen && contextMenuElement != null) {
                contextMenuElement.handleContextMenuRelease(contextMenuX, contextMenuY, mouseX, mouseY, event.getButton());
            }

            if (draggedElement != null) {
                draggedElement.getDraggable().stopDragging(screenW, screenH);
                draggedElement = null;
            }
            HudSnapHelper.resetSnapLines();
            HudConfig.save();
        }
    }
}