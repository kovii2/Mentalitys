package cr7.mentality.enjoy.mixin.render;

import cr7.mentality.kitty.module.impl.utility.BetterMinecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;

@Mixin(BossHealthOverlay.class)
public class BossHealthOverlayMixin {

    @Shadow
    @Final
    private Map<UUID, LerpingBossEvent> events;

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void onExtractRenderState(GuiGraphicsExtractor extractor, CallbackInfo ci) {
        if (BetterMinecraft.INSTANCE != null && BetterMinecraft.INSTANCE.isEnabled() && BetterMinecraft.INSTANCE.modes.isEnabled("BossBar")) {
            BetterMinecraft.INSTANCE.evnts = this.events;
            ci.cancel();
        }
    }
}