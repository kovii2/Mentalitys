package cr7.mentality.kitty.module.impl.combat;

import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.enjoy.event.list.SprintEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.sosiski.friend.FriendManager;
import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

@Getter
public class TriggerBot extends Module {
    public static TriggerBot INSTANCE;

    private final CheckBox onlycrit = checkbox("Only Crits", true);
    private final CheckBox spaceOnly = checkbox("Only Space", false).visible(onlycrit::getValue);
    private final CheckBox shieldcheck = checkbox("Check Target Shield", true);
    private final CheckBox selfshieldcheck = checkbox("Unblock Own Shield", true);
    private final CheckBox randomDelay = checkbox("Random Delay", false);
    private final CheckBox pauseEating = checkbox("Pause while Eating", true);

    private final Random random = new Random();
    private int ticksToWait = 0;
    private int currentTick = 0;
    private LivingEntity currentTarget = null;

    public TriggerBot() {
        super("TriggerBot", "Сам бьет когда на цели", Category.COMBAT);
        sub("Legit");
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.currentTick = 0;
        this.ticksToWait = 0;
        this.currentTarget = null;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.currentTick = 0;
        this.ticksToWait = 0;
        this.currentTarget = null;
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (!inGame() || player() == null || mc.gameMode == null || screen() != null) {
            this.currentTarget = null;
            return;
        }

        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;

        if (!(mc.crosshairPickEntity instanceof LivingEntity target)) {
            this.currentTarget = null;
            return;
        }

        if (!isValidTarget(target)) {
            this.currentTarget = null;
            return;
        }

        this.currentTarget = target;

        if (this.randomDelay.getValue()) {
            if (this.currentTick < this.ticksToWait) {
                this.currentTick++;
                return;
            }
        }

        if (canAttack(target)) {
            if (player().isUsingItem() && player().getUseItem().is(Items.SHIELD)) {
                if (this.selfshieldcheck.getValue()) {
                    mc.gameMode.releaseUsingItem(player());
                } else {
                    return;
                }
            }

            mc.gameMode.attack(player(), target);
            player().swing(InteractionHand.MAIN_HAND);
            player().resetAttackStrengthTicker();

            if (this.randomDelay.getValue()) {
                this.ticksToWait = this.random.nextInt(3);
                this.currentTick = 0;
            }
        }
    }


    @EventTarget
    public void onSprint(SprintEvent event) {
        if (!inGame() || player() == null || this.currentTarget == null) return;

        if (this.onlycrit.getValue()) {
            boolean notCrit = isBypassCrit(player());
            boolean isFalling = player().fallDistance > 0.0f || player().getDeltaMovement().y < 0.0;

            if (!notCrit && isFalling && player().getAttackStrengthScale(0.5f) > 0.90f) {
                event.setSprinting(false);
            }
        }
    }

    public boolean canAttack(LivingEntity target) {
        boolean notCrit = isBypassCrit(player());

        float scale = player().getAttackStrengthScale(0.5f);
        float requiredScale = notCrit ? 0.88f : 0.92f;

        if (scale < requiredScale) {
            return false;
        }

        return canCrit(notCrit);
    }

    public boolean canCrit(boolean notCrit) {
        if (!this.onlycrit.getValue() || notCrit) {
            return true;
        }

        if (player().isInWater()) {
            return !player().isSprinting();
        }

        return player().fallDistance > 0.0f && !player().isSprinting() && !player().onGround();
    }


    public boolean isBypassCrit(Player player) {
        double step = player.maxUpStep();
        Vec3 jumpVec = new Vec3(0.0, step, 0.0);
        Vec3 allowed = player.collide(jumpVec);
        boolean ceilingBlocked = allowed.y < (step - 0.5) && player.onGround();

        return player.isInLava()
                || player.onClimbable()
                || (player.getPose() == Pose.SWIMMING && player.isUnderWater())
                || player.hasEffect(MobEffects.LEVITATION)
                || player.hasEffect(MobEffects.BLINDNESS)
                || player.hasEffect(MobEffects.SLOW_FALLING)
                || isInCobweb(player)
                || player.isFallFlying()
                || player.isPassenger()
                || player.getAbilities().flying
                || ceilingBlocked
                || (this.spaceOnly.getValue() && player.onGround() && !mc.options.keyJump.isDown());
    }

    private boolean isValidTarget(LivingEntity target) {
        if (!target.isAlive() || target.isDeadOrDying()) return false;

        if (target instanceof Player targetPlayer && FriendManager.getInstance().isFriend(targetPlayer)) {
            return false;
        }

        if (this.pauseEating.getValue() && isEating()) {
            return false;
        }

        if (this.shieldcheck.getValue() && target.isUsingItem() && target.getUseItem().getItem() instanceof ShieldItem) {
            return false;
        }

        if (!this.selfshieldcheck.getValue() && player().isUsingItem() && player().getUseItem().getItem() instanceof ShieldItem) {
            return false;
        }

        return true;
    }

    private boolean isEating() {
        if (player() == null || !player().isUsingItem()) return false;
        ItemUseAnimation anim = player().getUseItem().getUseAnimation();
        return anim == ItemUseAnimation.EAT || anim == ItemUseAnimation.DRINK;
    }

    private boolean isInCobweb(Player player) {
        if (mc.level == null || player == null) return false;
        BlockPos pos = player.blockPosition();
        return mc.level.getBlockState(pos).is(Blocks.COBWEB) || mc.level.getBlockState(pos.above()).is(Blocks.COBWEB);
    }
}