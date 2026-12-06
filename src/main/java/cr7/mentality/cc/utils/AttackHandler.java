package cr7.mentality.cc.utils;

import cr7.mentality.Client;
import cr7.mentality.cc.AuraRotation;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.cc.RotationRegistry;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.enjoy.event.list.SprintEvent;
import cr7.mentality.kitty.module.impl.combat.AuraModule;
import cr7.mentality.kitty.module.impl.combat.ElytraTarget;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static cr7.mentality.IMinecraft.mc;

public class AttackHandler {

    private static final AttackHandler INSTANCE = new AttackHandler();

    public static AttackHandler getInstance() {
        return INSTANCE;
    }

    @Getter @Setter
    private LivingEntity target;
    @Getter
    private int cooldownTicks = 0;
    @Getter
    private int shieldBreakerCooldown = 0;
    private boolean swapped = false;
    private boolean skipTick = false;
    private ItemStack lastItem = null;
    private int attackId = 0;
    private int attackIdPrev = 0;

    public AttackHandler() {
        EventManager.register(this);
    }

    public static void reset() {
        INSTANCE.target = null;
        INSTANCE.cooldownTicks = 0;
        INSTANCE.shieldBreakerCooldown = 0;
        INSTANCE.swapped = false;
        INSTANCE.skipTick = false;
        INSTANCE.attackId = 0;
        INSTANCE.attackIdPrev = 0;
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (mc.player == null) return;

        if (event.getPhase() == PlayerTickEvent.Phase.PRE) {
            if (this.cooldownTicks > 0) {
                this.cooldownTicks--;
            }
            if (this.shieldBreakerCooldown > 0) {
                this.shieldBreakerCooldown--;
            }
            this.skipTick = false;
        }

        if (event.getPhase() == PlayerTickEvent.Phase.POST) {
            this.attackId++;
        }
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (mc.player == null) return;

        if (event.isSend() && event.getPacket() instanceof ServerboundSetCarriedItemPacket packet) {
            ItemStack current = mc.player.getInventory().getItem(packet.getSlot());
            if (this.lastItem != null && current.getItem() == this.lastItem.getItem()) {
                return;
            }
            this.lastItem = mc.player.getMainHandItem();
            this.swapped = true;
        }
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        this.swapped = false;
    }


    @EventTarget
    public void onSprint(SprintEvent event) {
        if (mc.player == null || this.target == null) return;

        AuraModule aura = AuraModule.INSTANCE;
        if (aura == null || !aura.isEnabled()) return;

        if (this.canStopSprinting(aura)) {
            event.setSprinting(false);
        }
    }

    public boolean canStopSprinting(AuraModule aura) {
        LocalPlayer player = mc.player;
        if (player == null || this.target == null) return false;
        if (!isInAttackRange(player, this.target, aura)) {return false;}
       // if (aura.getRaytrace().getValue() && !isRaycastHit(this.target, aura)) {return false;}
        boolean notCrit = isCrits(player, aura);
        boolean isFalling = player.fallDistance > 0.0f || player.getDeltaMovement().y < 0.0;
        boolean regularCritStop = aura.getOnlyCrits().getValue() && !notCrit && isFalling && this.cooldownTicks == 0;
        boolean waterStop = player.isUnderWater() && this.cooldownTicks <= 1;
        boolean webStop = isInCobweb(player) && (canAttack(this.target, aura) || this.cooldownTicks <= 1);
        return regularCritStop || waterStop || webStop;
    }

    public boolean isCrits(Player player, AuraModule aura) {
        if (!aura.getSmartCrits().getValue()) {
            return false;
        }

        double effectiveJumpHeight = player.maxUpStep();
        Vec3 jumpVec = new Vec3(0.0, effectiveJumpHeight, 0.0);
        Vec3 allowedMovement = player.collide(jumpVec);

        boolean ceilingBlocked = allowedMovement.y < (player.maxUpStep() - 0.5) && player.onGround();

        return player.isInLava()
                || player.onClimbable()
                || (player.getPose() == Pose.SWIMMING && player.isUnderWater())
                || player.hasEffect(MobEffects.LEVITATION)
                || player.hasEffect(MobEffects.BLINDNESS)
                || isInCobweb(player)
                || player.isFallFlying()
                || player.isPassenger()
                || player.getAbilities().flying
                || ceilingBlocked
                || (player.onGround() && !mc.options.keyJump.isDown());
    }

    public boolean canAttack(LivingEntity target, AuraModule aura) {
        LocalPlayer player = mc.player;
        if (player == null || target == null) return false;

        boolean notCrit = isCrits(player, aura);

        float scale = player.getAttackStrengthScale(0.5F);
        float requiredScale = this.swapped && !notCrit ? 0.94F : (notCrit ? 0.85F : 0.91F);

        boolean maceBonus = player.getMainHandItem().getItem() instanceof MaceItem && player.fallDistance > 2.5f;

        return (scale > requiredScale || maceBonus) && canCrit(player, target, aura, notCrit) && this.cooldownTicks <= 0 && Math.abs(this.attackId - this.attackIdPrev) >= 0 && isRaycastHit(target, aura);
    }

    public boolean canCrit(Player player, LivingEntity target, AuraModule aura, boolean notCrit) {
        if (!aura.getOnlyCrits().getValue()) {return true;}
        if (notCrit) {return true;}
        if (player.isInWater()) {return !player.isSprinting();}
        return player.fallDistance > 0.0f && !player.isSprinting() && !player.onGround();
    }

    public boolean isRaycastHit(LivingEntity target, AuraModule aura) {
        if (target == null || mc.player == null) return false;
        if (mc.player.getBoundingBox().intersects(target.getBoundingBox())) return true;
        ElytraTarget elytraTarget = ElytraTarget.INSTANCE;
        if (elytraTarget != null && elytraTarget.isCloseHit(target)) return true;
        float range = aura.getEffectiveAttackRange();
        double checkRange = range + 0.25D;
        if (mc.player.distanceToSqr(target) > checkRange * checkRange) return false;
        if (!aura.getRaytrace().getValue()) return true;
        float yaw = RotationHandler.isActive() ? RotationHandler.getServerYaw() : mc.player.getYRot();
        float pitch = RotationHandler.isActive() ? RotationHandler.getServerPitch() : mc.player.getXRot();
        return RayTraceUtils.isLookingAt(target, range, yaw, pitch);
    }

    public static boolean isInCobweb(Player player) {
        if (mc.level == null || player == null) return false;
        BlockPos pos = player.blockPosition();
        return mc.level.getBlockState(pos).is(Blocks.COBWEB) || mc.level.getBlockState(pos.above()).is(Blocks.COBWEB);
    }

    public static boolean isInAttackRange(Player player, LivingEntity target, AuraModule aura) {
        if (player.getBoundingBox().intersects(target.getBoundingBox())) return true;
        return player.distanceTo(target) <= aura.getEffectiveAttackRange();
    }

    public static boolean isWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.is(ItemTags.SWORDS)
                || stack.is(ItemTags.AXES)
                || stack.is(ItemTags.PICKAXES)
                || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES)
                || stack.is(Items.TRIDENT)
                || stack.is(Items.MACE);
    }

    public void handleAttack(LivingEntity target, AuraModule aura, AuraRotation rotation) {
        LocalPlayer player = mc.player;
        if (player == null || target == null || mc.gameMode == null) return;

        this.target = target;

        if (player.isUsingItem()) {
            if (player.getUseItem().getItem() == Items.SHIELD) {
                if (canAttack(target, aura) && this.cooldownTicks == 0) {
                    mc.gameMode.releaseUsingItem(player);
                    this.skipTick = true;
                    return;
                }
            }
            if (aura.getPauseEating().getValue() && aura.isEating()) {
                return;
            }
        }

        if (aura.getBreakShield().getValue() && target.isBlocking() && isRaycastHit(target, aura) && this.shieldBreakerCooldown == 0) {
            int axeSlotHotbar = findAxe(0, 9);
            if (player.getMainHandItem().getItem() instanceof AxeItem) {
                performHit(player, target, rotation);
                this.shieldBreakerCooldown = 8;
                return;
            } else if (axeSlotHotbar != -1) {
                int prev = player.getInventory().getSelectedSlot();
                player.getInventory().setSelectedSlot(axeSlotHotbar);
                performHit(player, target, rotation);
                player.getInventory().setSelectedSlot(prev);
                this.shieldBreakerCooldown = 8;
                return;
            }
        }

        if (canAttack(target, aura)) {
            performHit(player, target, rotation);
            this.cooldownTicks = 10;
            this.attackIdPrev = this.attackId;
            this.attackId = 0;
        }
    }

    private void performHit(LocalPlayer player, LivingEntity target, AuraRotation rotation) {
        mc.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        player.resetAttackStrengthTicker();

        if (rotation != null) {
            rotation.onAttack();
        }
    }


    private int findAxe(int start, int end) {
        if (mc.player == null) return -1;
        for (int i = start; i < end; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof AxeItem) {
                return i;
            }
        }
        return -1;
    }
}