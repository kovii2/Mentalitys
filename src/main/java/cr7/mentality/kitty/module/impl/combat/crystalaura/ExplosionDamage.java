package cr7.mentality.kitty.module.impl.combat.crystalaura;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class ExplosionDamage {
    public static float getDamageIgnoringBlock(Vec3 explosionPos, Player target, BlockPos airPos, boolean optimized) {
        return SelfExplosion.getDamageIgnoringBlockAt(explosionPos, target, target.position(), airPos, optimized);
    }

    public static float getDamageIgnoringBlockAt(Vec3 explosionPos, Player target, Vec3 samplePos, BlockPos airPos, boolean optimized) {
        return SelfExplosion.getDamageIgnoringBlockAt(explosionPos, target, samplePos, airPos, optimized);
    }
}