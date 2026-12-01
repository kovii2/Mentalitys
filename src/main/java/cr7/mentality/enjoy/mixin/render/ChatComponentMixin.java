package cr7.mentality.enjoy.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import cr7.mentality.auxiliary.render.chat.ChatAnimationUtil;
import cr7.mentality.kitty.module.impl.utility.BetterMinecraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.ChatComponent.ChatGraphicsAccess;
import net.minecraft.client.gui.components.ChatComponent.DisplayMode;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {

    @Shadow @Final private List<GuiMessage> allMessages;
    @Shadow @Final private List<GuiMessage.Line> trimmedMessages;
    @Shadow private int chatScrollbarPos;

    @Shadow public abstract boolean isChatFocused();
    @Shadow protected abstract void refreshTrimmedMessages();
    @Shadow protected abstract void addMessage(Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag);
    @Shadow private int getLineHeight() { throw new AssertionError(); }

    @Unique private static final Map<String, Integer> mentality$countMap = new ConcurrentHashMap<>();
    @Unique private static final Pattern STACK_PATTERN = Pattern.compile("^(.*?)(?:\\s*§7\\(x\\d+\\))+$", Pattern.DOTALL);

    @Unique private static int mentality$adaptiveWidth = Integer.MAX_VALUE;
    @Unique private ChatGraphicsAccess mentality$graphics;
    @Unique private GuiMessage mentality$firstMessageBeforeAdd;
    @Unique private boolean mentality$isModifying = false;
    @Unique private int mentality$currentTicks = 0;

    @Inject(method = "clearMessages", at = @At("HEAD"), cancellable = true)
    private void mentality$keepChat(boolean clearHistory, CallbackInfo ci) {
        BetterMinecraft mod = BetterMinecraft.INSTANCE;
        if (mod != null && mod.isKeepChat() && clearHistory) {
            ci.cancel();
            return;
        }
        mentality$countMap.clear();
    }

    @Inject(method = {"clearMessages", "restoreState"}, at = @At("RETURN"))
    private void mentality$resetAnimation(CallbackInfo ci) {
        ChatAnimationUtil.reset();
    }

    @Inject(method = {"scrollChat", "resetChatScroll", "refreshTrimmedMessages"}, at = @At("RETURN"))
    private void mentality$stopPush(CallbackInfo ci) {
        ChatAnimationUtil.stopPush();
    }

    @Inject(
            method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void mentality$onAddMessage(Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
        this.mentality$firstMessageBeforeAdd = this.trimmedMessages.isEmpty() ? null : this.trimmedMessages.getFirst().parent();

        if (mentality$isModifying) return;

        BetterMinecraft mod = BetterMinecraft.INSTANCE;
        if (mod == null || !mod.isEnabled() || !mod.modes.isEnabled("Chat") || contents == null) return;

        String rawText = stripStack(contents.getString());
        if (rawText.isBlank()) return;

        Integer currentCount = mentality$countMap.get(rawText);

        if (currentCount != null) {
            int newCount = currentCount + 1;
            mentality$countMap.put(rawText, newCount);

            if (this.allMessages != null) {
                this.allMessages.removeIf(msg -> {
                    if (msg == null || msg.content() == null) return false;
                    return stripStack(msg.content().getString()).equals(rawText);
                });
            }

            this.refreshTrimmedMessages();

            mentality$isModifying = true;
            MutableComponent stacked = contents.copy().append(Component.literal(" §7(x" + newCount + ")"));
            this.addMessage(stacked, signature, source, tag);
            mentality$isModifying = false;

            ci.cancel();
        } else {
            mentality$countMap.put(rawText, 1);
        }
    }

    @Inject(
            method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("RETURN")
    )
    private void mentality$afterAddMessage(Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
        if (!this.trimmedMessages.isEmpty()) {
            GuiMessage newest = this.trimmedMessages.getFirst().parent();
            if (newest != this.mentality$firstMessageBeforeAdd) {
                int added = 0;
                for (GuiMessage.Line line : this.trimmedMessages) {
                    if (line.parent() != newest) break;
                    ChatAnimationUtil.recordLineSpawn(line);
                    added++;
                }
                ChatAnimationUtil.messageAdded(newest, added, this.chatScrollbarPos > 0);
            }
        }
    }

    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At("HEAD")
    )
    private void mentality$beginChatPass(ChatGraphicsAccess graphics, int height, int ticks, DisplayMode mode, CallbackInfo ci) {
        this.mentality$graphics = graphics;
        this.mentality$currentTicks = ticks;
        ChatAnimationUtil.updateChatMode(this.isChatFocused(), this.chatScrollbarPos > 0);
    }

    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At("RETURN")
    )
    private void mentality$endChatPass(ChatGraphicsAccess graphics, int height, int ticks, DisplayMode mode, CallbackInfo ci) {
        this.mentality$graphics = null;
    }

    @WrapOperation(
            method = "forEachLine",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent$LineConsumer;accept(Lnet/minecraft/client/multiplayer/chat/GuiMessage$Line;IF)V")
    )
    private void mentality$animateLine(@Coerce Object consumer, GuiMessage.Line line, int lineIndex, float opacity, Operation<Void> original) {
        BetterMinecraft mod = BetterMinecraft.INSTANCE;

        if (mod != null && mod.isAdaptiveChat()) {
            mentality$adaptiveWidth = Minecraft.getInstance().font.width(line.content()) + 8;
        } else {
            mentality$adaptiveWidth = Integer.MAX_VALUE;
        }

        ChatGraphicsAccess graphics = this.mentality$graphics;
        if (graphics != null && mod != null && mod.isChatAnimation()) {
            float duration = mod.getAnimSpeed();

            float x = ChatAnimationUtil.horizontalOffset(line, mod.getChatDistance(), duration, this.mentality$currentTicks);

            float y = ChatAnimationUtil.verticalOffset(line, this.getLineHeight(), duration);

            float alpha = ChatAnimationUtil.alphaProgress(line, duration, this.mentality$currentTicks);

            if (alpha <= 1.0E-5F) {
                return;
            }

            if (Math.abs(x) < 0.001F && Math.abs(y) < 0.001F) {
                original.call(consumer, line, lineIndex, opacity * alpha);
            } else {
                graphics.updatePose(matrix -> matrix.translate(x, y));
                try {
                    original.call(consumer, line, lineIndex, opacity * alpha);
                } finally {
                    graphics.updatePose(matrix -> matrix.translate(-x, -y));
                }
            }
        } else {
            original.call(consumer, line, lineIndex, opacity);
        }
    }

    @Redirect(
            method = "lambda$extractRenderState$1",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;fill(IIIII)V")
    )
    private static void mentality$adaptiveBackground(ChatGraphicsAccess graphics, int x1, int y1, int x2, int y2, int color) {
        int targetX2 = (mentality$adaptiveWidth == Integer.MAX_VALUE)
                ? x2
                : Math.min(x2, x1 + mentality$adaptiveWidth);
        graphics.fill(x1, y1, targetX2, y2, color);
    }

    @Unique
    private static String stripStack(String s) {
        if (s == null) return "";
        Matcher m = STACK_PATTERN.matcher(s.trim());
        if (m.matches()) {
            return m.group(1).trim();
        }
        return s.trim();
    }
}