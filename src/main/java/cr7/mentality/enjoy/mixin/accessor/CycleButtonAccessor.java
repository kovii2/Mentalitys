package cr7.mentality.enjoy.mixin.accessor;

import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Function;

@Mixin(CycleButton.class)
public interface CycleButtonAccessor {

    @Accessor("values")
    CycleButton.ValueListSupplier<?> mentality$values();

    @Accessor("valueStringifier")
    Function<Object, Component> mentality$stringifier();

    @Accessor("name")
    Component mentality$name();
}
