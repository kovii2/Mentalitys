package cr7.mentality.enjoy.event.list;

import lombok.Getter;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import cr7.mentality.enjoy.event.Event;

@Getter
public final class Render2DEvent extends Event {
    private Minecraft client;
    private GuiGraphicsExtractor guiGraphicsExtractor;
    private DeltaTracker deltaTracker;

    public Render2DEvent set(Minecraft client, GuiGraphicsExtractor guiGraphicsExtractor, DeltaTracker deltaTracker) {
        this.client = client;
        this.guiGraphicsExtractor = guiGraphicsExtractor;
        this.deltaTracker = deltaTracker;
        return this;
    }

}