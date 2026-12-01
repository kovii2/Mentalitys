package cr7.mentality.enjoy.mixin.client;

import cr7.mentality.Client;
import cr7.mentality.kitty.module.impl.movement.Sprint;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerMixin {
    @Inject(method = "causeExtraKnockback", at = @At("HEAD"), cancellable = true)
    private void onTick(CallbackInfo ci) {
        if (Client.getInstance().moduleManager.getModule(Sprint.class).isEnabled()
                && Client.getInstance().moduleManager.getModule(Sprint.class).getKeepSprint().get()) {
            ci.cancel();
        }
    }
}
