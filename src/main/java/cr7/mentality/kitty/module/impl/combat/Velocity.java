package cr7.mentality.kitty.module.impl.combat;

import net.minecraft.core.Direction;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;

import java.util.ArrayList;
import java.util.List;

public class Velocity extends Module {

    public static Velocity INSTANCE;

    private final ModeSetting mode = mode("Mode", "Vanilla", "Vanilla", "Grim Cancel", "Grim New");

    private boolean waitingTransaction = false;
    private final List<Integer> transactions = new ArrayList<>();
    private long lastTransactionTime = 0L;

    private boolean grimNewFlag = false;
    private int grimLookTicks = 0;

    public Velocity() {
        super("Velocity", "Не отталкивить", Category.COMBAT);sub("Rage");
        INSTANCE = this;
    }

    @Override
    public void onDisable() {
        if (!transactions.isEmpty()) {
            for (int id : transactions) {
                NetworkUtils.sendPacket(new ServerboundPongPacket(id));
            }
            transactions.clear();
        }
        waitingTransaction = false;
        grimNewFlag = false;
        grimLookTicks = 0;
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (!inGame() || player() == null) return;

        if (!event.isSend()) {

            if (mode.is("Vanilla")) {
                if (event.is(ClientboundSetEntityMotionPacket.class)) {
                    ClientboundSetEntityMotionPacket packet = (ClientboundSetEntityMotionPacket) event.getPacket();
                    if (packet.id() == player().getId()) {
                        event.setCancelled(true);
                    }
                }
            }

            else if (mode.is("Grim Cancel")) {
                if (event.is(ClientboundSetEntityMotionPacket.class)) {
                    ClientboundSetEntityMotionPacket packet = (ClientboundSetEntityMotionPacket) event.getPacket();
                    if (packet.id() == player().getId()) {
                        event.setCancelled(true);
                        waitingTransaction = true;
                    }
                }

                if (event.is(ClientboundPingPacket.class)) {
                    if (waitingTransaction) {
                        ClientboundPingPacket ping = (ClientboundPingPacket) event.getPacket();
                        transactions.add(ping.getId());
                        waitingTransaction = false;
                        lastTransactionTime = System.currentTimeMillis();
                        event.setCancelled(true);
                    }
                }

                if (event.is(ClientboundPlayerPositionPacket.class)) {
                    for (int id : transactions) {
                        NetworkUtils.sendPacket(new ServerboundPongPacket(id));
                    }
                    transactions.clear();
                }
            }

            else if (mode.is("Grim New")) {
                if (event.is(ClientboundPlayerPositionPacket.class)) {
                    grimLookTicks = 5;
                }

                if (event.is(ClientboundSetEntityMotionPacket.class)) {
                    if (grimLookTicks > 0) {
                        grimLookTicks--;
                        return;
                    }

                    ClientboundSetEntityMotionPacket packet = (ClientboundSetEntityMotionPacket) event.getPacket();
                    if (packet.id() == player().getId()) {
                        event.setCancelled(true);
                        grimNewFlag = true;
                    }
                }
            }
        }
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (!inGame() || player() == null) return;

        if (event.getPhase() == PlayerTickEvent.Phase.PRE) {

            if (mode.is("Grim Cancel")) {
                if (!transactions.isEmpty() && System.currentTimeMillis() - lastTransactionTime >= 500) {
                    NetworkUtils.sendPacket(new ServerboundPongPacket(transactions.remove(0)));
                    lastTransactionTime = System.currentTimeMillis();
                }
            }

            if (mode.is("Grim New")) {
                if (grimNewFlag && grimLookTicks <= 0) {
                    NetworkUtils.sendPacket(new ServerboundMovePlayerPacket.PosRot(
                            player().getX(),
                            player().getY(),
                            player().getZ(),
                            player().getYRot(),
                            player().getXRot(),
                            player().onGround(),
                            player().horizontalCollision
                    ));

                    NetworkUtils.sendPacket(new ServerboundPlayerActionPacket(
                            ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
                            player().blockPosition(),
                            Direction.DOWN
                    ));

                    grimNewFlag = false;
                }
            }
        }
    }

   
}