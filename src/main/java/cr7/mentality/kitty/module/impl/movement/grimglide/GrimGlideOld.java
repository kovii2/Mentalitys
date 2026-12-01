package cr7.mentality.kitty.module.impl.movement.grimglide;

import cr7.mentality.enjoy.event.list.UpdateVelocityEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.kitty.module.impl.movement.GrimGlide;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class GrimGlideOld extends Choice {

    private int teleportDelay = 0;
    private boolean teleported = false;

    public GrimGlideOld() {
        super("Старый");
    }

    @Override
    public void onEvent(Event event) {
        if (mc.player == null) return;

        if (event instanceof UpdateVelocityEvent elytraEvent) {
            if (elytraEvent.getEntity() instanceof LocalPlayer player) {
                if (!player.onGround() && player.isFallFlying()) {
                    elytraEvent.setOldVelocity(GrimGlide.calculateGlideVelocity(player));
                }
            }
            return;
        }

        if (event instanceof PacketEvent packetEvent) {
            if (packetEvent.isReceive() && packetEvent.is(ClientboundPlayerPositionPacket.class)) {
                this.teleportDelay = 2;
                this.teleported = true;
            }

            if (packetEvent.isSend() && packetEvent.is(ServerboundMovePlayerPacket.class) && !mc.player.onGround()) {
                if (mc.player.isFallFlying() && this.teleportDelay == 0 && !this.teleported) {
                    NetworkUtils.sendPacket(new ServerboundMovePlayerPacket.StatusOnly(true, true));
                    packetEvent.cancel();
                }
                this.teleported = false;
            }
            return;
        }

        if (event instanceof PlayerInputEvent) {
            if (this.teleportDelay > 0) {
                this.teleportDelay--;
            }
        }
    }
}