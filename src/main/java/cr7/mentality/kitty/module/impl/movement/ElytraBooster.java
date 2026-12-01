package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.cc.Angle;
import cr7.mentality.cc.utils.AttackHandler;
import cr7.mentality.cc.utils.PredictUtils;
import cr7.mentality.cc.utils.rocket.RocketInput;
import cr7.mentality.cc.utils.rocket.RocketResult;
import cr7.mentality.cc.utils.rocket.RocketUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.FireworkEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.enjoy.event.list.UpdateVelocityEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.combat.AuraModule;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public class ElytraBooster extends Module {

    public static final double REALLY_WORLD_YAW_SPEED = 1.995;
    public static final double REALLY_WORLD_PITCH_SPEED = 3.0;
    public static final double BRAVO_YAW_SPEED = 2.195;
    public static final double BRAVO_PITCH_SPEED = 2.195;
    public static final double FIREWORK_TARGET_YAW_LIMIT = 80.0;

    public final ModeSetting mode = mode("Mode", "Grim", "Grim", "GroundedGrim", "ReallyWorld", "Bravo");

    public Object groundedLevel;
    public boolean groundedWasGliding;
    public int groundedGlideStart = Integer.MIN_VALUE;
    public int groundedPushTick = Integer.MIN_VALUE;
    public int groundedHardTick = Integer.MIN_VALUE;
    public int groundedTravelTick = Integer.MIN_VALUE;

    public int lastFireworkTick = Integer.MIN_VALUE;
    public int fireworkCount = 0;
    public Vec3 lastServerVelocity = null;

    private float previousYaw;
    private float previousPitch;
    private float lastYaw;
    private float lastPitch;

    public ElytraBooster() {
        super("ElytraBooster", "Ускорение на элитрах", Category.MOVEMENT);
        sub("Basic");
    }

    public void resetBoost() {
        this.lastFireworkTick = Integer.MIN_VALUE;
        this.fireworkCount = 0;
        this.lastServerVelocity = null;
        this.groundedLevel = null;
        this.groundedWasGliding = false;
        this.groundedGlideStart = Integer.MIN_VALUE;
        this.groundedPushTick = Integer.MIN_VALUE;
        this.groundedHardTick = Integer.MIN_VALUE;
        this.groundedTravelTick = Integer.MIN_VALUE;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        resetBoost();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        resetBoost();
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (!inGame() || player() == null) return;

        if (event.isReceive()) {
            if (event.getPacket() instanceof ClientboundPlayerPositionPacket) {
                resetBoost();
            } else if (event.getPacket() instanceof ClientboundSetEntityMotionPacket motion && motion.id() == player().getId()) {
                resetBoost();
            }
        }
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (!inGame() || player() == null || mc.level == null) {
            resetBoost();
            return;
        }

        if (event.getPhase() == PlayerTickEvent.Phase.PRE) {
            if (this.groundedLevel != mc.level) {
                this.resetBoost();
                this.groundedLevel = mc.level;
                this.groundedWasGliding = player().isFallFlying();
            }

            boolean gliding = player().isFallFlying();
            if (gliding && !this.groundedWasGliding) {
                this.groundedGlideStart = player().tickCount;
            }
            if (!gliding) {
                this.lastFireworkTick = Integer.MIN_VALUE;
                this.fireworkCount = 0;
                this.lastServerVelocity = null;
                this.groundedGlideStart = Integer.MIN_VALUE;
            }
            this.groundedWasGliding = gliding;

            this.previousYaw = this.lastYaw;
            this.previousPitch = this.lastPitch;
            this.lastYaw = player().getYRot();
            this.lastPitch = player().getXRot();
        }
    }

    @EventTarget
    public void onFirework(FireworkEvent event) {
        if (!inGame() || player() == null) return;
        if (event.getBoostedEntity() != player()) return;

        if (this.lastFireworkTick != player().tickCount) {
            this.lastServerVelocity = event.getOldVelocity();
            this.lastFireworkTick = player().tickCount;
            this.fireworkCount = 1;
        } else {
            this.fireworkCount++;
        }
    }

    @EventTarget
    public void onTravel(UpdateVelocityEvent event) {
        if (!inGame() || player() == null || event.getEntity() != player()) return;

        AuraModule aura = AuraModule.INSTANCE;
        boolean canAttack = aura != null && aura.isEnabled() && aura.getTarget() != null
                && AttackHandler.getInstance().canAttack(aura.getTarget(), aura);

        if (canAttack) {
            return;
        }

        if (!player().isFallFlying()) {
            resetBoost();
            return;
        }

        int ticksSinceFirework = player().tickCount - this.lastFireworkTick;
        if (ticksSinceFirework != 1 || this.lastServerVelocity == null) {
            return;
        }

        Vec3 vanillaVelocity = event.getOldVelocity();
        float currentYaw = player().getYRot();
        float currentPitch = player().getXRot();

        float prevYaw = this.previousYaw;
        float prevPitch = this.previousPitch;
        if (currentYaw != this.lastYaw || currentPitch != this.lastPitch) {
            prevYaw = this.lastYaw;
            prevPitch = this.lastPitch;
        }

        Vec3 currentLook = player().calculateViewVector(currentPitch, currentYaw);
        Vec3 lastLook = this.mode.is("GroundedGrim")
                ? player().calculateViewVector(this.lastPitch, this.lastYaw)
                : player().calculateViewVector(prevPitch, prevYaw);

        Vec3 boosted;
        if (this.mode.is("GroundedGrim")) {
            boosted = this.groundedGrimBoost(currentLook, lastLook, currentPitch, vanillaVelocity);
        } else {
            boosted = this.grimBoost(currentLook, lastLook, currentPitch, vanillaVelocity);
            if (this.mode.is("ReallyWorld")) {
                boosted = this.limitReallyWorldBoost(boosted, vanillaVelocity);
            } else if (this.mode.is("Bravo")) {
                boosted = this.limitBravoBoost(boosted, vanillaVelocity);
            }
        }

        if (boosted != null && Double.isFinite(boosted.x) && Double.isFinite(boosted.y) && Double.isFinite(boosted.z)) {
            event.setOldVelocity(this.mode.is("GroundedGrim") ? boosted : this.limitFireworkForTargetYaw(boosted));
        }
    }


    public Vec3 groundedGrimBoost(Vec3 currentLook, Vec3 lastLook, float currentPitch, Vec3 vanillaVelocity) {
        int tick = player().tickCount;
        if (this.lastServerVelocity != null
                && this.fireworkCount > 0
                && this.groundedTravelTick != tick
                && !player().isInWater()
                && !player().isInLava()
                && !player().onGround()
                && !player().onClimbable()
                && !player().isPassenger()
                && !player().isSpectator()
                && !player().getAbilities().flying
                && !this.inStuckBlock()) {

            this.groundedTravelTick = tick;
            double gravity = player().getGravity();
            boolean slowFalling = player().hasEffect(MobEffects.SLOW_FALLING);

            Vec3 actualInput = player().getDeltaMovement();
            Vec3 localBaseline = RocketUtil.travel(actualInput, currentLook, currentPitch, actualInput.y, gravity, slowFalling, false);
            if (localBaseline.distanceToSqr(vanillaVelocity) > 1.0E-8) {
                return vanillaVelocity;
            }

            AABB box = player().getBoundingBox();
            Predicate<Entity> pushable = EntitySelector.pushableBy(player());

            for (Entity entity : mc.level.getEntities(player(), box.inflate(1.0))) {
                if (entity instanceof AbstractBoat || entity instanceof Shulker || entity instanceof HappyGhast) {
                    this.groundedHardTick = tick;
                }

                if (pushable.test(entity) && entity.getBoundingBox().intersects(box.inflate(0.5))) {
                    this.groundedPushTick = tick;
                }
            }

            boolean hardRecent = recent(this.groundedHardTick, tick, 3);
            double horizontalExtra = recent(this.groundedPushTick, tick, 3) ? 0.05 : 0.0;
            double verticalExtra = 0.0;
            if (recent(this.groundedHardTick, tick, 2)) {
                horizontalExtra += 0.03;
                verticalExtra += 0.03;
            }

            if (recent(this.groundedGlideStart, tick, 4)) {
                double decay = 1.0 - (tick - this.groundedGlideStart) / 5.0;
                horizontalExtra += 0.1 * decay;
                verticalExtra += 0.2 * decay;
            }

            double reach = Math.max(actualInput.length(), this.lastServerVelocity.length()) + 3.0;
            AABB search = box.inflate(reach);
            List<VoxelShape> entityShapes = mc.level.getEntityCollisions(player(), search);
            UnaryOperator<Vec3> collisions = mc.level.noCollision(player(), search)
                    ? UnaryOperator.identity()
                    : velocity -> Entity.collideBoundingBox(player(), velocity, box, mc.level, entityShapes);

            RocketInput input = new RocketInput(
                    this.lastServerVelocity,
                    currentLook,
                    lastLook,
                    currentPitch,
                    gravity,
                    slowFalling,
                    this.fireworkCount,
                    0.02,
                    horizontalExtra,
                    verticalExtra,
                    2.0E-4,
                    false,
                    false,
                    true,
                    hardRecent
            );

            RocketResult selection = RocketUtil.select(input, null, collisions);
            return selection == null ? vanillaVelocity : selection.velocity();
        } else {
            return vanillaVelocity;
        }
    }

    private static boolean recent(int previous, int tick, int window) {
        return previous != Integer.MIN_VALUE && tick >= previous && tick - previous <= window;
    }

    public boolean inStuckBlock() {
        AABB box = player().getBoundingBox().deflate(1.0E-5);
        MutableBlockPos pos = new MutableBlockPos();

        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
            for (int y = Mth.floor(box.minY); y <= Mth.floor(box.maxY); y++) {
                for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                    BlockState state = mc.level.getBlockState(pos.set(x, y, z));
                    if (state.is(Blocks.COBWEB) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.POWDER_SNOW)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public Vec3 grimBoost(Vec3 currentLook, Vec3 lastLook, float currentPitch, Vec3 vanillaVelocity) {
        if (this.lastServerVelocity == null || this.fireworkCount <= 0) {
            return vanillaVelocity;
        }

        double gravity = player().getGravity();
        boolean slowFalling = player().hasEffect(MobEffects.SLOW_FALLING);

        RocketInput input = new RocketInput(
                this.lastServerVelocity,
                currentLook,
                lastLook,
                currentPitch,
                gravity,
                slowFalling,
                this.fireworkCount,
                0.08,
                0.001,
                0.001,
                2.0E-4,
                false,
                false,
                true,
                false
        );

        RocketResult selection = RocketUtil.select(input, null, UnaryOperator.identity());
        return selection == null ? vanillaVelocity : selection.velocity();
    }

    public Vec3 limitReallyWorldBoost(Vec3 boosted, Vec3 vanillaVelocity) {
        if (boosted == null) return null;

        double horizontalLimit = Math.max(REALLY_WORLD_YAW_SPEED, vanillaVelocity.horizontalDistance());
        double horizontalSpeed = boosted.horizontalDistance();
        if (horizontalSpeed > horizontalLimit) {
            double scale = horizontalLimit / horizontalSpeed;
            boosted = new Vec3(boosted.x * scale, boosted.y, boosted.z * scale);
        }

        double totalLimit = Math.max(REALLY_WORLD_PITCH_SPEED, vanillaVelocity.length());
        double totalSpeed = boosted.length();
        if (totalSpeed > totalLimit) {
            boosted = boosted.scale(totalLimit / totalSpeed);
        }
        return boosted;
    }

    public Vec3 limitBravoBoost(Vec3 boosted, Vec3 vanillaVelocity) {
        if (boosted == null) return null;

        double horizontalLimit = Math.max(BRAVO_YAW_SPEED, vanillaVelocity.horizontalDistance());
        double horizontalSpeed = boosted.horizontalDistance();
        if (horizontalSpeed > horizontalLimit) {
            double scale = horizontalLimit / horizontalSpeed;
            boosted = new Vec3(boosted.x * scale, boosted.y, boosted.z * scale);
        }

        double totalLimit = Math.max(BRAVO_PITCH_SPEED, vanillaVelocity.length());
        double totalSpeed = boosted.length();
        if (totalSpeed > totalLimit) {
            boosted = boosted.scale(totalLimit / totalSpeed);
        }
        return boosted;
    }

    public Vec3 limitFireworkForTargetYaw(Vec3 boosted) {
        Double targetSpeed = this.restrictedTargetSpeed();
        if (targetSpeed == null) {
            return boosted;
        } else {
            return boosted.lengthSqr() > 1.0E-12 ? boosted.normalize().scale(targetSpeed) : Vec3.ZERO;
        }
    }

    public Double restrictedTargetSpeed() {
        AuraModule aura = AuraModule.INSTANCE;
        LivingEntity target = aura != null && aura.isEnabled() ? aura.getTarget() : null;

        if (target instanceof Player && target.isAlive() && player().isFallFlying()) {
            Vec3 nextEye = player().position().add(player().getDeltaMovement()).add(0.0, player().getEyeHeight(player().getPose()), 0.0);
            Angle rot = Angle.fromVec(nextEye, PredictUtils.predict(target));
            float yawDiff = Math.abs(Mth.wrapDegrees(rot.getYaw() - player().getYRot()));
            return yawDiff <= FIREWORK_TARGET_YAW_LIMIT ? null : 1.5;
        }
        return null;
    }
}