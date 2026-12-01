package cr7.mentality.enjoy.mixin.gui;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import cr7.mentality.kitty.display.mainmenu.title.CustomTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.auxiliary.render.renders.MenuBacks;

import java.util.function.Supplier;


@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {

    @Unique
    private boolean mentality$backdropCaptured;

    @Inject(method = "prepare", at = @At("HEAD"))
    private void mentality$resetBackdrop(CallbackInfo ci) {
        this.mentality$backdropCaptured = false;
    }

    @WrapOperation(
            method = "draw",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/render/GuiRenderer;executeDrawRange(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/pipeline/RenderTarget;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;II)V"
            )
    )
    private void mentality$captureBackdropBeforeGlassRuns(
            GuiRenderer instance,
            Supplier<String> label,
            RenderTarget mainRenderTarget,
            GpuBufferSlice dynamicTransforms,
            int startIndex,
            int endIndex,
            Operation<Void> original
    ) {
        if (startIndex == 0 && Minecraft.getInstance().gui.screen() instanceof CustomTitleScreen menu) {
            menu.renderBackground(mainRenderTarget.width, mainRenderTarget.height);
        }

        if (!this.mentality$backdropCaptured) {
            this.mentality$backdropCaptured = true;
            if (!MenuBacks.consumeWorldCapture() && MenuBacks.blurRequestedThisFrame()) {
                MenuBacks.captureNow(mainRenderTarget);
            }
        }

        original.call(instance, label, mainRenderTarget, dynamicTransforms, startIndex, endIndex);
    }
}