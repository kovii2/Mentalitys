package cr7.mentality.auxiliary.client.clients;

import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.network.NetworkUtils;
import lombok.experimental.UtilityClass;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

@UtilityClass
public class AntiBotUtility implements IMinecraft {
    public boolean isBoot(Player p) {
        if (p == null || mc == null) return false;
        if (p instanceof AbstractClientPlayer pl) {
            return pl.getGameProfile().properties().isEmpty()|| !NetworkUtils.offlineUUID(pl.getGameProfile().name()).equals(pl.getUUID());
        }
        return false;
    }
}
