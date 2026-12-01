package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;


@Mixin(DisconnectedScreen.class)
public abstract class DisconnectedScreenMixin extends Screen {

    @Shadow @Final private LinearLayout layout;
    @Shadow @Final private Screen parent;

    @Unique private static ServerData lastServer = null;

    protected DisconnectedScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/LinearLayout;arrangeElements()V"))
    private void onAddElements(CallbackInfo ci) {
        if (this.minecraft != null && this.minecraft.getCurrentServer() != null) {
            lastServer = this.minecraft.getCurrentServer();
        }

        ServerData targetServer = (this.minecraft != null && this.minecraft.getCurrentServer() != null)
                ? this.minecraft.getCurrentServer()
                : lastServer;

        if (this.minecraft != null && this.minecraft.allowsMultiplayer() && targetServer != null) {
            Button reconnectButton = Button.builder(Component.literal("Reconnect"), b -> reconnect(targetServer))
                    .width(200)
                    .build();

            this.layout.addChild(reconnectButton);
        }
    }

    @Unique
    private void reconnect(ServerData server) {
        if (this.minecraft == null || server == null) return;
        ServerAddress address = ServerAddress.parseString(server.ip);

        for (Method method : ConnectScreen.class.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers()) && method.getName().equals("startConnecting")) {
                try {
                    method.setAccessible(true);
                    Class<?>[] params = method.getParameterTypes();
                    if (params.length == 5) {
                        method.invoke(null, this.parent, this.minecraft, address, server, false);
                        return;
                    } else if (params.length == 6) {
                        method.invoke(null, this.parent, this.minecraft, address, server, false, null);
                        return;
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }
}