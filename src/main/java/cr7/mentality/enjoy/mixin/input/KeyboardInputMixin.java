package cr7.mentality.enjoy.mixin.input;

import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.kitty.module.impl.utility.FreeCam;
import cr7.mentality.kitty.module.impl.utility.GuiWalk;
import cr7.mentality.auxiliary.player.MoveBlockUtility;


@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {

    @Inject(method = "tick", at = @At("HEAD"))
    private void onInputTickHead(CallbackInfo ci) {
        MoveBlockUtility.onTick();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void onPlayerInputTick(CallbackInfo ci) {
        if (FreeCam.INSTANCE != null && FreeCam.INSTANCE.isEnabled()) {
            this.keyPresses = new Input(false, false, false, false, false, false, false);
            this.moveVector = new Vec2(0.0F, 0.0F);
            return;
        }

        Input screenInput = GuiWalk.screenInput();
        if (screenInput != null) {
            this.keyPresses = screenInput;
            this.moveVector = new Vec2(
                    refrection(screenInput.left(), screenInput.right()),
                    refrection(screenInput.forward(), screenInput.backward())
            );
        }

        if (MoveBlockUtility.isFrozen()) {
            this.moveVector = new Vec2(0.0F, 0.0F);
            this.keyPresses = new Input(false, false, false, false, false, this.keyPresses.shift(), false);
        }

        PlayerInputEvent event = new PlayerInputEvent((KeyboardInput) (Object) this, this.keyPresses, this.getMoveVector());
        EventManager.call(event);
        this.keyPresses = event.getKeyPresses();
        this.moveVector = event.getMoveVector();
    }

    private static float refrection(boolean positive, boolean negative) {
        if (positive == negative) {
            return 0.0F;
        }
        return positive ? 1.0F : -1.0F;
    }
}