package cr7.mentality.enjoy.mixin.render;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import cr7.mentality.kitty.module.impl.render.ItemReplacer;


@Mixin(ItemModelResolver.class)
public abstract class MixinItemModelResolver {

    @ModifyVariable(
            method = "updateForTopItem",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private ItemStack hookUpdateForTopItem(ItemStack stack) {
        if (ItemReplacer.INSTANCE != null) {
            return ItemReplacer.INSTANCE.getRenderStack(stack);
        }
        return stack;
    }
}