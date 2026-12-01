package cr7.mentality.kitty.module.impl.utility;

import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.GameTickEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.enjoy.mixin.accessor.LivingEntityAccessor;
import cr7.mentality.enjoy.mixin.accessor.MinecraftAccessor;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;


public class NoDelay extends Module {
    public NoDelay() {
        super("NoDelay", "Уберает задержки", Category.UTILITY);sub("Misc");
    }
    private final MultiModeSetting ms = multiMode("No dealy","Jump","Exp");
    @Override
    public void onEvent(Event event) {
        if (mc.player == null) return;
        if (event instanceof GameTickEvent) {if(ms.isEnabled("Exp")){if (mc.player.getMainHandItem().getItem() == Items.EXPERIENCE_BOTTLE || (mc.player.getOffhandItem().getItem() == Items.EXPERIENCE_BOTTLE && mc.player.getMainHandItem().getUseAnimation() == ItemUseAnimation.NONE)) ((MinecraftAccessor) mc).setRightClickDelay(0);}}
        if(event instanceof PlayerTickEvent){if (ms.isEnabled("Jump") &&mc.player!= null){((LivingEntityAccessor) mc.player).setNoJumpDelay(0);}
        }
    }
}
