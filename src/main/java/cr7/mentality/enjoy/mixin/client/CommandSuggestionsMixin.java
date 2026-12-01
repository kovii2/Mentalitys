package cr7.mentality.enjoy.mixin.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.Client;

import java.util.List;
import java.util.concurrent.CompletableFuture;


@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsMixin {

    @Shadow @Final EditBox input;
    @Shadow @Final Minecraft minecraft;
    @Shadow @Nullable private ParseResults<ClientSuggestionProvider> currentParse;
    @Shadow @Nullable private CompletableFuture<Suggestions> pendingSuggestions;
    @Shadow @Nullable private CommandSuggestions.SuggestionsList suggestions;
    @Shadow private boolean allowSuggestions;
    @Shadow private boolean keepSuggestions;
    @Shadow @Final private List<FormattedCharSequence> commandUsage;

    @Shadow public abstract void showSuggestions(boolean immediateNarration);

    @Inject(method = "updateCommandInfo", at = @At("HEAD"), cancellable = true)
    private void onUpdateCommandInfo(CallbackInfo ci) {
        String text = this.input.getValue();
        String prefix = Client.INSTANCE.commandManager.getPrefix();

        if (text.startsWith(prefix)) {
            ci.cancel();

            if (this.currentParse != null && !this.currentParse.getReader().getString().equals(text)) {
                this.currentParse = null;
            }

            if (!this.keepSuggestions) {
                this.input.setSuggestion(null);
                this.suggestions = null;
            }

            this.commandUsage.clear();

            StringReader stringReader = new StringReader(text);
            stringReader.skip();

            if (this.minecraft.player != null && this.minecraft.player.connection != null) {
                ClientSuggestionProvider provider = this.minecraft.player.connection.getSuggestionsProvider();
                CommandDispatcher<ClientSuggestionProvider> dispatcher = Client.INSTANCE.commandManager.getDispatcher();

                if (this.currentParse == null) {
                    this.currentParse = dispatcher.parse(stringReader, provider);
                }

                int cursorPosition = this.input.getCursorPosition();
                if (cursorPosition >= 1 && (this.suggestions == null || !this.keepSuggestions)) {
                    this.pendingSuggestions = dispatcher.getCompletionSuggestions(this.currentParse, cursorPosition);
                    this.pendingSuggestions.thenRun(() -> {
                        if (this.pendingSuggestions != null && this.pendingSuggestions.isDone()) {
                            this.suggestions = null;
                            if (this.allowSuggestions && (Boolean) this.minecraft.options.autoSuggestions().get()) {
                                this.showSuggestions(false);
                            }
                        }
                    });
                }
            }
        }
    }
}