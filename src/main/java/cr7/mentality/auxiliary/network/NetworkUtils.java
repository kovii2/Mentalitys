package cr7.mentality.auxiliary.network;

import cr7.mentality.cc.Angle;
import lombok.experimental.UtilityClass;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.world.entity.player.Input;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

import static cr7.mentality.IMinecraft.mc;

@UtilityClass
public class NetworkUtils {

    private static final Set<Packet<?>> silentPackets = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final List<CommandFilter> commandFilters = new CopyOnWriteArrayList<>();
    private static final List<Predicate<Packet<?>>> packetFilters = new CopyOnWriteArrayList<>();

    @FunctionalInterface
    public interface CommandFilter {
        boolean shouldCancel(String command);
    }

    public static Set<Packet<?>> getPackets() {
        return silentPackets;
    }

    public static void registerCommandFilter(CommandFilter filter) {
        commandFilters.add(filter);
    }

    public static void unregisterCommandFilter(CommandFilter filter) {
        commandFilters.remove(filter);
    }

    public static void registerPacketFilter(Predicate<Packet<?>> filter) {
        packetFilters.add(filter);
    }

    public static void unregisterPacketFilter(Predicate<Packet<?>> filter) {
        packetFilters.remove(filter);
    }
    public void sendAngle(Angle angle) {
        sendPacket(new ServerboundMovePlayerPacket.Rot( angle.getYaw(), angle.getPitch(), mc.player.onGround(), mc.player.horizontalCollision) {});
    }
    public static String extractCommand(Packet<?> packet) {
        if (packet == null) return null;

        if (packet instanceof ServerboundChatCommandPacket cmd) {
            return cmd.command();
        }

        if (packet instanceof ServerboundChatPacket chat) {
            String msg = chat.message();
            if (msg.startsWith("/")) {
                return msg.substring(1);
            }
        }

        String className = packet.getClass().getSimpleName();
        if (className.contains("ChatCommand")) {
            try {
                for (Field f : packet.getClass().getDeclaredFields()) {
                    if (f.getType() == String.class) {
                        f.setAccessible(true);
                        String val = (String) f.get(packet);
                        if (val != null && !val.isEmpty()) {
                            return val.startsWith("/") ? val.substring(1) : val;
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }

        return null;
    }


    public static boolean shouldCancel(Packet<?> packet) {
        String command = extractCommand(packet);
        if (command != null) {
            for (CommandFilter filter : commandFilters) {
                if (filter.shouldCancel(command)) {
                    return true;
                }
            }
        }

        for (Predicate<Packet<?>> filter : packetFilters) {
            if (filter.test(packet)) {
                return true;
            }
        }

        return false;
    }

    public static void sendPacket(Packet<?> packet) {
        ClientPacketListener cl = mc.getConnection();
        if (cl != null ) {
            mc.getConnection().send(packet);
        }
    }
    public UUID offlineUUID(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }
    public static void sendInputPacket(boolean forward, boolean backward, boolean left, boolean right, boolean jump, boolean sneak, boolean sprint) {
            Input input = new Input(forward, backward, left, right, jump, sneak, sprint);
            mc.getConnection().send(new ServerboundPlayerInputPacket(input));

    }
    public void sendOnlySneak(boolean sneak) {
        Input playerInput = mc.player.input.keyPresses;
        sendInputPacket(playerInput.forward(), playerInput.backward(), playerInput.left(), playerInput.right(), playerInput.jump(), sneak, playerInput.sprint());
    }
    public static void sendSilentPacket(Packet<?> packet) {
        if (mc.getConnection() != null && packet != null) {
            silentPackets.add(packet);
            mc.getConnection().send(packet);
        }
    }
}