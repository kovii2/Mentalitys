package cr7.mentality.kitty.module.impl.combat;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.player.InventoryUtil;
import cr7.mentality.auxiliary.player.SwapManager;
import cr7.mentality.auxiliary.player.TaskUtil;
import cr7.mentality.auxiliary.render.Render3D;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.EntityAddEvent;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class  TargetPearl extends Module {

    public final SliderSetting range = slider("Target Range", 50.0f, 10.0f, 100.0f, 5.0f);
    public final CheckBox smart = checkbox("Smart", true);
    public final CheckBox renderLanding = checkbox("Render Landing", true);

    private final Set<Integer> processedPearls = new HashSet<>();
    private Vec3 lastPredictedLanding = null;

    private Vec3 pendingTargetLanding = null;
    private int pendingThrowTicks = 0;

    private float savedRealYaw = 0.0f;
    private float savedRealPitch = 0.0f;
    private float savedRealYawO = 0.0f;
    private float savedRealPitchO = 0.0f;

    public TargetPearl() {
        super("TargetPearl", "а", Category.COMBAT);
        sub("Basic");
    }

    @Override
    public void onDisable() {
        processedPearls.clear();
        lastPredictedLanding = null;
        pendingTargetLanding = null;
        pendingThrowTicks = 0;
        SwapManager.INSTANCE.reset();
        RotationHandler.clear();
    }

    @EventTarget
    public void onEntityAdd(EntityAddEvent event) {
        if (!inGame() || player() == null || mc.level == null) return;

        Entity entity = event.getEntity();
        if (entity instanceof ThrownEnderpearl pearl) {
            handlePearlSpawn(pearl);
        }
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE || !inGame() || player() == null) return;

        if (InventoryUtil.desyncCounter > 0.0F) {
            InventoryUtil.desyncCounter -= 1.0F;
        }

        LocalPlayer player = player();

        if (pendingTargetLanding != null) {
            if (pendingThrowTicks > 0) {
                pendingThrowTicks--;
                tryExecutePendingThrow(player);
            } else {
                pendingTargetLanding = null;
            }
        }

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof ThrownEnderpearl pearl && !processedPearls.contains(pearl.getId())) {
                handlePearlSpawn(pearl);
            }
        }

        if (processedPearls.size() > 150) {
            processedPearls.clear();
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

    private void handlePearlSpawn(ThrownEnderpearl pearl) {
        if (processedPearls.contains(pearl.getId())) return;

        LocalPlayer localPlayer = player();
        if (localPlayer == null || mc.gameMode == null) return;

        if (pearl.getOwner() == localPlayer || pearl.distanceTo(localPlayer) < 1.5) {
            processedPearls.add(pearl.getId());
            return;
        }

        Player target = findTargetNear(pearl);
        if (target == null) return;

        processedPearls.add(pearl.getId());

        Vec3 landingPos = predictPearlLanding(pearl);
        if (landingPos == null) return;

        this.lastPredictedLanding = landingPos;
        this.pendingTargetLanding = landingPos;
        this.pendingThrowTicks = 60;

        tryExecutePendingThrow(localPlayer);
    }

    private void tryExecutePendingThrow(LocalPlayer player) {
        if (pendingTargetLanding == null) return;
        if (SwapManager.INSTANCE.waitSwapping || TaskUtil.hasTasks()) return;

        if (!InventoryUtil.hasItems(player,Items.ENDER_PEARL.getDefaultInstance())) {
            pendingTargetLanding = null;
            return;
        }

        if (player.getCooldowns().isOnCooldown(new ItemStack(Items.ENDER_PEARL))) {
            return;
        }

        AngleResult bestAngles = calculateBestTrajectory(player, pendingTargetLanding);
        if (bestAngles == null) {
            return;
        }

        Vec3 targetLandingSnapshot = pendingTargetLanding;
        executeSilentThrow(player, targetLandingSnapshot, bestAngles.yaw, bestAngles.pitch);

        pendingTargetLanding = null;
        pendingThrowTicks = 0;
    }

    private void executeSilentThrow(LocalPlayer player, Vec3 targetLanding, float yaw, float pitch) {
        boolean inHands = player.getMainHandItem().is(Items.ENDER_PEARL) || player.getOffhandItem().is(Items.ENDER_PEARL);
        boolean willDelaySwap = !inHands && (player.isSprinting() || isPlayerMoving(player));

        if (!willDelaySwap) {
            applySilentRotation(player, yaw, pitch);
            InventoryUtil.legitThrow(Items.ENDER_PEARL);
            restoreSilentRotation(player);
        } else {
            int delay = SwapManager.INSTANCE.isGroundMode() ? 2 : 1;
            RotationHandler.setRotation(yaw, pitch, RotationHandler.Priority.HIGHEST);

            TaskUtil.addTask(delay, () -> {
                LocalPlayer p = player();
                if (p == null) return;
                AngleResult recalculated = calculateBestTrajectory(p, targetLanding);
                float finalYaw = recalculated != null ? recalculated.yaw : yaw;
                float finalPitch = recalculated != null ? recalculated.pitch : pitch;
                applySilentRotation(p, finalYaw, finalPitch);
            });

            InventoryUtil.legitThrow(Items.ENDER_PEARL);

            TaskUtil.addTask(delay, () -> {
                LocalPlayer p = player();
                if (p == null) return;
                restoreSilentRotation(p);
            });
        }
    }

    private void applySilentRotation(LocalPlayer player, float yaw, float pitch) {
        RotationHandler.setRotation(yaw, pitch, RotationHandler.Priority.HIGHEST);

        this.savedRealYaw = player.getYRot();
        this.savedRealPitch = player.getXRot();
        this.savedRealYawO = player.yRotO;
        this.savedRealPitchO = player.xRotO;

        player.setYRot(yaw);
        player.setXRot(pitch);

        if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundMovePlayerPacket.Rot(
                    yaw, pitch, player.onGround(), player.horizontalCollision
            ));
        }
    }

    private void restoreSilentRotation(LocalPlayer player) {
        player.setYRot(this.savedRealYaw);
        player.setXRot(this.savedRealPitch);
        player.yRotO = this.savedRealYawO;
        player.xRotO = this.savedRealPitchO;

        RotationHandler.disengage("Fast");
    }

    private boolean isPlayerMoving(LocalPlayer player) {
        return player.input != null && (
                player.input.keyPresses.forward() ||
                        player.input.keyPresses.backward() ||
                        player.input.keyPresses.left() ||
                        player.input.keyPresses.right()
        );
    }



    private Vec3 predictPearlLanding(ThrownEnderpearl pearl) {
        Vec3 pos = pearl.position();
        Vec3 vel = pearl.getDeltaMovement();
        Level level = pearl.level();

        for (int tick = 0; tick < 300; tick++) {
            Vec3 nextPos = pos.add(vel);

            HitResult hit = level.clip(new ClipContext(
                    pos,
                    nextPos,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    pearl
            ));

            if (hit.getType() != HitResult.Type.MISS) {
                return hit.getLocation();
            }

            vel = vel.scale(0.99F).subtract(0.0, 0.03F, 0.0);
            pos = nextPos;
        }

        return null;
    }

    private AngleResult calculateBestTrajectory(LocalPlayer player, Vec3 targetLanding) {
        Vec3 throwOrigin = new Vec3(player.getX(), player.getEyeY() - 0.1, player.getZ());
        Vec3 pVel = player.getDeltaMovement();

        double dx = targetLanding.x - throwOrigin.x;
        double dz = targetLanding.z - throwOrigin.z;
        double hDist = Math.hypot(dx, dz);

        if (hDist < 0.001) return null;

        double ux = dx / hDist;
        double uz = dz / hDist;

        boolean isSmart = smart.getValue();
        List<Entity> obstacles = null;
        if (isSmart && mc.level != null) {
            AABB checkArea = new AABB(throwOrigin, targetLanding).inflate(2.0);
            obstacles = mc.level.getEntities(player, checkArea,
                    e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator());
        }

        AngleResult bestResult = null;
        double minTargetDistSq = Double.MAX_VALUE;
        int lowestTicks = Integer.MAX_VALUE;

        for (float pitch = -50.0f; pitch <= 35.0f; pitch += 0.25f) {
            float radPitch = pitch * 0.017453292F;
            double vh = 1.5 * Math.cos(radPitch);

            double b = ux * pVel.x + uz * pVel.z;
            double pSpeedSq = pVel.x * pVel.x + pVel.z * pVel.z;
            double discriminant = b * b - pSpeedSq + (vh * vh);

            if (discriminant < 0) continue;

            double k = b + Math.sqrt(discriminant);
            double reqVx = k * ux - pVel.x;
            double reqVz = k * uz - pVel.z;

            float yaw = (float) Math.toDegrees(Math.atan2(reqVz, reqVx)) - 90.0F;

            SimResult sim = simulateThrow(throwOrigin, pVel, yaw, pitch, obstacles, isSmart);
            if (!sim.landedOnBlock) continue;
            if (isSmart && sim.hitEntity) continue;

            double distSq = sim.hitPos.distanceToSqr(targetLanding);

            if (distSq < minTargetDistSq - 0.35) {
                minTargetDistSq = distSq;
                lowestTicks = sim.ticks;
                bestResult = new AngleResult(yaw, pitch);
            } else if (Math.abs(distSq - minTargetDistSq) <= 0.35) {
                if (sim.ticks < lowestTicks) {
                    minTargetDistSq = distSq;
                    lowestTicks = sim.ticks;
                    bestResult = new AngleResult(yaw, pitch);
                }
            }
        }

        return (minTargetDistSq <= 16.0) ? bestResult : null;
    }

    private SimResult simulateThrow(Vec3 origin, Vec3 pVel, float yaw, float pitch, List<Entity> obstacles, boolean checkEntities) {
        float rad = 0.017453292F;
        float f = -Mth.sin(yaw * rad) * Mth.cos(pitch * rad);
        float g = -Mth.sin(pitch * rad);
        float h = Mth.cos(yaw * rad) * Mth.cos(pitch * rad);

        Vec3 dir = new Vec3(f, g, h).normalize().scale(1.5F);
        Vec3 vel = dir.add(pVel.x, player().onGround() ? 0.0 : pVel.y, pVel.z);
        Vec3 pos = origin;

        for (int tick = 0; tick < 250; tick++) {
            Vec3 nextPos = pos.add(vel);

            HitResult blockHit = mc.level.clip(new ClipContext(
                    pos,
                    nextPos,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    mc.player
            ));

            Vec3 endStep = (blockHit.getType() != HitResult.Type.MISS) ? blockHit.getLocation() : nextPos;

            if (checkEntities && obstacles != null) {
                for (Entity entity : obstacles) {
                    AABB bb = entity.getBoundingBox().inflate(0.25);
                    Optional<Vec3> entityHit = bb.clip(pos, endStep);
                    if (entityHit.isPresent()) {
                        return new SimResult(entityHit.get(), tick, true, false);
                    }
                }
            }

            if (blockHit.getType() != HitResult.Type.MISS) {
                return new SimResult(blockHit.getLocation(), tick, false, true);
            }

            vel = vel.scale(0.99F).subtract(0.0, 0.03F, 0.0);
            pos = nextPos;
        }

        return new SimResult(pos, 250, false, false);
    }

    private record AngleResult(float yaw, float pitch) {}
    private record SimResult(Vec3 hitPos, int ticks, boolean hitEntity, boolean landedOnBlock) {}

    private Player findTargetNear(ThrownEnderpearl pearl) {
        if (pearl.getOwner() instanceof Player owner && owner != mc.player) {
            if (mc.player.distanceTo(owner) <= range.getValue()) {
                return owner;
            }
        }

        Vec3 pos = pearl.position();
        Vec3 prevPos = pos.subtract(pearl.getDeltaMovement());

        Player best = null;
        double bestDist = 4.8;

        for (Player p : mc.level.players()) {
            if (p == mc.player || !p.isAlive() || p.isSpectator()) continue;
            if (mc.player.distanceTo(p) > range.getValue()) continue;

            double dist = Math.min(p.getEyePosition().distanceTo(pos), p.getEyePosition().distanceTo(prevPos));
            if (dist < bestDist) {
                bestDist = dist;
                best = p;
            }
        }
        return best;
    }

    @EventTarget
    public void onRender3D(LevelRenderEvent event) {
        if (!renderLanding.getValue() || lastPredictedLanding == null) return;

        BlockPos pos = BlockPos.containing(lastPredictedLanding);
        int accent = Theme.getAccentColor();
        Color fillCol = new Color(ColorUtil.red(accent), ColorUtil.green(accent), ColorUtil.blue(accent), 60);
        Color outCol = new Color(ColorUtil.red(accent), ColorUtil.green(accent), ColorUtil.blue(accent), 255);

        Render3D.drawBox(pos, fillCol, outCol, true, true);
    }
}