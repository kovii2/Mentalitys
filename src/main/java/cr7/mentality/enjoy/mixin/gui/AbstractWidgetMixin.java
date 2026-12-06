package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.kitty.display.kidscry2day.Fallings;

@Mixin(AbstractWidget.class)
public abstract class AbstractWidgetMixin {

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void mentality$segmentClick(MouseButtonEvent event, boolean doubleClick,
                                        CallbackInfoReturnable<Boolean> cir) {
        AbstractWidget widget = (AbstractWidget) (Object) this;
        if (Fallings.handleSegmentClick(widget, event.x(), event.y())) {
            cir.setReturnValue(true);
        }
    }
}
