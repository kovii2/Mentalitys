package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;


@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {

    protected TitleScreenMixin(Component title) {
        super(title);
    }

   // @Inject(method = "init", at = @At("HEAD"), cancellable = true)
   // private void onInit(CallbackInfo ci) {
       // if (this.minecraft != null && this.minecraft.gui != null) {
        //    this.minecraft.gui.setScreen(new CustomTitleScreen());
      //      ci.cancel();
    //    }
    //}
}