package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.input.InputWithModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.kitty.display.kidscry2day.Fallings;

@Mixin(CycleButton.class)
public abstract class CycleButtonMixin {

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void mentality$noCyclePress(InputWithModifiers input, CallbackInfo ci) {
        if (Fallings.screenActive
                && Fallings.hasSegments((AbstractWidget) (Object) this)) {
            ci.cancel();
        }
    }
}
