package cr7.mentality.kitty.display.mainmenu;

import net.minecraft.client.Minecraft;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.MenuRenderEvent;
import cr7.mentality.kitty.render.util.Render2DUtil;



public final class PanelLapRenderHandler {
    @EventTarget
    public void пошелкатынахуйкомпоти(MenuRenderEvent event) {
        Minecraft minecraft = event.getClient();
        RenderExtend.enter2D(event.getGui(), event.getGuiGraphicsExtractor(), event.getDeltaTracker());
        try {int screenWidth = minecraft.getWindow().getGuiScaledWidth();int screenHeight = minecraft.getWindow().getGuiScaledHeight();Render2DUtil.beginFrame();
            PanelRefractions.render(minecraft, event.getGuiGraphicsExtractor(), screenWidth, screenHeight);Render2DUtil.flush();
        } finally {
            RenderExtend.exit2D();}
    }
}