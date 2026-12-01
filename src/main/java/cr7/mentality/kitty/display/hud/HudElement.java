package cr7.mentality.kitty.display.hud;

import com.google.gson.JsonObject;
import cr7.mentality.IMinecraft;
import cr7.mentality.kitty.module.settings.SettingHolder;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.Minecraft;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.kitty.display.hud.descrimention.HudDraggable;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public abstract class HudElement extends SettingHolder implements IMinecraft {
    protected final String id;
    protected final String name;
    protected final HudDraggable draggable;
    protected boolean enabled = true;

    protected final Animation fadeAnim = new Animation(0.0F, 0.20F);

    public record Box(float x, float y, float width, float height, Object handle) {}

    public HudElement(String id, String name, float defaultX, float defaultY, float width, float height) {
        this.id = id;
        this.name = name;
        this.draggable = new HudDraggable(defaultX, defaultY, width, height);
    }

    public abstract void draw(Render2DEvent event);

    public boolean shouldRender() {
        return enabled;
    }


    public boolean hasContextMenu() {
        return !settingRenderers.isEmpty();
    }

    public float getContextMenuWidth() {
        return 160.0F;
    }

    public float getContextMenuHeight() {
        float contentH = 0.0F;
        for (SettingRenderer<?> r : settingRenderers) {
            r.updateVisibility();
            contentH += r.getHeight();
        }
        return contentH + 10.0F;
    }


    public float drawContextMenu(float menuX, float menuY, double mouseX, double mouseY, float alpha) {
        if (!hasContextMenu()) return 0.0F;

        float width = getContextMenuWidth();
        float height = getContextMenuHeight();
        float radius = 7.0F;
        float padding = 5.0F;

        int themeAccent = Theme.getAccentColor();
        int bgTop = ColorUtil.rgba(18, 20, 26, (int) (115 * alpha));
        int bgBottom = ColorUtil.rgba(10, 12, 16, (int) (145 * alpha));
        Render2D.drawBlur(menuX, menuY, width, height, radius, 16.0F, ColorUtil.withAlpha(themeAccent, (int) (22 * alpha)), 1.0F);
        Render2D.drawGradientRound(menuX, menuY, width, height, radius, bgTop, bgTop, bgBottom, bgBottom);
        float curY = menuY + padding;
        int mX = (int) mouseX;
        int mY = (int) mouseY;

        for (SettingRenderer<?> renderer : settingRenderers) {
            float itemH = renderer.getHeight();
            if (itemH > 0.01F) {
                renderer.render(menuX + padding, curY, width - padding * 2.0F, itemH, mX, mY, alpha);
                curY += itemH;
            }
        }

        return height;
    }

    public boolean handleContextMenuClick(float menuX, float menuY, double mouseX, double mouseY, int button) {
        if (!hasContextMenu()) return false;

        float width = getContextMenuWidth();
        float height = getContextMenuHeight();

        if (mouseX >= menuX && mouseX <= menuX + width && mouseY >= menuY && mouseY <= menuY + height) {
            for (SettingRenderer<?> renderer : settingRenderers) {
                if (renderer.getHeight() > 0.01F) {
                    renderer.mouseClicked(mouseX, mouseY, button);
                }
            }
            return true;
        }

        return false;
    }

    public void handleContextMenuRelease(float menuX, float menuY, double mouseX, double mouseY, int button) {
        if (!hasContextMenu()) return;
        for (SettingRenderer<?> renderer : settingRenderers) {
            renderer.mouseReleased(mouseX, mouseY, button);
        }
    }

    public JsonObject writeConfig() {
        JsonObject obj = new JsonObject();
        draggable.writeConfig(obj);
        return obj;
    }

    public void readConfig(JsonObject obj) {
        if (obj == null) return;
        float screenW = mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : 854.0F;
        float screenH =mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : 480.0F;
        draggable.readConfig(obj, screenW, screenH);
    }

    public List<Box> getCollisionBoxes() {
        if (draggable.getWidth() <= 0 || draggable.getHeight() <= 0) return List.of();
        float scale = HudManager.getInstance().getHudScale();
        return List.of(new Box(draggable.getX(), draggable.getY(), draggable.getWidth() * scale, draggable.getHeight() * scale, this));
    }

    public boolean isHovered(double mouseX, double mouseY) {
        float scale = HudManager.getInstance().getHudScale();
        double localMx = draggable.getX() + (mouseX - draggable.getX()) / scale;
        double localMy = draggable.getY() + (mouseY - draggable.getY()) / scale;
        return draggable.isHovered(localMx, localMy);
    }

    public float getX() { return draggable.getX(); }
    public void setX(float x) { draggable.setX(x); }

    public float getY() { return draggable.getY(); }
    public void setY(float y) { draggable.setY(y); }
    public float getalpha(){return HudManager.getInstance().getHudalpha();}

    public float getSaturation() { return HudManager.getInstance().getHudSaturation(); }
    public float getWidth() { return draggable.getWidth(); }
    public void setWidth(float width) { draggable.setWidth(width); }
    public int getThemeBgTop() {
        int base = Theme.getBgColor1();
        int accent = Theme.getAccentColor();
        float factor = getSaturation() * 0.35F;
        int blended = ColorUtil.interpolateColor(base, accent, factor);
        return ColorUtil.multiplyAlpha(blended, Theme.getPanelAlpha() * getalpha());
    }

    public int getThemeBgBottom() {
        int base = Theme.getBgColor2();
        int accent = Theme.getAccentColor();
        float factor = getSaturation() * 0.35F;
        int blended = ColorUtil.interpolateColor(base, accent, factor);
        return ColorUtil.multiplyAlpha(blended, Theme.getPanelAlpha() * getalpha());
    }

    public int getSlotBg() {
        int base = Theme.BG_ELEMENT;
        int accent = Theme.getAccentColor();
        float factor = getSaturation() * 0.25F;
        int blended = ColorUtil.interpolateColor(base, accent, factor);
        return ColorUtil.multiplyAlpha(blended, 0.75F * getalpha());
    }
    public float getHeight() { return draggable.getHeight(); }
    public void setHeight(float height) { draggable.setHeight(height); }
}