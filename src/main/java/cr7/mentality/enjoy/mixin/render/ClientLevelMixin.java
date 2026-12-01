package cr7.mentality.enjoy.mixin.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.Client;
import cr7.mentality.enjoy.event.list.EntityAddEvent;
import cr7.mentality.kitty.module.impl.utility.Removals;


@Mixin(ClientLevel.class)
public class ClientLevelMixin {

    @Inject(method = "tickWeatherEffects", at = @At("HEAD"), cancellable = true)
    private void onTickWeatherEffects(CallbackInfo ci) {
        if (Removals.INSTANCE != null && Removals.INSTANCE.isWeatherDisabled()) {
            ci.cancel();
        }
    }
    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
    private void onAddDestroyBlockEffect(BlockPos pos, BlockState blockState, CallbackInfo ci) {
        if (Removals.INSTANCE != null && Removals.INSTANCE.isBlockBreakParticlesDisabled()) {
            ci.cancel();
        }
    }
    @Inject(method = "addEntity", at = @At("HEAD"))
    private void onAddEntity(Entity entity, CallbackInfo ci) {
        EntityAddEvent event = new EntityAddEvent(entity);
        Client.INSTANCE.eventManager.call(event);
    }
    @Inject(method = "addBreakingBlockEffect", at = @At("HEAD"), cancellable = true)
    private void onAddBreakingBlockEffect(BlockPos pos, Direction direction, CallbackInfo ci) {
        if (Removals.INSTANCE != null && Removals.INSTANCE.isBlockBreakParticlesDisabled()) {
            ci.cancel();
        }
    }
}