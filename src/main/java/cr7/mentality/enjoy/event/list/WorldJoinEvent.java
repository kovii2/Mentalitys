package cr7.mentality.enjoy.event.list;

import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import cr7.mentality.enjoy.event.Event;


@Getter
public class WorldJoinEvent extends Event {
    private Minecraft client;
    private ClientLevel level;

    public WorldJoinEvent set(Minecraft client, ClientLevel level) {
        this.client = client;
        this.level = level;
        return this;
    }
}
