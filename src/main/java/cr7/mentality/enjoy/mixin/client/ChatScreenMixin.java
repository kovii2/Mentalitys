package cr7.mentality.enjoy.mixin.client;

import cr7.mentality.Client;
import cr7.mentality.auxiliary.render.chat.ChatAnimationUtil;
import cr7.mentality.kitty.module.impl.utility.BetterMinecraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static cr7.mentality.IMinecraft.mc;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {

    @Shadow protected EditBox input;
    @Shadow public abstract String normalizeChatMessage(String message);

    @Unique private boolean mentality$isClosing = false;
    @Unique private long mentality$closeStartTime = 0L;

    protected ChatScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void mentality$onInit(CallbackInfo ci) {
        this.mentality$isClosing = false;
        ChatAnimationUtil.onChatScreenOpen();
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void mentality$onKeyPressed(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (this.mentality$isClosing) {
            cir.setReturnValue(true);
            return;
        }

        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (this.input != null) {
                this.input.setValue("");
            }

            BetterMinecraft mod = BetterMinecraft.INSTANCE;
            if (mod != null && mod.isChatAnimation()) {
                this.mentality$startClose();
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "handleChatInput", at = @At("HEAD"), cancellable = true)
    private void onChatInput(String message, boolean addToRecentChat, CallbackInfo ci) {
        BetterMinecraft mod = BetterMinecraft.INSTANCE;

        if (Client.INSTANCE.commandManager.execute(message)) {
            if (addToRecentChat) {
                mc.gui.hud.getChat().addRecentChat(message);
            }
            if (this.input != null) {
                this.input.setValue("");
            }
            if (mod != null && mod.isChatAnimation()) {
                this.mentality$startClose();
            } else {
                Minecraft.getInstance().gui.setScreen(null);
            }
            ci.cancel();
            return;
        }

        if (mod != null && mod.isChatAnimation() && !this.mentality$isClosing) {
            String normalized = this.normalizeChatMessage(message);
            if (!normalized.isEmpty()) {
                if (addToRecentChat) {
                    mc.gui.hud.getChat().addRecentChat(message);
                }
                if (normalized.startsWith("/")) {
                    mc.player.connection.sendCommand(normalized.substring(1));
                } else {
                    mc.player.connection.sendChat(normalized);
                }
            }
            if (this.input != null) {
                this.input.setValue("");
            }
            this.mentality$startClose();
            ci.cancel();
        }
    }

    @Unique
    private void mentality$startClose() {
        this.mentality$isClosing = true;
        this.mentality$closeStartTime = System.currentTimeMillis();
        if (this.input != null) {
            this.input.setValue("");
            this.input.setEditable(false);
        }
        ChatAnimationUtil.onChatScreenStartClose();
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void mentality$animateInput(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        BetterMinecraft mod = BetterMinecraft.INSTANCE;
        if (mod != null && mod.isChatAnimation() && this.input != null) {
            float duration = mod.getAnimSpeed();
            float slideDist = 28.0F;
            int baseY = this.height - 12;
            int offset = 0;

            if (this.mentality$isClosing) {
                float elapsed = (float) (System.currentTimeMillis() - this.mentality$closeStartTime);
                float progress = elapsed / Math.max(10.0F, duration);
                if (progress >= 1.0F) {
                    Minecraft.getInstance().gui.setScreen(null);
                    return;
                }
                offset = (int) (ChatAnimationUtil.easeInCubic(progress) * slideDist);
            } else {
                float openProgress = ChatAnimationUtil.getChatOpenProgress(duration);
                if (openProgress < 1.0F) {
                    offset = (int) ((1.0F - openProgress) * slideDist);
                }
            }

            this.input.setY(baseY + offset);
        }
    }

    @Redirect(
            method = "extractRenderState",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V")
    )
    private void mentality$animateChatBackground(GuiGraphicsExtractor graphics, int minX, int minY, int maxX, int maxY, int color) {
        BetterMinecraft mod = BetterMinecraft.INSTANCE;
        if (mod != null && mod.isChatAnimation()) {
            float duration = mod.getAnimSpeed();
            float slideDist = 28.0F;
            int offset = 0;

            if (this.mentality$isClosing) {
                float elapsed = (float) (System.currentTimeMillis() - this.mentality$closeStartTime);
                float progress = elapsed / Math.max(10.0F, duration);
                offset = (int) (ChatAnimationUtil.easeInCubic(progress) * slideDist);
            } else {
                float openProgress = ChatAnimationUtil.getChatOpenProgress(duration);
                offset = (int) ((1.0F - openProgress) * slideDist);
            }

            graphics.fill(minX, minY + offset, maxX, maxY + offset, color);
        } else {
            graphics.fill(minX, minY, maxX, maxY, color);
        }
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void mentality$onRemoved(CallbackInfo ci) {
        this.mentality$isClosing = false;
        if (this.input != null) {
            this.input.setValue("");
        }
        ChatAnimationUtil.onChatScreenClose();
    }
}