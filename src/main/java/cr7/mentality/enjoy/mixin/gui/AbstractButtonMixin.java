package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.kitty.display.kidscry2day.Fallings;

@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin {

    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void mentality$renderOptionsButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick,
                                               CallbackInfo ci) {
        AbstractWidget widget = (AbstractWidget) (Object) this;
        if (!Fallings.shouldStyle(widget)) return;
        Fallings.drawButton(graphics, widget);
        ci.cancel();
    }
}
