package cr7.mentality.enjoy.mixin.client;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import cr7.mentality.Client;
import cr7.mentality.enjoy.event.list.FireworkEvent;

@Mixin(FireworkRocketEntity.class)
public abstract class FireworkRocketEntityMixin {

    @Shadow
    public LivingEntity attachedToEntity;

    @ModifyArg(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"),
            index = 0
    )
    private Vec3 modifyBoostedVelocity(Vec3 velocity) {
        if (this.attachedToEntity == null) {
            return velocity;
        }

        FireworkEvent event = new FireworkEvent(this.attachedToEntity, this.attachedToEntity.getDeltaMovement(), velocity);
        Client.getInstance().getEventManager().call(event);
        return event.getVelocity();
    }
}