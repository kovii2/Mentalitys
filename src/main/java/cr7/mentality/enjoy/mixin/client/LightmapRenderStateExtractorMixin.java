package cr7.mentality.enjoy.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import cr7.mentality.kitty.module.impl.utility.FullBright;
import cr7.mentality.kitty.module.impl.render.Ambience;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapRenderStateExtractorMixin {

    @Shadow
    private boolean needsUpdate;

    @Unique
    private boolean mentality$hadSkyEnvironment;

    @ModifyExpressionValue(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"), slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;gamma()Lnet/minecraft/client/OptionInstance;"), to = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;darknessEffectScale()Lnet/minecraft/client/OptionInstance;")))
    private Object dynamicFullBrightGamma(Object original) {
        return original instanceof Double gamma ? FullBright.modifyGamma(gamma) : original;
    }

    @Inject(method = "calculateDarknessScale", at = @At("HEAD"), cancellable = true)
    private void suppressDarkness(LivingEntity entity, float factor, float partialTick, CallbackInfoReturnable<Float> callback) {
        if (FullBright.shouldSuppressDarkness()) {
            callback.setReturnValue(0.0F);
        }
    }

    @Inject(method = "extract", at = @At("HEAD"))
    private void refreshSkyEnvironment(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        boolean active = Ambience.isLightmapActive();
        if (active || this.mentality$hadSkyEnvironment) {
            this.needsUpdate = true;
        }
        this.mentality$hadSkyEnvironment = active;
    }

    @Inject(method = "extract", at = @At("TAIL"))
    private void tintSkyLightmap(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        if (state.needsUpdate && Ambience.isLightmapActive()) {
            int color = Ambience.INSTANCE.getTargetLightmapColor();
            float r = (color >> 16 & 0xFF) / 255.0F;
            float g = (color >> 8 & 0xFF) / 255.0F;
            float b = (color & 0xFF) / 255.0F;

            state.skyLightColor = mentality$mutable(state.skyLightColor).set(r, g, b);
            state.needsUpdate = true;
        }
    }

    @Unique
    private static Vector3f mentality$mutable(Vector3fc current) {
        return current instanceof Vector3f mutable && current != LightmapRenderStateExtractor.WHITE ? mutable : new Vector3f();
    }
}