package cr7.mentality.auxiliary.client.clients;

import cr7.mentality.kitty.module.impl.combat.AntiBot;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import cr7.mentality.Client;
import cr7.mentality.kitty.sosiski.friend.FriendManager;
import cr7.mentality.kitty.module.impl.combat.AuraModule;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;

import java.util.Comparator;

import static cr7.mentality.IMinecraft.mc;


public final class Targets {

    @Getter
    private static LivingEntity target;
    @Getter
    @Setter
    private static LivingEntity lastTarget;
    @Getter
    private static boolean targetLocked = false;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    public static boolean isNaked(Player player) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!player.getItemBySlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }


    public static boolean isFriend(Player player) {
        if (player == null) return false;
        try {
            if (FriendManager.getInstance().isFriend(player)) return true;
        } catch (Throwable ignored) {}
        try {
            if (FriendManager.getInstance().isFriend(player.getScoreboardName())) return true;
        } catch (Throwable ignored) {}
        return false;
    }


    public static Player findCrystalTarget(double range) {
        if (mc.player == null || mc.level == null) return null;

        double maxDistSq = range * range;

        return mc.level.players().stream()
                .filter(p -> p != mc.player)
                .filter(p -> p.isAlive() && !p.isDeadOrDying() && !p.isRemoved())
                .filter(p -> !p.isSpectator() && !p.isCreative())
                .filter(p -> !isFriend(p))
                .filter(p -> !isNaked(p))
                .filter(p -> mc.player.distanceToSqr(p) <= maxDistSq)
                .min(Comparator.comparingDouble(p -> mc.player.distanceToSqr(p)))
                .orElse(null);
    }

    public static boolean isValidTarget(Entity entity, double range, MultiModeSetting filter) {
        if (mc.player == null || entity == null || entity == mc.player) return false;
        if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isDeadOrDying() || living.isRemoved()) return false;
        if (mc.player.distanceToSqr(entity) > (range * range)) return false;

        if (entity instanceof Player player) {
            if (player.isCreative() || player.isSpectator()) return false;
            if (Client.INSTANCE.moduleManager.getModule(AntiBot.class).isEnabled() && AntiBotUtility.isBoot(player) ) return false;
            boolean friend = isFriend(player);
            boolean friendsEnabled = filter != null && (filter.isEnabled("Friends") || filter.isEnabled("Друзья"));

            if (friend && !friendsEnabled) {
                return false;
            }

            boolean playersEnabled = filter == null || filter.isEnabled("Players") || filter.isEnabled("Игроки");
            if (!playersEnabled && !friend) return false;

            boolean nakedEnabled = filter != null && (filter.isEnabled("Naked") || filter.isEnabled("Голые"));
            if (!nakedEnabled && isNaked(player)) return false;

            return true;
        }

        if (filter == null) return false;

        if (filter.isEnabled("Villagers") && (entity instanceof Villager || entity instanceof IronGolem)) return true;
        if ((filter.isEnabled("Mobs") || filter.isEnabled("Мобы")) && (entity instanceof Enemy)) return true;
        if ((filter.isEnabled("Animals") || filter.isEnabled("Животные")) &&
                (entity instanceof Animal || entity instanceof WaterAnimal || entity instanceof AmbientCreature)) return true;

        return false;
    }

    public static LivingEntity findTarget(double range, MultiModeSetting filter) {
        if (mc.player == null || mc.level == null) {
            reset();
            return null;
        }

        lastTarget = target;
        double rangeSq = range * range;

        if (target != null && target.isAlive() && !target.isRemoved() && !target.isDeadOrDying()
                && mc.player.distanceToSqr(target) <= rangeSq
                && isValidTarget(target, range, filter)) {
            targetLocked = true;
            return target;
        }

        unlockTarget();

        LivingEntity bestTarget = null;
        double bestDistSq = rangeSq;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living == mc.player) continue;
            if (!living.isAlive() || living.isRemoved() || living.isDeadOrDying()) continue;

            double distSq = mc.player.distanceToSqr(living);
            if (distSq > rangeSq) continue;
            if (!isValidTarget(living, range, filter)) continue;

            if (bestTarget == null || distSq < bestDistSq) {
                bestTarget = living;
                bestDistSq = distSq;
            }
        }

        target = bestTarget;
        targetLocked = (target != null);

        return target;
    }

    public static LivingEntity findTarget(LivingEntity currentTarget, double range, MultiModeSetting filter) {
        if (currentTarget != null && target == null) {
            target = currentTarget;
        }
        return findTarget(range, filter);
    }

    public static void unlockTarget() {
        target = null;
        targetLocked = false;
    }

    public static void reset() {
        target = null;
        lastTarget = null;
        targetLocked = false;
    }

    public static void lockTarget() {
        if (target != null) {
            targetLocked = true;
        }
    }

    public static LivingEntity getCurrentTarget() {
        if (target != null && target.isAlive() && !target.isRemoved()) {
            return target;
        }

        if (mc.player == null || mc.level == null) return null;

        if (Client.INSTANCE != null && Client.INSTANCE.moduleManager != null) {
            AuraModule aura = (AuraModule) Client.INSTANCE.moduleManager.getAuraModule();
            if (aura != null && aura.isEnabled() && aura.getTarget() != null && aura.getTarget().isAlive()) {
                return aura.getTarget();
            }
        }

        return null;
    }
}