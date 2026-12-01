package cr7.mentality.enjoy.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.kitty.module.impl.utility.Assist;


@Mixin(Minecraft.class)
public abstract class MinecraftDisconnectMixin {

    @Shadow
    public abstract void disconnectFromWorld(Component reason);

    @Inject(method = "disconnectFromWorld(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), cancellable = true)
    private void onDisconnectFromWorld(Component reason, CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (Assist.INSTANCE != null && Assist.INSTANCE.shouldConfirmDisconnect()) {ci.cancel();
            mc.gui.setScreen(new ConfirmScreen(
                    confirmed -> {
                        if (confirmed) {
                            Assist.INSTANCE.setBypassDisconnect(true);this.disconnectFromWorld(reason);
                        } else {
                            Assist.INSTANCE.setBypassDisconnect(false);mc.gui.setScreen(new PauseScreen(true));}
                    },
                    Component.literal("Подтверждение выхода"),
                    Component.literal("Вы находитесь в PvP-режиме!\nВы точно хотите выйти с сервера?"),
                    Component.literal("Выйти").withColor(ColorUtil.rgba(255, 0, 0,255)),
                    Component.literal("Остаться").withColor(ColorUtil.rgba(0, 255, 0,255))
            ));
        }
    }
}