package cr7.mentality.enjoy.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.*;
import cr7.mentality.kitty.module.impl.render.GlowESP;
import hh.ru.Info;
import net.minecraft.client.GameLoadCookie;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.main.GameConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.Client;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.Events;
import cr7.mentality.kitty.sosiski.account.AccountManager;


@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Shadow
    public ClientLevel level;
    @Unique
    private static final GameTickEvent TICK_EVENT = new GameTickEvent();
    @Unique
    private static final WorldLeaveEvent WORLD_LEAVE_EVENT = new WorldLeaveEvent();
    @Unique
    private static final WorldJoinEvent WORLD_JOIN_EVENT = new WorldJoinEvent();
    @Unique
    private static final ResourceReloadEvent RESOURCE_RELOAD = new ResourceReloadEvent();
    @Unique
    private ClientLevel previousLevel;
    @Inject(method = "tick", at = @At("HEAD"))
    private void onTick(CallbackInfo ci) {
        EventManager.call(TICK_EVENT);
    }
    @Shadow
    @Nullable
    public LocalPlayer player;
    @Inject(method = "setLevel", at = @At("TAIL"))
    private void onSetLevel(ClientLevel level, CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        ClientLevel previous = this.previousLevel;
        Client.INSTANCE.eventManager.call(WORLD_LEAVE_EVENT.set(client, previous));
        EventManager.call(WORLD_JOIN_EVENT.set(client, level));
    }
    @Inject(method = "onGameLoadFinished", at = @At("TAIL"))
    private void onClientStart(GameLoadCookie gameLoadCookie, CallbackInfo ci) {
        EventManager.call(Events.MINECRAFT_START.set((Minecraft) (Object) this));
    }
    @Inject(method = "onResourceLoadFinished", at = @At("TAIL"))
    private void onResourceReload(GameLoadCookie gameLoadCookie, CallbackInfo ci) {
        EventManager.call(RESOURCE_RELOAD.set((Minecraft) (Object) this));
    }
    @Inject(method = "createTitle",at = @At("RETURN"),cancellable = true)
    private void getWindowTitle(CallbackInfoReturnable<String> cir) {cir.setReturnValue(String.format(Info.NAME +" "+ Info.Version + " ● %s", cir.getReturnValue().replace("Minecraft", "").replace("*", "").strip()));}

    @Inject(method = "<init>", at = @At("TAIL"))
    private void onMinecraftInit(GameConfig gameConfig, CallbackInfo ci) {
        AccountManager.getInstance().applyActiveSession();
    }
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void onShouldEntityAppearGlowing(net.minecraft.world.entity.Entity entity, CallbackInfoReturnable<Boolean> cir) {
        GlowESP glow = GlowESP.INSTANCE;
        if (glow != null && glow.isEnabled() && glow.isValidTarget(entity)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void onUseItemPre(CallbackInfo ci) {
        UseItemEvent event = new UseItemEvent(UseItemEvent.Phase.PRE);EventManager.call(event);
        if (event.isCancelled()) {
            ci.cancel();
        }
    }
    @Inject(method = "startAttack", at = @At("RETURN"))
    private void onAttackPost(CallbackInfoReturnable<Boolean> cir) { StartAttackEvent ev =
        new StartAttackEvent(StartAttackEvent.Phase.POST); EventManager.call(ev);
    }
    @Inject(method = "startUseItem", at = @At("RETURN"))
    private void onUseItemPost(CallbackInfo ci) {UseItemEvent ev =
            new UseItemEvent(UseItemEvent.Phase.POST); EventManager.call(ev);
    }
    @Redirect(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z", ordinal = 11))
    private boolean handleKeybinds(KeyMapping instance) {
        AttackConsumeClickEvent event = new AttackConsumeClickEvent(instance.consumeClick());
        EventManager.call(event);
        return event.isPressed();
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void handleContinueAttackHead(boolean down, CallbackInfo ci) {
        ContinueAttackEvent event = new ContinueAttackEvent(ContinueAttackEvent.Phase.PRE, down);
        Client.getInstance().getEventManager().call(event);
        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "continueAttack", at = @At("RETURN"))
    private void handleContinueAttackReturn(boolean down, CallbackInfo ci) {
        Client.getInstance().getEventManager().call(new ContinueAttackEvent(ContinueAttackEvent.Phase.POST, down));
    }

    @Redirect(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V"))
    private void redirectInstantAttack(Minecraft instance, boolean down, @Local(name = "instantAttack") boolean instantAttack) {
        ContinueAttackEvent event = new ContinueAttackEvent(ContinueAttackEvent.Phase.INSTANT_CHECK, down);
        Client.getInstance().getEventManager().call(event);
        if (event.isCancelled()) {
            instance.continueAttack(!instantAttack);
        } else {
            instance.continueAttack(down);
        }
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void onStartAttackPre(CallbackInfoReturnable<Boolean> cir) {
        StartAttackEvent event = new StartAttackEvent(StartAttackEvent.Phase.PRE);
        Client.getInstance().getEventManager().call(event);
        if (event.isCancelled()) {
            cir.setReturnValue(false);
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;screen()Lnet/minecraft/client/gui/screens/Screen;", ordinal = 1))
    private Screen handleScreenBinds(Gui instance, Operation<Screen> original) {
        ScreenHandleEvent event = new ScreenHandleEvent();
        Client.getInstance().getEventManager().call(event);
        return event.isCancelled() ? null : (Screen) original.call(instance);
    }

    @Inject(method = "renderFrame", at = @At("HEAD"))
    private void onRenderFrameSubTick(boolean advanceGameTime, CallbackInfo ci) {
        Client.getInstance().getEventManager().call(new RotationUpdateEvent());
    }
    @Inject(method = "getProfileKeyPairManager", at = @At("HEAD"), cancellable = true)
    private void disableProfileKeys(CallbackInfoReturnable<ProfileKeyPairManager> cir) {
        cir.setReturnValue(ProfileKeyPairManager.EMPTY_KEY_MANAGER);
    }

}