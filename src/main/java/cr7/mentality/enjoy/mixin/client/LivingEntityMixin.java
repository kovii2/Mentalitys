package cr7.mentality.enjoy.mixin.client;

import cr7.mentality.Client;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.list.JumpEvent;
import cr7.mentality.enjoy.event.list.UpdateVelocityEvent;
import cr7.mentality.kitty.module.impl.render.PopEffect;
import cr7.mentality.kitty.module.impl.utility.Removals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import cr7.mentality.kitty.module.impl.movement.WaterSpeed;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(value = LivingEntity.class, priority = 1100)
public abstract class LivingEntityMixin {
    @ModifyVariable(method = "setSprinting", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private boolean setSprintingHook(boolean sprinting) {
        Minecraft mc = Minecraft.getInstance();

        if (WaterSpeed.INSTANCE != null && WaterSpeed.INSTANCE.isEnabled()) {
            if (mc.player != null && mc.level != null && (Object) this == mc.player) {
                BlockPos blockPos = BlockPos.containing(mc.player.getX(), mc.player.getY() - 0.5, mc.player.getZ());
                if (mc.player.isInWater() || mc.level.getBlockState(blockPos).getBlock() instanceof LiquidBlock) {
                    return true;
                }
            }
        }

        return sprinting;
    }
    @Inject(method = "getEffectBlendFactor", at = @At("HEAD"), cancellable = true)
    private void onGetEffectBlendFactor(Holder<MobEffect> effect, float partialTick, CallbackInfoReturnable<Float> cir) {
        if ((Object) this == Minecraft.getInstance().player && Removals.INSTANCE != null && Removals.INSTANCE.isBadEffectsDisabled()) {
            cir.setReturnValue(0.0F);
        }
    }
    @Inject(method = "jumpFromGround", at = @At("HEAD"))
    private void onPlayerJump(CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player) {
            JumpEvent event = new JumpEvent(player);
            EventManager.call(event);
            if (event.isCancelled()) ci.cancel();
        }
    }
    @Inject(method = "die", at = @At("HEAD"))
    private void onEntityDie(CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        PopEffect popEffect = Client.INSTANCE.moduleManager.getModule(PopEffect.class);
        if (popEffect != null && popEffect.isEnabled()) {
            popEffect.onEntityKill(entity);
        }
    }
    @Inject(method = "updateFallFlyingMovement", at = @At("RETURN"), cancellable = true)
    private void onsetvelocity(Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
        UpdateVelocityEvent event = new UpdateVelocityEvent((LivingEntity) (Object)this, (Vec3)cir.getReturnValue());
        EventManager.call(event);
        Vec3 velocity = event.getOldVelocity();
        cir.setReturnValue(velocity);
    }

}