package cr7.mentality.enjoy.mixin.render;

import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(Mth.class)
public abstract class FastMathMixin {

    @Unique
    private static final float[] SIN_TABLE = new float[65536];

    static {
        for (int i = 0; i < 65536; ++i) {
            SIN_TABLE[i] = (float) Math.sin((double) i * Math.PI * 2.0 / 65536.0);
        }
    }

    @Inject(method = "sin", at = @At("HEAD"), cancellable = true)
    private static void onFastSin(double i, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(SIN_TABLE[(int) (i * 10430.378F) & 65535]);
    }

    @Inject(method = "cos", at = @At("HEAD"), cancellable = true)
    private static void onFastCos(double i, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(SIN_TABLE[(int) (i * 10430.378F + 16384.0F) & 65535]);
    }
}