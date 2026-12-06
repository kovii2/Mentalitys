package cr7.mentality.kitty.render.sys2d;

import cr7.mentality.kitty.render.util.Render2DUtil;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import cr7.mentality.enjoy.RenderExtend;


public final class Render2DLayers {

    private Render2DLayers() {
    }

    public static void nextLayer() {
        Render2DUtil.flush();
        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor != null) {
            Render2DUtil.beginFrame();
            extractor.nextStratum();
        }
    }
}
