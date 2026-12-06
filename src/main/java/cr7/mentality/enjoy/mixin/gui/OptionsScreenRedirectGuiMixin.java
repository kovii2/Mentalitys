package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.enjoy.mixin.accessor.OptionsScreenAccessor;
import cr7.mentality.kitty.display.kidscry2day.SettingsScreen;
import cr7.mentality.kitty.display.kidscry2day.Fallings;


@Mixin(Gui.class)
public abstract class OptionsScreenRedirectGuiMixin {

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void mentality$replaceOptions(Screen screen, CallbackInfo ci) {
        if (screen == null || screen.getClass() != OptionsScreen.class) return;
        if (Fallings.useVanilla) return;
        if (Fallings.allowVanilla) {
            Fallings.allowVanilla = false;
            return;
        }

        OptionsScreenAccessor accessor = (OptionsScreenAccessor) screen;
        Screen parent = accessor.mentality$lastScreen();
        ci.cancel();
        Minecraft.getInstance().setScreenAndShow(new SettingsScreen(parent, accessor.mentality$options()));
    }
}
