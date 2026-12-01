package cr7.mentality.kitty.module.impl.utility;

import com.mojang.authlib.GameProfile;
import cr7.mentality.auxiliary.client.sounds.SoundUtil;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.TextSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Field;
import java.util.UUID;

public final class FakePlayer extends Module {

    private static final int FAKE_PLAYER_ID = -1337;
    private static final EntityDataAccessor<Byte> SKIN_CUSTOMISATION = resolveSkinCustomisation();
    private TextSetting name = text("Namg","StaryBog");
    private FakePlayerEntity fakePlayer;

    public FakePlayer() {
        super("FakePlayer", "Сdadasd", Category.UTILITY);sub("Misc");
    }

    @Override
    public void onEnable() {
        if (mc.player == null || mc.level == null) {
            toggle();
            return;
        }

        spawnFakePlayer(mc);
    }

    @Override
    public void onDisable() {
        removeFakePlayer();
    }

    private void spawnFakePlayer(Minecraft mc) {
        removeFakePlayer();

        GameProfile fakeProfile = new GameProfile(UUID.randomUUID(), name.get(), mc.player.getGameProfile().properties());

        this.fakePlayer = new FakePlayerEntity(mc.level, fakeProfile);
        this.fakePlayer.setId(FAKE_PLAYER_ID);

        this.fakePlayer.copyPosition(mc.player);
        this.fakePlayer.setYHeadRot(mc.player.getYHeadRot());
        this.fakePlayer.yHeadRotO = mc.player.getYHeadRot();
        this.fakePlayer.setYBodyRot(mc.player.yBodyRot);
        this.fakePlayer.yBodyRotO = mc.player.yBodyRot;
        this.fakePlayer.setOnGround(mc.player.onGround());

        if (SKIN_CUSTOMISATION != null) {
            this.fakePlayer.getEntityData().set(SKIN_CUSTOMISATION, (byte) 127);
        }

        this.fakePlayer.setHealth(20.0F);
        this.fakePlayer.setAbsorptionAmount(16.0F);

        this.fakePlayer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        this.fakePlayer.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        this.fakePlayer.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
        this.fakePlayer.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));

        this.fakePlayer.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        this.fakePlayer.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));

        mc.level.addEntity(this.fakePlayer);
    }

    private void removeFakePlayer() {
        if (this.fakePlayer != null) {
            this.fakePlayer.discard();
            this.fakePlayer = null;
        }
    }

    @SuppressWarnings("unchecked")
    private static EntityDataAccessor<Byte> resolveSkinCustomisation() {
        Class<?> clazz = Player.class;
        while (clazz != null && clazz != Object.class) {
            for (Field field : clazz.getDeclaredFields()) {
                if ("DATA_PLAYER_MODE_CUSTOMISATION".equals(field.getName())) {
                    try {
                        field.setAccessible(true);
                        return (EntityDataAccessor<Byte>) field.get(null);
                    } catch (Exception ignored) {
                    }
                }
            }
            clazz = clazz.getSuperclass();
        }
        return null;
    }

    public static class FakePlayerEntity extends RemotePlayer {

        public FakePlayerEntity(ClientLevel level, GameProfile profile) {
            super(level, profile);
        }

        @Override
        public boolean hurtClient(DamageSource damageSource) {
            if (this.isInvulnerable()) return false;

            if (this.hurtTime > 0) return false;

            this.hurtTime = this.hurtDuration = 10;

            Player attacker = damageSource.getEntity() instanceof Player p ? p : mc.player;
            float damage = 4.0F;

            if (attacker != null) {
                damage = handleAttackSoundsAndDamage(attacker);
            }

            float absorption = this.getAbsorptionAmount();
            if (absorption > 0) {
                if (damage <= absorption) {
                    this.setAbsorptionAmount(absorption - damage);
                    damage = 0;
                } else {
                    this.setAbsorptionAmount(0);
                    damage -= absorption;
                }
            }

            float hp = this.getHealth() - damage;

            if (hp <= 0.0F) {
                popTotem();
            } else {
                this.setHealth(hp);
                float pitch = (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F;
                SoundUtil.playSound(SoundEvents.PLAYER_HURT, 1.0F, pitch);
            }

            return true;
        }

        private float handleAttackSoundsAndDamage(Player attacker) {
            float cooldown = attacker.getAttackStrengthScale(0.5F);
            boolean isCharged = cooldown > 0.85F;
            boolean isCrit = isCharged && (attacker.fallDistance > 0.0F || (!attacker.onGround() && attacker.getDeltaMovement().y < 0)) && !attacker.onClimbable() && !attacker.isInWater() && !attacker.isPassenger() && !attacker.isSprinting();
            boolean isSprintHit = isCharged && attacker.isSprinting();
            boolean isSweep = isCharged && !isCrit && !isSprintHit && attacker.onGround() && isHoldingSword(attacker.getMainHandItem());
            float damage = 4.0F;
            if (isCrit) {
                damage = 7.5F;
                SoundUtil.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
                spawnCritParticles();
            } else if (isSprintHit) {
                damage = 5.0F;
                SoundUtil.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 1.0F);
            } else if (isSweep) {
                damage = 4.5F;
                SoundUtil.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.0F);
                spawnSweepParticles();
            } else if (isCharged) {
                damage = 4.5F;
                SoundUtil.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
            } else {
                damage = 1.0F;
                SoundUtil.playSound(SoundEvents.PLAYER_ATTACK_WEAK, 1.0F, 1.0F);
            }

            return damage;
        }

        private boolean isHoldingSword(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            var item = stack.getItem();
            return item == Items.DIAMOND_SWORD
                    || item == Items.NETHERITE_SWORD
                    || item == Items.IRON_SWORD
                    || item == Items.STONE_SWORD
                    || item == Items.WOODEN_SWORD
                    || item == Items.GOLDEN_SWORD
                    || item.toString().toLowerCase().contains("sword");
        }

        private void spawnCritParticles() {
            if (this.level() == null) return;
            for (int i = 0; i < 16; i++) {
                double dx = (this.random.nextDouble() - 0.5D) * 0.7D;
                double dy = (this.random.nextDouble() - 0.5D) * 0.7D;
                double dz = (this.random.nextDouble() - 0.5D) * 0.7D;
                this.level().addParticle(
                        ParticleTypes.CRIT,
                        this.getX() + dx,
                        this.getY() + this.getBbHeight() * 0.5D + dy,
                        this.getZ() + dz,
                        dx * 2.0D, dy * 2.0D, dz * 2.0D
                );
            }
        }

        private void spawnSweepParticles() {
            if (this.level() == null) return;
            double x = this.getX() - Math.sin(Math.toRadians(this.getYRot())) * 0.5D;
            double z = this.getZ() + Math.cos(Math.toRadians(this.getYRot())) * 0.5D;
            this.level().addParticle(ParticleTypes.SWEEP_ATTACK, x, this.getY() + this.getBbHeight() * 0.5D, z, 0, 0, 0);
        }

        public void popTotem() {
            this.setHealth(20.0F);
            this.setAbsorptionAmount(8.0F);

            SoundUtil.playSound(SoundEvents.TOTEM_USE, 1.0F, 1.0F);

            if (this.level() != null) {
                for (int i = 0; i < 35; i++) {
                    double vx = (this.random.nextDouble() - 0.5D) * 0.6D;
                    double vy = this.random.nextDouble() * 0.5D;
                    double vz = (this.random.nextDouble() - 0.5D) * 0.6D;
                    this.level().addParticle(
                            ParticleTypes.TOTEM_OF_UNDYING,
                            this.getX(), this.getY() + 1.0D, this.getZ(),
                            vx, vy, vz
                    );
                }
            }

            this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        }

        @Override
        public void tick() {
            super.tick();
            if (this.hurtTime > 0) {
                this.hurtTime--;
            }
        }

        @Override
        public boolean isAttackable() {
            return true;
        }
    }
}