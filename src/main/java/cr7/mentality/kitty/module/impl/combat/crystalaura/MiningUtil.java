package cr7.mentality.kitty.module.impl.combat.crystalaura;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;

import static cr7.mentality.IMinecraft.mc;

public final class MiningUtil {

    public static int getBestToolSlot(BlockState state) {
        if (mc.player == null) return -1;
        int bestSlot = mc.player.getInventory().getSelectedSlot();
        float bestSpeed = getBreakSpeed(mc.player.getInventory().getItem(bestSlot), state);

        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            float speed = getBreakSpeed(stack, state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                bestSlot = i;
            }
        }
        return bestSlot;
    }


    private static float getBreakSpeed(ItemStack stack, BlockState state) {
        if (mc.player == null) return 1.0F;

        float speed = stack.getDestroySpeed(state);
        if (speed > 1.0F) {
            int efficiency = 0;
            for (Object2IntMap.Entry<Holder<Enchantment>> entry : stack.getEnchantments().entrySet()) {
                if (entry.getKey().is(Enchantments.EFFICIENCY)) {
                    efficiency = entry.getIntValue();
                    break;
                }
            }
            if (efficiency > 0) {
                speed += (float) (efficiency * efficiency + 1);
            }
        }

        if (MobEffectUtil.hasDigSpeed(mc.player)) {
            speed *= 1.0F + (float) (MobEffectUtil.getDigSpeedAmplification(mc.player) + 1) * 0.2F;
        }

        if (mc.player.hasEffect(MobEffects.MINING_FATIGUE)) {
            float factor = switch (mc.player.getEffect(MobEffects.MINING_FATIGUE).getAmplifier()) {
                case 0 -> 0.3F;
                case 1 -> 0.09F;
                case 2 -> 0.0027F;
                default -> 8.1E-4F;
            };
            speed *= factor;
        }

        if (mc.player.isEyeInFluid(FluidTags.WATER) && !hasAquaAffinity(mc.player.getItemBySlot(EquipmentSlot.HEAD))) {
            speed /= 5.0F;
        }

        if (!mc.player.onGround()) {
            speed /= 5.0F;
        }

        return speed;
    }

    private static boolean hasAquaAffinity(ItemStack helmet) {
        if (helmet.isEmpty()) return false;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : helmet.getEnchantments().entrySet()) {
            if (entry.getKey().is(Enchantments.AQUA_AFFINITY)) {
                return true;
            }
        }
        return false;
    }
}