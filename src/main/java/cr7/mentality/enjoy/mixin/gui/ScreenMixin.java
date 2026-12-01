package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.Client;
import cr7.mentality.enjoy.event.list.ScreenCloseEvent;


@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Unique
    private static final ScreenCloseEvent SCREEN_CLOSE_EVENT = new ScreenCloseEvent();
    @Shadow
    @Final
    protected Minecraft minecraft;
    @Inject(method = "onClose", at = @At("HEAD"), cancellable = true)
    private void onClose(CallbackInfo ci) {
        Client.INSTANCE.eventManager.call(SCREEN_CLOSE_EVENT.set(this.minecraft, (Screen) (Object) this)).isCancelled();
    }

}
