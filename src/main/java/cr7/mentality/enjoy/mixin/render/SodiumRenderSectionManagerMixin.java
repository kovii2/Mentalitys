package cr7.mentality.enjoy.mixin.render;

import cr7.mentality.kitty.module.impl.render.Ambience;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager", remap = false)
public class SodiumRenderSectionManagerMixin {
    @Inject(method = "getSearchDistance", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void overrideSodiumSearchDistance(CallbackInfoReturnable<Float> cir) {
        if (Ambience.INSTANCE != null && Ambience.INSTANCE.isCustomFogEnabled()) {
            cir.setReturnValue(Ambience.INSTANCE.getFogEnd() + 16.0F);
        }
    }
}