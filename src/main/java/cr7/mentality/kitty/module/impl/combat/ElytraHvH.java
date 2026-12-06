package cr7.mentality.kitty.module.impl.combat;

import com.holdmylua.source.scripting.script_wrappers.I;
import cr7.mentality.auxiliary.client.clients.Targets;
import cr7.mentality.auxiliary.player.InventoryUtil;
import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.auxiliary.player.SwapManager;
import cr7.mentality.auxiliary.player.TaskUtil;
import cr7.mentality.cc.Angle;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.cc.utils.PredictUtils;
import cr7.mentality.cc.utils.RayTraceUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import lombok.Getter;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

@Getter
public class ElytraHvH extends Module {
    public static ElytraHvH INSTANCE;

    private final SliderSetting searchRange = slider("Search Range", 60.0f, 15.0f, 120.0f, 1.0f);
    private final MultiModeSetting targets = multiMode("Targets", "Players", "Mobs");
    private final CheckBox throughWalls = checkbox("Through Walls", false);

    private final SliderSetting attackRange = slider("Attack Range", 3.5f, 1.5f, 6.0f, 0.1f);

    private final HeaderSetting predictHeader = header("Predict");
    private final CheckBox elytraPredict = checkbox("Elytra Predict", true);

    private final HeaderSetting flightHeader = header("Flight & Firework");
    private final CheckBox autoTakeoff = checkbox("Auto Takeoff", true);
    private final CheckBox autoFirework = checkbox("Auto Firework", true);
    private final CheckBox smartFirework = checkbox("Smart", true).visible(autoFirework::getValue);
    private final SliderSetting fireworkDelay = slider("Firework Delay", 30.0f, 10.0f, 100.0f, 5.0f)
            .visible(() -> autoFirework.getValue() && !smartFirework.getValue());

    private final HeaderSetting defensiveHeader = header("Defensive");
    private final CheckBox defensive = checkbox("Defensive", true);
    private final ModeSetting defensiveTarget = mode("Defensive Target", "All", "All", "Not Flying").visible(defensive::getValue);
    private final ModeSetting escapeMode = mode("Escape Mode", "Up", "Up", "Away", "Side", "Random").visible(defensive::getValue);
    private final SliderSetting disengageTicks = slider("Disengage Ticks", 14.0f, 5.0f, 35.0f, 1.0f).visible(defensive::getValue);
    private final CheckBox escapeFirework = checkbox("Escape Firework", true).visible(defensive::getValue);

    private final HeaderSetting autoStopHeader = header("Auto Stop");
    private final CheckBox autoStop = checkbox("Auto Stop", true);
    private final ModeSetting autoStopTarget = mode("Stop Target", "Not Flying", "All", "Not Flying").visible(autoStop::getValue);

    private enum State {
        APPROACH,
        DISENGAGE
    }

    private State state = State.APPROACH;
    private LivingEntity target = null;
    private Vec3 predictedPos = null;

    private int escapeTimer = 0;
    private int fireworkCooldown = 0;
    private int airTicks = 0;
    private int jumpSequence = 0;
    private boolean sentFlyPacket = false;
    private boolean isStopped = false;

    private double prevSpeed = 0.0;
    private float randomEscapeYaw = 0.0f;
    private float randomEscapePitch = -50.0f;

    public ElytraHvH() {
        super("ElytraHvH", "Писец", Category.MOVEMENT);
        sub("Rage");
        INSTANCE = this;
    }

    public boolean isPredictEnabled() {
        return elytraPredict.getValue() || (ElytraTarget.INSTANCE != null && ElytraTarget.INSTANCE.isEnabled());
    }

    @Override
    public void onDisable() {
        if (inGame() && player() != null) {
            resetGravity(player());
        }
        target = null;
        predictedPos = null;
        state = State.APPROACH;
        escapeTimer = 0;
        fireworkCooldown = 0;
        airTicks = 0;
        jumpSequence = 0;
        sentFlyPacket = false;
        prevSpeed = 0.0;
        SwapManager.INSTANCE.reset();
        RotationHandler.disengage("fast");
        Targets.reset();
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (!inGame() || player() == null || mc.gameMode == null) return;
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;

        if (InventoryUtil.desyncCounter > 0.0F) {
            InventoryUtil.desyncCounter -= 1.0F;
        }

        LocalPlayer player = player();
        if (fireworkCooldown > 0) fireworkCooldown--;

        if (player.onGround()) {
            airTicks = 0;
            sentFlyPacket = false;
        } else {
            airTicks++;
        }

        target = Targets.findTarget(searchRange.getValue(),targets);

        if (target != null && !throughWalls.getValue()) {
            boolean canSee = RayTraceUtils.canSeePoint(player.getEyePosition(), target.getEyePosition())
                    || RayTraceUtils.canSeePoint(player.getEyePosition(), target.position().add(0, target.getBbHeight() * 0.5, 0));
            if (!canSee) {
                target = null;
            }
        }

        if (target == null || !target.isAlive()) {
            resetGravity(player);
            state = State.APPROACH;
            escapeTimer = 0;
            jumpSequence = 0;
            RotationHandler.disengage("fast");
            return;
        }

        if (!isWearingElytra(player)) {
            resetGravity(player);
            return;
        }

        if (autoTakeoff.getValue() && !player.isFallFlying()) {
            resetGravity(player);
            handleTakeoff(player);
            return;
        }

        if (state == State.APPROACH && player.isFallFlying()) {
            handleAutoStop(player);
            handleAutoFirework(player);
        } else {
            resetGravity(player);
        }

        switch (state) {
            case APPROACH -> {
                if (isPredictEnabled() && target.isFallFlying()) {
                    predictedPos = PredictUtils.predict(target);
                } else {
                    predictedPos = target.getEyePosition();
                }

                RotationHandler.lookAt(predictedPos);

                double boxDistance = getDistanceToBox(player.getEyePosition(), target.getBoundingBox());
                boolean isIntersecting = player.getBoundingBox().intersects(target.getBoundingBox());

                if (boxDistance <= attackRange.getValue() || isIntersecting) {
                    if (canAttack(player)) {
                        executeAttack(player);

                        boolean shouldDefend = defensive.getValue() && (defensiveTarget.is("All") || !target.isFallFlying());

                        if (shouldDefend) {
                            resetGravity(player);
                            state = State.DISENGAGE;
                            escapeTimer = disengageTicks.getValue().intValue();

                            setupRandomEscape(player);

                            if (escapeFirework.getValue() &&InventoryUtil.hasItems(player,Items.FIREWORK_ROCKET.getDefaultInstance())) {
                                useFirework(player);
                                fireworkCooldown = 15;
                            }
                        }
                    }
                }
            }

            case DISENGAGE -> {
                escapeTimer--;
                applyDefensiveRotations(player);

                if (escapeTimer <= 0) {
                    state = State.APPROACH;
                }
            }
        }
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (player() == null) return;

        if (!InventoryUtil.savedItems.isEmpty() && InventoryUtil.desyncCounter > 0.0F) {
            if (event.getPacket() instanceof ClientboundContainerSetContentPacket packet) {
                if (packet.containerId() == 0) {
                    event.cancel();
                }
            }
            if (event.getPacket() instanceof ClientboundContainerSetSlotPacket packet) {
                if (packet.getContainerId() == 0) {
                    event.cancel();
                }
            }
        }
    }

    private void handleAutoStop(LocalPlayer player) {
        if (!autoStop.getValue() || target == null || !player.isFallFlying()) {
            resetGravity(player);
            return;
        }

        boolean targetMatches = autoStopTarget.is("All") || !target.isFallFlying();
        double distance = player.getEyePosition().distanceTo(target.getBoundingBox().getCenter());

        if (targetMatches && distance <= 2.0) {
            player.setDeltaMovement(Vec3.ZERO);
            player.setNoGravity(true);
            isStopped = true;
        } else {
            resetGravity(player);
        }
    }

    private void resetGravity(LocalPlayer player) {
        if (isStopped) {
            player.setNoGravity(false);
            isStopped = false;
        }
    }

    private void handleAutoFirework(LocalPlayer player) {
        if (isStopped || !autoFirework.getValue() || !InventoryUtil.hasItems(player,Items.FIREWORK_ROCKET.getDefaultInstance()) || fireworkCooldown > 0) return;

        double currentSpeed = player.getDeltaMovement().length();

        if (smartFirework.getValue()) {
            boolean isSlowingDown = currentSpeed < prevSpeed && currentSpeed < 1.05;
            boolean isTooSlow = currentSpeed < 0.75;

            if ((isSlowingDown || isTooSlow) && fireworkCooldown <= 0) {
                useFirework(player);
                fireworkCooldown = 18;
            }
        } else {
            if (fireworkCooldown <= 0) {
                useFirework(player);
                fireworkCooldown = fireworkDelay.getValue().intValue();
            }
        }

        prevSpeed = currentSpeed;
    }

    private void handleTakeoff(LocalPlayer player) {
        if (player.onGround()) {
            jumpSequence = 1;
        } else {
            if (airTicks == 1) {
                jumpSequence = 2;
            } else if (airTicks >= 2 && !sentFlyPacket) {
                jumpSequence = 3;
                deployElytra(player);

                if (autoFirework.getValue() && InventoryUtil.hasItems(player,Items.FIREWORK_ROCKET.getDefaultInstance())) {
                    useFirework(player);
                    fireworkCooldown = 18;
                }
            }
        }
    }

    @EventTarget
    public void onInput(PlayerInputEvent event) {
        if (!inGame() || player() == null) return;

        Input in = event.getKeyPresses();

        boolean jumpKey = in.jump();
        if (jumpSequence == 1 || jumpSequence == 3) {
            jumpKey = true;
        } else if (jumpSequence == 2) {
            jumpKey = false;
        }

        if (player().isFallFlying()) {
            Vec2 currentMove = event.getMoveVector();
            event.setMoveVector(new Vec2(currentMove.x, 1.0f));

            event.setKeyPresses(new Input(
                    true,
                    false,
                    in.left(),
                    in.right(),
                    jumpKey,
                    in.shift(),
                    in.sprint()
            ));
        } else {
            event.setKeyPresses(new Input(
                    in.forward(),
                    in.backward(),
                    in.left(),
                    in.right(),
                    jumpKey,
                    in.shift(),
                    in.sprint()
            ));
        }


    }

    private void deployElytra(LocalPlayer player) {
        if (!sentFlyPacket && isWearingElytra(player)) {
            player.startFallFlying();
            if (mc.getConnection() != null) {
                mc.getConnection().send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            }
            sentFlyPacket = true;
            jumpSequence = 0;
        }
    }

    private void applyDefensiveRotations(LocalPlayer player) {
        float targetYaw = player.getYRot();
        float targetPitch = -25.0f;

        switch (escapeMode.getValue()) {
            case "Up" -> {
                targetYaw = player.getYRot();
                targetPitch = -28.0f;
            }
            case "Away" -> {
                if (target != null) {
                    targetYaw = Angle.fromVec(target.position(), player.position()).getYaw();
                }
                targetPitch = -18.0f;
            }
            case "Side" -> {
                if (target != null) {
                    targetYaw = Angle.fromVec(player.position(), target.position()).getYaw() + 90.0f;
                }
                targetPitch = -20.0f;
            }
            case "Random" -> {
                targetYaw = randomEscapeYaw;
                targetPitch = randomEscapePitch;
            }
        }

        targetPitch = Math.max(-30.0f, Math.min(targetPitch, -12.0f));

        RotationHandler.setRotation(new Angle(targetYaw, targetPitch));
    }

    private void setupRandomEscape(LocalPlayer player) {
        float currentYaw = player.getYRot();
        float yawOffset = (float) ThreadLocalRandom.current().nextDouble(-110.0, 110.0);
        this.randomEscapeYaw = currentYaw + yawOffset;
        this.randomEscapePitch = (float) ThreadLocalRandom.current().nextDouble(-28.0, -16.0);
    }

    private boolean canAttack(LocalPlayer player) {
        ItemStack mainHand = player.getMainHandItem();
        if (!mainHand.isEmpty() && player.getCooldowns().isOnCooldown(mainHand)) {
            return false;
        }
        return player.getAttackStrengthScale(0.5f) >= 0.92f;
    }

    private void executeAttack(LocalPlayer player) {
        if (mc.gameMode == null || target == null) return;
        mc.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        player.resetAttackStrengthTicker();
    }



    private double getDistanceToBox(Vec3 eyes, AABB box) {
        double clampedX = Math.max(box.minX, Math.min(eyes.x, box.maxX));
        double clampedY = Math.max(box.minY, Math.min(eyes.y, box.maxY));
        double clampedZ = Math.max(box.minZ, Math.min(eyes.z, box.maxZ));

        return eyes.distanceTo(new Vec3(clampedX, clampedY, clampedZ));
    }

    private boolean isWearingElytra(LocalPlayer player) {
        return player != null && player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
    }



    private void useFirework(LocalPlayer player) {
        if (SwapManager.INSTANCE.waitSwapping || TaskUtil.hasTasks()) return;
        InventoryUtil.legitThrow(Items.FIREWORK_ROCKET);
    }
}