package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.MoveEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;

public class AirStuck extends Module {
    private final ModeSetting mode = mode("Mode", "CancelPacket", "CancelPacket", "Motion");

    public AirStuck() {
        super("AirStuck", "Замораживает тебя как глыбу", Category.UTILITY);
        sub("Player");
    }

    @Override
    protected void onEnable() {
        resetMotion();
    }

    @Override
    protected void onDisable() {
        resetMotion();
    }

    private void resetMotion() {
        if (mc.player == null) return;
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.fallDistance = 0.0F;
    }

    @Override
    public void onEvent(Event event) {
        if (mc.player == null) return;

        if (event instanceof PlayerTickEvent tick) {
            if (tick.isPost()) {resetMotion();
                return;}
            if (mode.is("CancelPacket") && mc.player.tickCount % 10 == 0) {NetworkUtils.sendSilentPacket(new ServerboundMovePlayerPacket.StatusOnly(mc.player.onGround(), mc.player.horizontalCollision));}
            return;
        }

        if (event instanceof MoveEvent e) {
            e.setX(0.0D);
            e.setY(0.0D);
            e.setZ(0.0D);
            e.setCancelled(true);
            mc.player.setDeltaMovement(Vec3.ZERO);
            return;
        }

        if (event instanceof PacketEvent packet && packet.isSend() && mode.is("CancelPacket")) {
            if (packet.getPacket() instanceof ServerboundMovePlayerPacket.Pos || packet.getPacket() instanceof ServerboundMovePlayerPacket.PosRot) {
                packet.setCancelled(true);
            }
        }
    }
}
