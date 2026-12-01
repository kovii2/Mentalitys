package cr7.mentality.enjoy.mixin.client;

import cr7.mentality.enjoy.event.EventManager;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.Client;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.auxiliary.network.NetworkUtils;


@Mixin(Connection.class)
public class ConnectionMixin {

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V", at = @At("HEAD"), cancellable = true)
    private void onSend(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
        if (NetworkUtils.getPackets().remove(packet)) {
            return;
        }
        if (NetworkUtils.shouldCancel(packet)) {
            ci.cancel();
            return;
        }
        PacketEvent event = new PacketEvent(PacketEvent.Type.SEND, packet);
        EventManager.call(event);

        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void onReceive(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        PacketEvent event = new PacketEvent(PacketEvent.Type.RECEIVE, packet);
        EventManager.call(event);

        if (event.isCancelled()) {
            ci.cancel();
        }
    }
}