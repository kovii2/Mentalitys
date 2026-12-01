package cr7.mentality.enjoy.mixin.client;

import cr7.mentality.kitty.module.impl.utility.BetterMinecraft;
import cr7.mentality.kitty.module.impl.utility.ExtraTab;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {

    @Shadow @Nullable private Component header;
    @Shadow @Nullable private Component footer;

    @Unique private boolean mentality$tabPushed = false;


    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void onExtractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int width, Scoreboard scoreboard, Objective objective, CallbackInfo ci) {
        if (BetterMinecraft.INSTANCE != null && BetterMinecraft.INSTANCE.isTabAnimation()) {
            float offsetY = BetterMinecraft.INSTANCE.getTabOffsetY(50.0F);
            guiGraphicsExtractor.pose().pushMatrix();
            guiGraphicsExtractor.pose().translate(0.0F, offsetY);
            this.mentality$tabPushed = true;
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void onPostExtractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int width, Scoreboard scoreboard, Objective objective, CallbackInfo ci) {
        if (this.mentality$tabPushed) {
            guiGraphicsExtractor.pose().popMatrix();
            this.mentality$tabPushed = false;
        }
    }

    @ModifyConstant(method = "getPlayerInfos", constant = @Constant(longValue = 80L))
    private long modifyMaxPlayersLimit(long original) {
        if (ExtraTab.INSTANCE != null && ExtraTab.INSTANCE.isEnabled()) {
            return ExtraTab.INSTANCE.getMaxPlayers();
        }
        return original;
    }

    @ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = 20), require = 0)
    private int modifyRowsPerCol(int original) {
        if (ExtraTab.INSTANCE != null && ExtraTab.INSTANCE.isEnabled()) {
            return ExtraTab.INSTANCE.getPlayersPerColumn();
        }
        return original;
    }
}