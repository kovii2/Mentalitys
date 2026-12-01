package cr7.mentality.enjoy.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.list.*;
import cr7.mentality.kitty.module.impl.movement.Sprint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.kitty.module.impl.movement.NoSlow;
import cr7.mentality.kitty.module.impl.utility.AntiPush;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {

    @Shadow @Final protected Minecraft minecraft;

    private static final PreMotionEvent PRE_MOTION = new PreMotionEvent();
    private static final PostMotionEvent POST_MOTION = new PostMotionEvent();

    private float cachedYaw;
    private float cachedPitch;
    private double cachedX;
    private double cachedY;
    private double cachedZ;
    private boolean cachedOnGround;
    private boolean cachedHorizontalCollision;
    @Unique
    private boolean spoofgr;
    @Unique
    private boolean ongrvalue;

    @Inject(method = "tick", at = @At("HEAD"))
    private void onTickPre(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        RotationHandler.onPlayerTick(player);
        EventManager.call(new PlayerTickEvent().set(player, PlayerTickEvent.Phase.PRE));
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void onTickPost(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        EventManager.call(new PlayerTickEvent().set(player, PlayerTickEvent.Phase.POST));
    }

    @Inject(method = "moveTowardsClosestSpace", at = @At("HEAD"), cancellable = true)
    private void onMoveTowardsClosestSpace(double x, double z, CallbackInfo ci) {
        if (AntiPush.INSTANCE.isEnabled() && AntiPush.INSTANCE.modes.isEnabled("Blocks")) {
            ci.cancel();
        }
    }
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/TickThrottler;tick()V", shift = At.Shift.AFTER), cancellable = true)
    private void onTick(CallbackInfo ci) {
        if (!SkipEvent.skip) {
            Event event = new SkipEvent();
            EventManager.call(event);
            if (event.isCancelled()) {
                ci.cancel();
            }
        }

        SkipEvent.skip = false;
    }
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Vec3 moves(Vec3 vec3d) {
        LocalPlayer clientPlayerEntity = (LocalPlayer)(Object)this;
        boolean flag = clientPlayerEntity.onGround();
        MoveEvent moveEvent = new MoveEvent(vec3d.x, vec3d.y, vec3d.z, flag);
        EventManager.call(moveEvent);
        this.ongrvalue = moveEvent.isOnGround();
        this.spoofgr = moveEvent.isOnGround() != flag;
        return moveEvent.isCancelled() ? new Vec3(moveEvent.getX(), moveEvent.getY(), moveEvent.getZ()) : vec3d;
    }

    @Redirect(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;onGround()Z"))
    private boolean sendpos(LocalPlayer clientPlayerEntity) {
        return this.spoofgr ? this.ongrvalue : clientPlayerEntity.onGround();
    }

    @Inject(method = "itemUseSpeedMultiplier", at = @At("HEAD"), cancellable = true)
    private void items(CallbackInfoReturnable<Float> cir) {
        LocalPlayer clientPlayerEntity = (LocalPlayer) (Object) this;
        if (clientPlayerEntity.isUsingItem()) {
            ItemsUseEvent itemsUseEvent = new ItemsUseEvent(ItemsUseEvent.Stage.Use);
            EventManager.call(itemsUseEvent);
            if (itemsUseEvent.isCancelled()) {
                cir.setReturnValue(1.0F);
            }
        }
    }

    @Inject(method = "isSlowDueToUsingItem", at = @At("HEAD"), cancellable = true)
    private void onIsSlowDueToUsingItem(CallbackInfoReturnable<Boolean> cir) {
        NoSlow noSlow = NoSlow.INSTANCE;
        if (noSlow != null && noSlow.isState() && noSlow.canSprint((LocalPlayer) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

     @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;canStartSprinting()Z"))
    private boolean onCanStartSprinting(LocalPlayer instance, Operation<Boolean> original) {
        SetSprintEvent event = new SetSprintEvent((Boolean)original.call(instance));
         EventManager.call(event);
        return event.isSprint();
    }
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;shouldStopRunSprinting()Z"))
    private boolean shouldStopRunSprinting(LocalPlayer instance, Operation<Boolean> original) {
        SprintEvent event = new SprintEvent(true);
        EventManager.call(event);
        return original.call(instance) || !event.isSprinting();
    }

    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;shouldStopSwimSprinting()Z"))
    private boolean shouldStopSwimSprinting(LocalPlayer instance, Operation<Boolean> original) {
        SprintEvent event = new SprintEvent(true);
        EventManager.call(event);
        return original.call(instance) || !event.isSprinting();
    }
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Input;sprint()Z"))
    private boolean onSprintInput(Input instance, Operation<Boolean> original) {
        LocalPlayer me = (LocalPlayer) (Object) this;
        boolean baseSprint = original.call(instance);

        Sprint sprintMod = Sprint.INSTANCE;
        boolean shouldAutoSprint = sprintMod != null && sprintMod.isEnabled() && me.input.hasForwardImpulse();

        SprintEvent event = new SprintEvent(shouldAutoSprint ? true : baseSprint);
        EventManager.call(event);
        return event.isSprinting();
    }

    @Inject(method = "sendPosition", at = @At("HEAD"))
    private void onSendPositionHead(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        this.cachedYaw = player.getYRot();
        this.cachedPitch = player.getXRot();
        this.cachedX = player.getX();
        this.cachedY = player.getY();
        this.cachedZ = player.getZ();
        this.cachedOnGround = player.onGround();
        this.cachedHorizontalCollision = player.horizontalCollision;

        PreMotionEvent event = PRE_MOTION.set(
                player.getX(), player.getY(), player.getZ(),
                player.getYRot(), player.getXRot(),
                player.onGround(), player.horizontalCollision
        );
        EventManager.call(event);

        player.setYRot(event.getYaw());
        player.setXRot(event.getPitch());
        player.setPos(event.getPosX(), event.getPosY(), event.getPosZ());
        player.setOnGround(event.isOnGround());
    }

    @Inject(method = "sendPosition", at = @At("TAIL"))
    private void onSendPositionTail(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        player.setYRot(this.cachedYaw);
        player.setXRot(this.cachedPitch);
        player.setPos(this.cachedX, this.cachedY, this.cachedZ);
        player.setOnGround(this.cachedOnGround);
        player.horizontalCollision = this.cachedHorizontalCollision;

        EventManager.call(POST_MOTION);
    }

    @Redirect(method = "applyInput", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getXRot()F"))
    private float useCameraPitchForHandBob(LocalPlayer player) {
        if (this.minecraft.options.getCameraType().isFirstPerson()) {
            return this.minecraft.gameRenderer.mainCamera().xRot();
        }
        return player.getXRot();
    }

    @Redirect(method = "applyInput", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getYRot()F"))
    private float useCameraYawForHandBob(LocalPlayer player) {
        if (this.minecraft.options.getCameraType().isFirstPerson()) {
            return this.minecraft.gameRenderer.mainCamera().yRot();
        }
        return player.getYRot();
    }

    @Inject(method = "getViewYRot", at = @At("HEAD"), cancellable = true)
    private void onGetViewYRot(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (RotationHandler.isActive()) {
            cir.setReturnValue(RotationHandler.getFreeYaw());
        }
    }

    @Inject(method = "getViewXRot", at = @At("HEAD"), cancellable = true)
    private void onGetViewXRot(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (RotationHandler.isActive()) {
            cir.setReturnValue(RotationHandler.getFreePitch());
        }
    }
}