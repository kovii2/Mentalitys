package cr7.mentality.kitty.display.mainmenu.tabs;

import cr7.mentality.IMinecraft;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.PanelLapState;
import cr7.mentality.kitty.display.mainmenu.panels.ModuleRenderUtil;
import cr7.mentality.kitty.module.settings.SettingHolder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public abstract class PanelTab extends SettingHolder implements IMinecraft {
    protected final PanelLapState.Tab tab;
    protected final String name;
    protected final IconUse icon;
    protected boolean dropdownWindow = true;

    public PanelTab(PanelLapState.Tab tab, String name, IconUse icon) {
        this.tab = tab;
        this.name = name;
        this.icon = icon;
    }

    public abstract void open(PanelLapState state);

    public void render(PanelLapState state, float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        float currentScroll = state.getScrollOffset();
        float endY = ModuleRenderUtil.renderSettingsList(settingRenderers, x + 2.0F, y - currentScroll,
                width - 4.0F, mouseX, mouseY, alpha);

        float totalH = (endY + currentScroll) - y;
        state.setMaxScroll(Math.max(0.0F, totalH - height + 10.0F));
    }

    public boolean mouseClicked(PanelLapState state, float x, float y, float width, float height, int mouseX, int mouseY, int button) {
        return ModuleRenderUtil.clickSettingsList(settingRenderers, x + 2.0F, y - state.getScrollOffset(),
                width - 4.0F, mouseX, mouseY, button, y, y + height);
    }

    public void mouseReleased(int mouseX, int mouseY, int button) {
        for (var renderer : settingRenderers) {
            renderer.mouseReleased(mouseX, mouseY, button);
        }
    }

    public void handleScroll(PanelLapState state, double deltaY) {
        state.scroll((float) deltaY * 18.0F);
    }
}
