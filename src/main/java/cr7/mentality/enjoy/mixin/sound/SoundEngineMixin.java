package cr7.mentality.enjoy.mixin.sound;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.enjoy.mixin.accessor.ChannelAccessor;
import cr7.mentality.kitty.module.impl.utility.PhysicSound;

import java.util.Map;


@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {

    @Shadow @Final
    private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Inject(method = "destroy", at = @At("HEAD"))
    private void onDestroy(CallbackInfo ci) {
        if (PhysicSound.INSTANCE != null) {
            PhysicSound.INSTANCE.invalidate();
        }
    }

    @Inject(method = "play", at = @At("RETURN"))
    private void onPlay(SoundInstance instance, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        SoundEngine.PlayResult result = cir.getReturnValue();
        if (result == SoundEngine.PlayResult.STARTED || result == SoundEngine.PlayResult.STARTED_SILENTLY) {
            ChannelAccess.ChannelHandle handle = this.instanceToChannel.get(instance);
            if (handle != null) {
                handle.execute((channel) -> {
                    int sourceId = ((ChannelAccessor) channel).getSource();
                    if (PhysicSound.INSTANCE != null && PhysicSound.INSTANCE.isEnabled()) {
                        PhysicSound.INSTANCE.processAcoustics(sourceId, instance);
                    } else if (PhysicSound.INSTANCE != null) {
                        PhysicSound.INSTANCE.reset(sourceId);
                    }
                });
            }
        }
    }
}