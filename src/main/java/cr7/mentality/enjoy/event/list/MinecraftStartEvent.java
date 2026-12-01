package cr7.mentality.enjoy.event.list;

import lombok.Getter;
import net.minecraft.client.Minecraft;
import cr7.mentality.enjoy.event.Event;


@Getter
public final class MinecraftStartEvent extends Event {
    private Minecraft client;

    public MinecraftStartEvent set(Minecraft client) {
        this.client = client;
        return this;
    }
}
