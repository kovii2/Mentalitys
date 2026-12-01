package cr7.mentality.kitty.module.impl.combat.crystalaura;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static cr7.mentality.IMinecraft.mc;

public final class SelfExplosion {
    public static final double EXPLOSION_DIAMETER = 12.0;

    public static float getExplosionDamage(Vec3 explosionPos, Player target, boolean optimized) {
        return getExplosionDamageAt(explosionPos, target, target.position(), optimized);
    }

    public static float getExplosionDamageAt(Vec3 explosionPos, Player target, Vec3 samplePos, boolean optimized) {
        if (mc.level == null || mc.player == null || target == null || explosionPos == null || samplePos == null || mc.level.getDifficulty() == Difficulty.PEACEFUL || target.isInvulnerable()) {
            return 0.0F;
        }

        double distanceRatio = samplePos.distanceToSqr(explosionPos) / (EXPLOSION_DIAMETER * EXPLOSION_DIAMETER);
        if (distanceRatio > 1.0) return 0.0F;

        AABB box = target.getBoundingBox().move(samplePos.subtract(target.position()));
        double exposure = getExposure(explosionPos, box, optimized);
        double impact = (1.0 - distanceRatio) * exposure;
        float damage = (float) Math.floor((impact * impact + impact) / 2.0 * 7.0 * EXPLOSION_DIAMETER + 1.0);

        DamageSource source = mc.level.damageSources().explosion(null, null);
        damage = CombatRules.getDamageAfterAbsorb(target, damage, source, target.getArmorValue(), (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        MobEffectInstance resistance = target.getEffect(MobEffects.RESISTANCE);
        if (resistance != null) {
            int remaining = 25 - (resistance.getAmplifier() + 1) * 5;
            damage = Math.max(damage * remaining / 25.0F, 0.0F);
        }

        int protection = getProtectionAmount(target);
        return protection > 0 ? CombatRules.getDamageAfterMagicAbsorb(damage, protection) : damage;
    }

    public static float getDamageIgnoringBlock(Vec3 explosionPos, Player target, BlockPos airPos, boolean optimized) {
        return getDamageIgnoringBlockAt(explosionPos, target, target.position(), airPos, optimized);
    }

    public static float getDamageIgnoringBlockAt(Vec3 explosionPos, Player target, Vec3 samplePos, BlockPos airPos, boolean optimized) {
        if (mc.level == null || target == null || explosionPos == null) return 0.0F;
        AABB box = target.getBoundingBox().move(samplePos.subtract(target.position()));
        double distanceRatio = samplePos.distanceToSqr(explosionPos) / (EXPLOSION_DIAMETER * EXPLOSION_DIAMETER);
        if (distanceRatio > 1.0) return 0.0F;

        double exposure = getExposureIgnoringBlock(explosionPos, box, airPos, optimized);
        double impact = (1.0 - distanceRatio) * exposure;
        float damage = (float) Math.floor((impact * impact + impact) / 2.0 * 7.0 * EXPLOSION_DIAMETER + 1.0);

        DamageSource source = mc.level.damageSources().explosion(null, null);
        damage = CombatRules.getDamageAfterAbsorb(target, damage, source, target.getArmorValue(), (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        int protection = getProtectionAmount(target);
        return protection > 0 ? CombatRules.getDamageAfterMagicAbsorb(damage, protection) : damage;
    }

    public static float getDamageIgnoringBlocksAndGhostAt(Vec3 explosionPos, Player target, Vec3 samplePos, List<BlockPos> airPositions, BlockPos ghostPos, boolean optimized) {
        return getDamageIgnoringBlocksAndGhostsAt(explosionPos, target, samplePos, airPositions, ghostPos == null ? List.of() : List.of(ghostPos), optimized);
    }

    public static float getDamageIgnoringBlocksAndGhostsAt(Vec3 explosionPos, Player target, Vec3 samplePos, List<BlockPos> airPositions, List<BlockPos> ghostPositions, boolean optimized) {
        if (mc.level == null || target == null || explosionPos == null) return 0.0F;
        double distanceRatio = samplePos.distanceToSqr(explosionPos) / (EXPLOSION_DIAMETER * EXPLOSION_DIAMETER);
        if (distanceRatio > 1.0) return 0.0F;

        Set<BlockPos> airBlocks = new HashSet<>(airPositions);
        Set<BlockPos> ghostBlocks = new HashSet<>(ghostPositions);
        ghostBlocks.removeAll(airBlocks);

        AABB box = target.getBoundingBox().move(samplePos.subtract(target.position()));
        double exposure = getExposureIgnoringBlocksAndGhosts(explosionPos, box, airBlocks, ghostBlocks, optimized);
        double impact = (1.0 - distanceRatio) * exposure;
        float damage = (float) Math.floor((impact * impact + impact) / 2.0 * 7.0 * EXPLOSION_DIAMETER + 1.0);

        DamageSource source = mc.level.damageSources().explosion(null, null);
        damage = CombatRules.getDamageAfterAbsorb(target, damage, source, target.getArmorValue(), (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        int protection = getProtectionAmount(target);
        return protection > 0 ? CombatRules.getDamageAfterMagicAbsorb(damage, protection) : damage;
    }

    public static float getExposure(Vec3 source, AABB box, boolean optimized) {
        int visible = 0;
        int total = 8;
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    Vec3 sample = new Vec3(Mth.lerp(x, box.minX, box.maxX), Mth.lerp(y, box.minY, box.maxY), Mth.lerp(z, box.minZ, box.maxZ));
                    if (mc.level.clip(new ClipContext(sample, source, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
                        visible++;
                    }
                }
            }
        }
        return (float) visible / total;
    }

    public static float getExposureIgnoringBlock(Vec3 source, AABB box, BlockPos airPos, boolean optimized) {
        int visible = 0;
        int total = 8;
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    Vec3 sample = new Vec3(Mth.lerp(x, box.minX, box.maxX), Mth.lerp(y, box.minY, box.maxY), Mth.lerp(z, box.minZ, box.maxZ));
                    BlockHitResult hit = BlockGetter.traverseBlocks(sample, source, airPos, (ignored, pos) -> {
                        BlockState state = pos.equals(ignored) ? Blocks.AIR.defaultBlockState() : mc.level.getBlockState(pos);
                        return state.getCollisionShape(mc.level, pos).clip(sample, source, pos);
                    }, ignored -> BlockHitResult.miss(source, Direction.UP, BlockPos.containing(source)));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) visible++;
                }
            }
        }
        return (float) visible / total;
    }

    public static float getExposureIgnoringBlocksAndGhosts(Vec3 source, AABB box, Set<BlockPos> airBlocks, Set<BlockPos> ghostBlocks, boolean optimized) {
        int visible = 0;
        int total = 8;
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    Vec3 sample = new Vec3(Mth.lerp(x, box.minX, box.maxX), Mth.lerp(y, box.minY, box.maxY), Mth.lerp(z, box.minZ, box.maxZ));
                    BlockHitResult hit = BlockGetter.traverseBlocks(sample, source, null, (ignored, pos) -> {
                        BlockState state;
                        if (airBlocks.contains(pos)) state = Blocks.AIR.defaultBlockState();
                        else if (ghostBlocks.contains(pos)) state = Blocks.OBSIDIAN.defaultBlockState();
                        else state = mc.level.getBlockState(pos);
                        return state.getCollisionShape(mc.level, pos).clip(sample, source, pos);
                    }, ignored -> BlockHitResult.miss(source, Direction.UP, BlockPos.containing(source)));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) visible++;
                }
            }
        }
        return (float) visible / total;
    }

    public static int getProtectionAmount(Player player) {
        int amount = 0;
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            ItemStack stack = player.getItemBySlot(slot);
            for (Object2IntMap.Entry<Holder<Enchantment>> entry : stack.getEnchantments().entrySet()) {
                if (entry.getKey().is(Enchantments.BLAST_PROTECTION)) amount += entry.getIntValue() * 2;
                else if (entry.getKey().is(Enchantments.PROTECTION)) amount += entry.getIntValue();
            }
        }
        return amount;
    }
}