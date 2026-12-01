package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.display.hud.impl.ScoreboardHud;


@Mixin(Scoreboard.class)
public abstract class ScoreboardMixin {

    @Inject(method = "getDisplayObjective", at = @At("HEAD"), cancellable = true)
    private void onGetDisplayObjective(DisplaySlot slot, CallbackInfoReturnable<Objective> cir) {
        if (slot == DisplaySlot.SIDEBAR && !ScoreboardHud.bypassSidebarCancel) {
            if (HudManager.getInstance().isElementEnabled("Scoreboard")) {
                cir.setReturnValue(null);
            }
        }
    }
}