package cr7.mentality.enjoy.mixin.render;

import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import cr7.mentality.kitty.module.impl.utility.InfoSpoof;

@Mixin(StringDecomposer.class)
public abstract class StringDecomposerMixin {

    @ModifyVariable(method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static String onIterateFormatted(String text) {
        return InfoSpoof.filter(text);
    }
}