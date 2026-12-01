package cr7.mentality.enjoy.mixin.client;

import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.list.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.Client;
import cr7.mentality.kitty.module.impl.utility.Assist;
import cr7.mentality.kitty.module.impl.utility.NoInteract;


@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void onAttack(Player player, Entity target, CallbackInfo ci) {
        if (target != null) {
            Client.getInstance().getEventManager().call(new AttackEvent(target));
        }
        if (Assist.INSTANCE != null && Assist.INSTANCE.shouldCancelAttack(target)) {
            ci.cancel();
        }
    }
    @Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
    private void usItem(Player playerEntity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        ItemsUseEvent itemsUseEvent = new ItemsUseEvent(ItemsUseEvent.Stage.Start, hand);
        Client.getInstance().getEventManager().call(itemsUseEvent);
        if (itemsUseEvent.isCancelled()) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }
    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void onDestroyBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (pos != null && Minecraft.getInstance().level != null) {
            BlockState state = Minecraft.getInstance().level.getBlockState(pos);
            Client.getInstance().getEventManager().call(new BlockBreakEvent(pos, state));
        }
    }
    @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
    private void onClickSlotPre(int containerId, int slotNum, int buttonNum, ContainerInput containerInput, Player player, CallbackInfo ci) {
        if (!ClickEvent.skip) {
            ClickEvent event = new ClickEvent(containerId, slotNum, buttonNum, containerInput, ClickEvent.Type.PRE);
            EventManager.call(event);
            if (event.isCancelled()) {
                ci.cancel();
            }
        }

        ClickEvent.skip = false;
    }

    @Inject(method = "handleContainerInput", at = @At("TAIL"))
    private void onClickSlotPost(int containerId, int slotNum, int buttonNum, ContainerInput containerInput, Player player, CallbackInfo ci) {
        if (!ClickEvent.skip) {
            ClickEvent e =  new ClickEvent(containerId, slotNum, buttonNum, containerInput, ClickEvent.Type.POST);
            EventManager.call(e);
        }

        ClickEvent.skip = false;
    }
    @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void onStartDestroyBlock(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (pos != null) {
            AttackBlockEvent event = new AttackBlockEvent(pos, direction);
            Client.getInstance().getEventManager().call(event);
            if (event.isCancelled()) {
                cir.setReturnValue(false);
            }
        }
    }


    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void onUseItemOn(LocalPlayer player, InteractionHand hand, BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
        if (NoInteract.INSTANCE != null && NoInteract.INSTANCE.shouldBlock()) {
            cir.setReturnValue(InteractionResult.PASS);
            return;
        }

        if (Assist.INSTANCE != null) {
            ItemStack stack = player.getItemInHand(hand);
            if (Assist.INSTANCE.shouldCancelHeadPlace(stack)) {
                cir.setReturnValue(InteractionResult.FAIL);
            }
        }
    }


    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void onInteract(Player player, Entity entity, EntityHitResult hitResult, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (NoInteract.INSTANCE != null && NoInteract.INSTANCE.shouldBlock()) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }
}