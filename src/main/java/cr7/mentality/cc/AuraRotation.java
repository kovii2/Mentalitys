package cr7.mentality.cc;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;


public interface AuraRotation {
    String getName();
    void progress(LocalPlayer player, LivingEntity target, Vec3 targetEyePos, boolean attackLikely);
    default void onAttack() {}
    default void reset() {}
}