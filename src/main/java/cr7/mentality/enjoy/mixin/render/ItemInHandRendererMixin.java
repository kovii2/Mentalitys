package cr7.mentality.enjoy.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import cr7.mentality.kitty.module.impl.render.CustomKnife;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.kitty.module.impl.render.SwingAnimation;
import cr7.mentality.kitty.module.impl.render.ViewModel;

@Mixin(value = ItemInHandRenderer.class, priority = 1500)
public abstract class ItemInHandRendererMixin {

    @Shadow @Final
    private Minecraft minecraft;

    @WrapOperation(
            method = "submitHandsWithItems",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;submitArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"
            )
    )
    private void wrapSubmitArmWithItem(
            ItemInHandRenderer instance,
            AbstractClientPlayer player,
            float frameInterp,
            float xRot,
            InteractionHand hand,
            float attack,
            ItemStack itemStack,
            float inverseArmHeight,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            int lightCoords,
            Operation<Void> original
    ) {
        CustomKnife customKnife = CustomKnife.INSTANCE;
        if (customKnife != null && customKnife.shouldRenderKnife(player)) {
            if (hand == InteractionHand.MAIN_HAND) {
                customKnife.renderFirstPerson(player, frameInterp, poseStack, submitNodeCollector, lightCoords);
            }
            if (hand == InteractionHand.MAIN_HAND || customKnife.hideOffhand.getValue()) {
                return;
            }
        }

        if (ViewModel.INSTANCE != null && ViewModel.INSTANCE.shouldReplaceItems()) {
            itemStack = ViewModel.INSTANCE.getReplacementItem(hand, itemStack);
        }
        poseStack.pushPose();
        try {
            if (ViewModel.INSTANCE != null && ViewModel.INSTANCE.isEnabled()) {
                boolean isMainHand = hand == InteractionHand.MAIN_HAND;
                HumanoidArm arm = isMainHand ? player.getMainArm() : player.getMainArm().getOpposite();
                ViewModel.applyTransforms(poseStack, arm);
            }
            original.call(instance, player, frameInterp, xRot, hand, attack, itemStack, inverseArmHeight, poseStack, submitNodeCollector, lightCoords);
        } finally {
            poseStack.popPose();
        }
    }
    @Redirect(method = "submitHandsWithItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getXRot(F)F"))
    private float useFreeLookPitch(LocalPlayer player, float partialTick) {
        if (RotationHandler.isActive()) {
            return RotationHandler.getFreePitch();
        }
        return player.getXRot(partialTick);
    }

    @Redirect(method = "submitHandsWithItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getViewXRot(F)F"))
    private float useCameraPitch(LocalPlayer player, float partialTick) {
        return this.minecraft.gameRenderer.mainCamera().xRot();
    }

    @Redirect(method = "submitHandsWithItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getViewYRot(F)F"))
    private float useCameraYaw(LocalPlayer player, float partialTick) {
        return this.minecraft.gameRenderer.mainCamera().yRot();
    }

    @ModifyVariable(method = "applyItemArmTransform", at = @At("HEAD"), argsOnly = true)
    private float fixReequipDrop(float inverseArmHeight) {
        if (SwingAnimation.INSTANCE != null && SwingAnimation.INSTANCE.isEnabled() && SwingAnimation.INSTANCE.noReequip.getValue()) {
            return 0.0F;
        }
        return inverseArmHeight;
    }

    @Inject(method = "applyEatTransform", at = @At("HEAD"), cancellable = true)
    private void cancelEatTransform(PoseStack poseStack, float frameInterp, HumanoidArm arm, ItemStack itemStack, Player player, CallbackInfo ci) {
        if (SwingAnimation.INSTANCE != null && SwingAnimation.INSTANCE.isEnabled() && SwingAnimation.INSTANCE.noEat.getValue()) {
            ci.cancel();

            float remaining = (float) player.getUseItemRemainingTicks() - frameInterp + 1.0F;
            float eatProgress = remaining / (float) itemStack.getUseDuration(player);
            float f3 = 1.0F - (float) Math.pow((double) eatProgress, 27.0D);
            int i = arm == HumanoidArm.RIGHT ? 1 : -1;

            poseStack.translate(f3 * 0.6F * (float) i, f3 * -0.5F, 0.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees((float) i * f3 * 90.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(f3 * 10.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) i * f3 * 30.0F));
        }
    }

    @Inject(method = "swingArm", at = @At("HEAD"), cancellable = true)
    private void onSwingArm(float attack, PoseStack poseStack, int invert, HumanoidArm arm, CallbackInfo ci) {
        if (SwingAnimation.INSTANCE != null && SwingAnimation.INSTANCE.isEnabled()) {
            boolean isOffhand = this.minecraft.player != null && arm != this.minecraft.player.getMainArm();

            if (isOffhand && !SwingAnimation.INSTANCE.offhand.getValue()) {
                return;
            }

            ci.cancel();
            SwingAnimation.INSTANCE.applySwing(attack, poseStack, invert, arm);
        }
    }
}