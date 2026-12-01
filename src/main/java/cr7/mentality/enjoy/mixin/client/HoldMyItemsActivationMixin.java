package cr7.mentality.enjoy.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.kitty.module.impl.render.HoldMyItems;


@Pseudo
@Mixin(targets = "com.holdmylua.source.compat.HoldMyItemsActivation", remap = false)
public abstract class HoldMyItemsActivationMixin {
    @Inject(method = "isEnabled", at = @At("HEAD"), cancellable = true, remap = false)
    private static void redirectIsEnabled(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(HoldMyItems.isActive());
    }
}