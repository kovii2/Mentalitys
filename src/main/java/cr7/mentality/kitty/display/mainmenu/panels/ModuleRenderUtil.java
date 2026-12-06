package cr7.mentality.kitty.display.mainmenu.panels;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class ModuleRenderUtil {

    private static List<SettingRenderer<?>> visibleRenderers(Module module) {
        List<SettingRenderer<?>> out = new ArrayList<>();
        for (SettingRenderer<?> sr : module.getSettingRenderers()) {
            if (!sr.getSetting().isListHidden()) {
                out.add(sr);
            }
        }
        return out;
    }

    public static float getSettingsTotalHeight(Module module) {
        float total = 0.0F;
        for (SettingRenderer<?> sr : module.getSettingRenderers()) {
            if (sr.getSetting().isListHidden()) continue;
            sr.updateVisibility();
            float h = sr.getHeight();
            if (h > 0.1F) {
                total += h + 2.0F;
            }
        }
        return total;
    }

    public static float getSettingsTotalHeight(List<SettingRenderer<?>> renderers) {
        float total = 0.0F;
        for (SettingRenderer<?> sr : renderers) {
            sr.updateVisibility();
            float h = sr.getHeight();
            if (h > 0.1F) {
                total += h + 2.0F;
            }
        }
        return total;
    }

    public static float renderSettingsList(Module module, float x, float startY, float width, int mouseX, int mouseY, float alpha) {
        boolean bindIcons = module.isEnabled();
        for (SettingRenderer<?> sr : module.getSettingRenderers()) {
            sr.setBindIconVisible(bindIcons);
        }
        float curY = startY;
        for (SettingRenderer<?> sr : module.getSettingRenderers()) {
            if (sr.getSetting().isListHidden()) continue;
            sr.updateVisibility();
            float h = sr.getHeight();
            if (h > 0.1F) {
                sr.render(x, curY, width, h, mouseX, mouseY, alpha);
                curY += h + 2.0F;
            }
        }
        return curY;
    }

    public static float renderSettingsList(List<SettingRenderer<?>> renderers, float x, float startY, float width, int mouseX, int mouseY, float alpha) {
        float curY = startY;
        for (SettingRenderer<?> sr : renderers) {
            sr.updateVisibility();
            float h = sr.getHeight();
            if (h > 0.1F) {
                sr.render(x, curY, width, h, mouseX, mouseY, alpha);
                curY += h + 2.0F;
            }
        }
        return curY;
    }

    public static boolean scrollSettingsList(Module module, float x, float startY, float width,
                                             int mouseX, int mouseY, double deltaY) {
        float curY = startY;
        for (SettingRenderer<?> sr : module.getSettingRenderers()) {
            if (sr.getSetting().isListHidden()) continue;
            sr.updateVisibility();
            float h = sr.getHeight();
            if (h > 0.1F) {
                if (sr.mouseScrolled(mouseX, mouseY, deltaY)) return true;
                curY += h + 2.0F;
            }
        }
        return false;
    }

    public static boolean clickSettingsList(Module module, float x, float startY, float width, int mouseX, int mouseY, int button, float minY, float maxY) {
        return clickSettingsList(visibleRenderers(module), x, startY, width, mouseX, mouseY, button, minY, maxY);
    }

    public static boolean clickSettingsList(List<SettingRenderer<?>> renderers, float x, float startY, float width, int mouseX, int mouseY, int button, float minY, float maxY) {
        float curY = startY;
        for (SettingRenderer<?> sr : renderers) {
            sr.updateVisibility();
            float h = sr.getHeight();
            if (h > 0.1F) {
                boolean mouseInSetting = mouseX >= x && mouseX <= x + width && mouseY >= curY && mouseY <= curY + h;
                boolean mouseInVisibleArea = mouseY >= minY && mouseY <= maxY;

                if (mouseInVisibleArea && sr.clickBindControls(mouseX, mouseY, button)) {
                    return true;
                }

                if (mouseInSetting && mouseInVisibleArea && button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && sr.isBindable()) {
                    sr.openBindEditor(mouseX, mouseY);
                    return true;
                }

                if (mouseInSetting && mouseInVisibleArea) {
                    sr.mouseClicked(mouseX, mouseY, button);
                    return true;
                }
                curY += h + 2.0F;
            }
        }
        return false;
    }

    public static void renderBindBadge(Module module, float rightX, float centerY, float animProgress, float alpha) {
        if (animProgress <= 0.01F) return;

        boolean isBinding = module.isBinding();
        String badgeText = isBinding ? "..." : module.getBind().getDisplayValue();
        float textW = Fonts.SF_MEDIUM.getWidth(badgeText, 7.5F);
        float bw = Math.max(14.0F, textW + 6.0F);

        float slideOffset = (1.0F - animProgress) * 6.0F;
        float bx = rightX - bw + slideOffset;
        float by = centerY - 5.5F;

        int bg = isBinding ? Theme.getAccentColor() : 0x50202230;
        int textCol = isBinding ? ColorUtil.WHITE : Theme.TEXT_MUTED;

        Render2D.drawRoundedRect(bx, by, bw, 11.5F, 2.0F, ColorUtil.multiplyAlpha(bg, alpha * animProgress));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, badgeText, bx + (bw / 2.0F), by + 2.0F, 7.5F, ColorUtil.multiplyAlpha(textCol, alpha * animProgress));
    }

    public static List<Module> filterByQuery(Collection<Module> modules, String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        if (q.isEmpty()) return new ArrayList<>(modules);

        String[] tokens = q.split(",");
        List<Module> out = new ArrayList<>();
        for (Module m : modules) {
            String name = m.getName().toLowerCase();
            for (String token : tokens) {
                String t = token.trim();
                if (!t.isEmpty() && name.contains(t)) {
                    out.add(m);
                    break;
                }
            }
        }
        return out;
    }
}
