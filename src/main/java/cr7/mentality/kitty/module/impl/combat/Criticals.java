package cr7.mentality.kitty.module.impl.combat;

import cr7.mentality.Client;
import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.GameTickEvent;
import cr7.mentality.kitty.module.impl.movement.Timer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos;
import net.minecraft.world.level.block.Blocks;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.movement.NoWeb;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;


public class Criticals extends Module {
    public static Criticals INSTANCE;
    public boolean timer;
    public final ModeSetting mode = mode("Режим", "NewNcp", "NewNcp", "Ncp", "Grim","Rw");

    public Criticals() {
        super("Criticals", "Криты не да", Category.COMBAT);sub("Rage");
        INSTANCE = this;
    }

    @Override
    public void onEvent(Event event) {
        if (mc.player == null || mc.level == null || mc.player.connection == null) return;

        if (mc.player.isInWater() || mc.player.isInLava() || mc.player.isFallFlying()) {
            return;
        }
        if (event instanceof AttackEvent) {
            if (isInCobweb() && mode.is("Rw")) {
                double x = mc.player.getX();
                double y = mc.player.getY();
                double z = mc.player.getZ();
                int groundY = -1;

                for (int i = mc.player.blockPosition().getY(); i > 0; i--) {
                    if (mc.level.getBlockState(new BlockPos(mc.player.blockPosition().getX(), i, mc.player.blockPosition().getZ())).isSolid()) {
                        groundY = i;
                        break;
                    }
                }

                if (groundY != mc.player.getY()) {
                    NetworkUtils.sendSilentPacket(new Pos(x, y - 0.03, z, false, false));
                    Client.Timer = 0.5F;
                    this.timer = true;
                    return;
                }
            }

            switch (this.mode.getValue()) {
                case "NewNcp" -> {
                    if (mc.player.onGround()) {
                        sendPos(0.000000271875, false);
                        sendPos(0.0, false);
                    }
                }

                case "Ncp" -> {
                    if (mc.player.onGround()) {
                        sendPos(0.0625D, false);
                        sendPos(0.0, false);
                    }
                }

                case "Grim" -> {
                    if (!mc.player.onGround()) {
                        sendPosRot(-0.000001, true);
                    }
                }
            }
        }
        if (event instanceof GameTickEvent && this.timer && mode.is("Rw")) {
            Client.Timer =1.0F;
            timer= false;
        }
    }

    private void sendPos(double yDelta, boolean onGround) {
        if (mc.player == null || mc.player.connection == null) return;
        double x = mc.player.getX();
        double y = mc.player.getY() + yDelta;
        double z = mc.player.getZ();

        mc.player.connection.send(new ServerboundMovePlayerPacket.Pos(x, y, z, onGround, false));
    }

    private void sendPosRot(double yDelta, boolean onGround) {
        if (mc.player == null || mc.player.connection == null) return;
        double x = mc.player.getX();
        double y = mc.player.getY() + yDelta;
        double z = mc.player.getZ();

        mc.player.connection.send(new ServerboundMovePlayerPacket.PosRot(x, y, z, mc.player.getYRot(), mc.player.getXRot(), onGround, false));
    }

    private boolean isInCobweb() {
        if (mc.player == null || mc.level == null) return false;
        try {
            if (NoWeb.isInCobweb()) return true;
        } catch (Throwable ignored) {}

        return mc.level.getBlockState(mc.player.blockPosition()).is(Blocks.COBWEB)
                || mc.level.getBlockState(mc.player.blockPosition().above()).is(Blocks.COBWEB);
    }
}