package cr7.mentality.kitty.display.mainmenu.tabs;

import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.PanelLapState;
import cr7.mentality.kitty.display.mainmenu.panels.AutoBuyTabRenderer;

public class AutoBuyTab extends PanelTab {
    public AutoBuyTab() {
        super(PanelLapState.Tab.AUTOBUY, "AutoBuy", IconUse.HOME);
    }

    @Override
    public void open(PanelLapState state) {
        state.openAutoBuyTab();
    }

    @Override
    public void render(PanelLapState state, float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        AutoBuyTabRenderer.render(x, y, width, height, mouseX, mouseY, alpha);
    }

    @Override
    public boolean mouseClicked(PanelLapState state, float x, float y, float width, float height, int mouseX, int mouseY, int button) {
        return AutoBuyTabRenderer.handleMouseClick(x, y, width, mouseX, mouseY, button);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int button) {
        AutoBuyTabRenderer.handleMouseRelease();
    }

    @Override
    public void handleScroll(PanelLapState state, double deltaY) {
        AutoBuyTabRenderer.handleScroll(deltaY);
    }
}