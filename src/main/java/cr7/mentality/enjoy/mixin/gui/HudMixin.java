package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.Client;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.render.sys2d.Render2DLayers;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.module.impl.render.CustomCrosshair;


@Mixin(Hud.class)
public abstract class HudMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private void extractSelectedItemName(final GuiGraphicsExtractor graphics) {
    }

    @Unique
    private static final Render2DEvent EVENT = new Render2DEvent();

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void onExtractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, DeltaTracker deltaTracker, CallbackInfo ci) {
        RenderExtend.enter2D(null, guiGraphicsExtractor, deltaTracker);
        try {
            Render2DUtil.beginFrame();
            Client.getInstance().getEventManager().call(EVENT.set(this.minecraft, guiGraphicsExtractor, deltaTracker));

            Render2DLayers.nextLayer();

            if (guiGraphicsExtractor != null) {
                HudManager.getInstance().renderHud(EVENT);
                Render2DUtil.flush();
            }
        } finally {
            RenderExtend.exit2D();
        }
    }
    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void cancelVanillaCrosshair(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        CustomCrosshair crosshair = CustomCrosshair.INSTANCE;
        if (crosshair != null && crosshair.isEnabled() && crosshair.hasPixels()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void cancelVanillaEffect(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        HudElement potion = HudManager.getInstance().getElement("Potions");
        if (potion != null && potion.isEnabled()) {
            if (this.minecraft.gameMode != null && this.minecraft.gameMode.getPlayerMode() != GameType.SPECTATOR) {
                this.extractSelectedItemName(graphics);
            }
            ci.cancel();
        }
    }
}