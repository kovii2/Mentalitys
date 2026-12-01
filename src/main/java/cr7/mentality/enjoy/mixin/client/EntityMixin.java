package cr7.mentality.enjoy.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.list.EntityMoveEvent;
import cr7.mentality.kitty.module.impl.utility.AntiPush;
import cr7.mentality.kitty.module.impl.render.FreeLook;


@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "getViewVector", at = @At("HEAD"), cancellable = true)
    private void onGetViewVector(float partialTicks, CallbackInfoReturnable<Vec3> cir) {
        Entity self = (Entity) (Object) this;
        Minecraft mc = Minecraft.getInstance();

        if (self == mc.player && RotationHandler.isActive()) {
            float pitch = RotationHandler.getServerPitch();
            float yaw = RotationHandler.getServerYaw();

            float f = pitch * ((float) Math.PI / 180F);
            float g = -yaw * ((float) Math.PI / 180F);
            float h = Mth.cos(g);
            float i = Mth.sin(g);
            float j = Mth.cos(f);
            float k = Mth.sin(f);

            cir.setReturnValue(new Vec3(i * j, -k, h * j));
        }
    }
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void onEntityTurn(double yRot, double xRot, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && FreeLook.INSTANCE != null && FreeLook.INSTANCE.isActive()) {
            FreeLook.INSTANCE.handleTurn(yRot, xRot);
            ci.cancel();
        }
    }
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 onMove(Vec3 movement, MoverType type) {
        if ((Object) this == Minecraft.getInstance().player) {
            EntityMoveEvent event = new EntityMoveEvent(movement, type);
            EventManager.call(event);
            return event.getMovement();
        }
        return movement;
    }
    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void onPush(Entity entity, CallbackInfo ci) {
        if (AntiPush.INSTANCE.isEnabled() && AntiPush.INSTANCE.modes.isEnabled("Entity")) {
            Entity self = (Entity) (Object) this;
            Minecraft mc = Minecraft.getInstance();

            if (self == mc.player || entity == mc.player) {
                ci.cancel();
            }
        }
    }


    @Inject(method = "isPushedByFluid", at = @At("HEAD"), cancellable = true)
    private void onIsPushedByFluid(CallbackInfoReturnable<Boolean> cir) {
        if (AntiPush.INSTANCE.isEnabled() && AntiPush.INSTANCE.modes.isEnabled("Water")) {
            Entity self = (Entity) (Object) this;
            if (self == Minecraft.getInstance().player) {
                cir.setReturnValue(false);
            }
        }
    }
}