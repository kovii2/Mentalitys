package cr7.mentality.kitty.display.mainmenu.tabs;

import cr7.mentality.Client;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.PanelLapState;
import cr7.mentality.kitty.display.mainmenu.panels.ModuleRenderUtil;
import cr7.mentality.kitty.module.impl.render.Interface;
import cr7.mentality.kitty.module.settings.SettingRenderer;


public final class InterfaceTab extends PanelTab {

    private int lastMouseX = 0;
    private int lastMouseY = 0;

    public InterfaceTab() {
        super(PanelLapState.Tab.INTERFACE, "Hud", IconUse.RENDER);
        this.dropdownWindow = false;
    }

    @Override
    public void open(PanelLapState state) {
        state.openInterfaceTab();
    }

    private Interface module() {
        if (Client.INSTANCE == null || Client.INSTANCE.moduleManager == null) return null;
        return Client.INSTANCE.moduleManager.anInterface;
    }

    @Override
    public void render(PanelLapState state, float x, float y, float width, float height,
                       int mouseX, int mouseY, float alpha) {
        Interface ui = module();
        if (ui == null) return;

        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;

        float scroll = state.getScrollOffset();
        float endY = ModuleRenderUtil.renderSettingsList(ui, x + 2.0F, y - scroll + 2.0F,
                width - 4.0F, mouseX, mouseY, alpha);

        float totalH = (endY + scroll) - y;
        state.setMaxScroll(Math.max(0.0F, totalH - height + 8.0F));
    }

    @Override
    public boolean mouseClicked(PanelLapState state, float x, float y, float width, float height,
                                int mouseX, int mouseY, int button) {
        Interface ui = module();
        if (ui == null) return false;

        return ModuleRenderUtil.clickSettingsList(ui, x + 2.0F, y - state.getScrollOffset() + 2.0F,
                width - 4.0F, mouseX, mouseY, button, y, y + height);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int button) {
        Interface ui = module();
        if (ui == null) return;
        for (SettingRenderer<?> renderer : ui.getSettingRenderers()) {
            renderer.mouseReleased(mouseX, mouseY, button);
        }
    }

    @Override
    public void handleScroll(PanelLapState state, double deltaY) {
        Interface ui = module();
        if (ui != null
                && ModuleRenderUtil.scrollSettingsList(ui, 0.0F, 0.0F, 1.0F, lastMouseX, lastMouseY, deltaY)) {
            return;
        }
        state.scroll((float) deltaY * 18.0F);
    }
}
