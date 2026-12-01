package cr7.mentality.kitty.module.impl.movement.noweb;

import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.CobwebCollisionEvent;
import cr7.mentality.enjoy.mixin.accessor.ClientLevelAccessor;
import cr7.mentality.kitty.module.impl.movement.NoWeb;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class NoWebCollision extends Choice {

    public final CheckBox grimDesync = checkbox("Grim Desync", true);

    public NoWebCollision() {
        super("Full Ignore");
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof CobwebCollisionEvent cobweb) {
            if (grimDesync.getValue() && mc.player != null && mc.level != null && mc.getConnection() != null) {
                Direction dir = NoWeb.getDirectionToBlock(cobweb.getPos());
                BlockStatePredictionHandler handler = ((ClientLevelAccessor) mc.level).mentality$getPredictionHandler();
                try (BlockStatePredictionHandler updates = handler.startPredicting()) {
                    NetworkUtils.sendPacket(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, cobweb.getPos(), dir, updates.currentSequence()));
                }
            }
            cobweb.cancel();
        }
    }
}