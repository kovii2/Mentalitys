package cr7.mentality.kitty.module.impl.combat;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.auxiliary.render.Render3D;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.enjoy.event.list.RotationUpdateEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class WebTrap extends Module {
    public final ModeSetting mode = mode("Rotate", "Packet", "Silent", "Packet");
    public final ModeSetting fillMode = mode("Fill", "All hitbox", "Only feet", "All hitbox");
    public final SliderSetting range = slider("Range", 4.5f, 1.0f, 6.0f, 0.5f);
    public final SliderSetting delay = slider("Delay", 1.0f, 0.0f, 10.0f, 1.0f);

    public final CheckBox predict = checkbox("Predict", true);
    public final SliderSetting predictTicks = slider("Tick predict", 2.0f, 0.0f, 6.0f, 0.5f).visible(predict::getValue);

    private final HeaderSetting renderHeader = header("Display");
    public final CheckBox render = checkbox("Render", true);
    public final ModeSetting renderType = mode("Mode", "Tile", "Tile", "Cube").visible(render::getValue);

    private final List<BlockPos> targetPositions = new ArrayList<>();
    private int prevSlot = -1;
    private boolean needsSwapBack = false;
    private boolean wasRotating = false;
    private int delayTimer = 0;
    private float renderFade = 0.0f;

    public WebTrap() {
        super("WebTrap", "Застраивает  паутиной ", Category.COMBAT);
        sub("Rage");
    }

    @Override
    protected void onDisable() {
        if (needsSwapBack && prevSlot != -1 && player() != null) {
            player().getInventory().setSelectedSlot(prevSlot);
            if (mc.getConnection() != null) {
                mc.getConnection().send(new ServerboundSetCarriedItemPacket(prevSlot));
            }
        }

        if (wasRotating || RotationHandler.isActive()) {
            RotationHandler.disengage("Instant");
        }

        delayTimer = 0;
        prevSlot = -1;
        needsSwapBack = false;
        wasRotating = false;
        targetPositions.clear();
        renderFade = 0.0f;
    }

    @EventTarget
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (!inGame() || player() == null || mc.level == null) return;

        LocalPlayer player = player();

        if (needsSwapBack && mode.is("Silent")) {
            if (prevSlot != -1) {
                player.getInventory().setSelectedSlot(prevSlot);
                if (mc.getConnection() != null) {
                    mc.getConnection().send(new ServerboundSetCarriedItemPacket(prevSlot));
                }
            }
            needsSwapBack = false;
            prevSlot = -1;

            if (wasRotating) {
                wasRotating = false;
                RotationHandler.disengage("None");
            }
        }

        if (delayTimer > 0) {
            delayTimer--;
            renderFade = Math.max(0.0f, renderFade - 0.08f);
            return;
        }

        Player target = findTarget();
        if (target == null) {
            targetPositions.clear();
            renderFade = Math.max(0.0f, renderFade - 0.15f);
            if (wasRotating) {
                wasRotating = false;
                RotationHandler.disengage("None");
            }
            return;
        }

        int webSlot = findWebHotbarSlot(player);
        if (webSlot == -1) {
            targetPositions.clear();
            renderFade = Math.max(0.0f, renderFade - 0.15f);
            return;
        }

        Vec3 targetPos = getTargetPlacementPos(target);

        boolean placed;
        if (fillMode.is("Only feet")) {
            placed = placeAtFeet(targetPos, webSlot);
        } else {
            placed = placeFullHeight(target, targetPos, webSlot);
        }

        if (placed) {
            renderFade = 1.0f;
            delayTimer = delay.getValue().intValue();
        } else {
            renderFade = Math.max(0.0f, renderFade - 0.1f);
            if (wasRotating) {
                wasRotating = false;
                RotationHandler.disengage("None");
            }
        }
    }


    private Player findTarget() {
        if (mc.player == null || mc.level == null) return null;

        return mc.level.players().stream()
                .filter(p -> p != mc.player && p.isAlive() && !p.isSpectator() && !p.isCreative())
                .filter(p -> mc.player.distanceTo(p) <= range.getValue())
                .min(Comparator.comparingDouble(p -> mc.player.distanceTo(p)))
                .orElse(null);
    }

    private int findWebHotbarSlot(LocalPlayer player) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(Items.COBWEB)) {
                return slot;
            }
        }
        return -1;
    }

    private Vec3 getTargetPlacementPos(Player target) {
        if (!predict.getValue() || predictTicks.getValue() <= 0.0f) {
            return target.position();
        }
        Vec3 motion = target.getDeltaMovement();
        return target.position().add(motion.scale(predictTicks.getValue()));
    }

    private boolean placeAtFeet(Vec3 targetPos, int webSlot) {
        targetPositions.clear();
        BlockPos feetPos = BlockPos.containing(targetPos.x, targetPos.y + 0.1, targetPos.z);
        BlockState state = mc.level.getBlockState(feetPos);

        if (state.isAir() || state.canBeReplaced()) {
            targetPositions.add(feetPos);
            return tryPlace(feetPos, webSlot);
        }
        return false;
    }

    private boolean placeFullHeight(Player target, Vec3 predictedPos, int webSlot) {
        targetPositions.clear();
        List<BlockPos> blocksToPlace = new ArrayList<>();

        AABB box = target.getBoundingBox().move(predictedPos.subtract(target.position()));
        int minX = Mth.floor(box.minX);
        int minY = Mth.floor(box.minY);
        int minZ = Mth.floor(box.minZ);
        int maxX = Mth.floor(box.maxX - 0.001D);
        int maxY = Mth.floor(box.maxY - 0.001D);
        int maxZ = Mth.floor(box.maxZ - 0.001D);

        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = mc.level.getBlockState(pos);
                    if (state.isAir() || state.canBeReplaced()) {
                        blocksToPlace.add(pos);
                    }
                }
            }
        }

        if (blocksToPlace.isEmpty()) {
            BlockPos feet = BlockPos.containing(predictedPos.x, predictedPos.y + 0.1, predictedPos.z);
            BlockPos head = feet.above();
            BlockState fs = mc.level.getBlockState(feet);
            BlockState hs = mc.level.getBlockState(head);
            if (fs.isAir() || fs.canBeReplaced()) blocksToPlace.add(feet);
            if (hs.isAir() || hs.canBeReplaced()) blocksToPlace.add(head);
        }

        targetPositions.addAll(blocksToPlace);
        blocksToPlace.sort(Comparator.comparingInt(BlockPos::getY));

        for (BlockPos pos : blocksToPlace) {
            if (tryPlace(pos, webSlot)) {
                return true;
            }
        }

        return false;
    }

    private boolean tryPlace(BlockPos pos, int webSlot) {
        BlockState currentState = mc.level.getBlockState(pos);
        if (!currentState.isAir() && !currentState.canBeReplaced()) return false;

        Direction supportDir = null;
        BlockPos supportPos = null;
        Vec3 hitVec = null;
        double bestDist = Double.MAX_VALUE;
        Vec3 eyePos = player().getEyePosition();

        for (Direction dir : Direction.values()) {
            BlockPos neighbor = pos.relative(dir);
            BlockState neighborState = mc.level.getBlockState(neighbor);

            if (neighborState.isAir() || neighborState.canBeReplaced() || !neighborState.getFluidState().isEmpty()) {
                continue;
            }

            Direction face = dir.getOpposite();
            Vec3 testHitVec = Vec3.atCenterOf(neighbor).add(
                    face.getStepX() * 0.5D,
                    face.getStepY() * 0.5D,
                    face.getStepZ() * 0.5D
            );

            double dist = eyePos.distanceTo(testHitVec);
            if (dist <= range.getValue() && dist < bestDist) {
                bestDist = dist;
                supportDir = face;
                supportPos = neighbor;
                hitVec = testHitVec;
            }
        }

        if (supportPos == null || supportDir == null || hitVec == null) return false;

        BlockHitResult hitResult = new BlockHitResult(hitVec, supportDir, supportPos, false);

        double diffX = hitVec.x - eyePos.x;
        double diffY = hitVec.y - eyePos.y;
        double diffZ = hitVec.z - eyePos.z;
        double dist = Math.hypot(diffX, diffZ);

        float yaw = (float) Math.toDegrees(Math.atan2(diffZ, diffX)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(diffY, dist));

        if (mode.is("Packet")) {
            placePacket(webSlot, hitResult, yaw, pitch);
        } else {
            placeSilent(webSlot, hitResult, yaw, pitch);
        }

        return true;
    }

    private void placePacket(int webSlot, BlockHitResult hitResult, float yaw, float pitch) {
        LocalPlayer player = player();
        if (player == null || mc.gameMode == null || mc.getConnection() == null) return;

        RotationHandler.setRotation(yaw, pitch);
        wasRotating = true;

        int originalSlot = player.getInventory().getSelectedSlot();

        if (originalSlot != webSlot) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(webSlot));
            player.getInventory().setSelectedSlot(webSlot);
        }

        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);
        player.swing(InteractionHand.MAIN_HAND);

        if (originalSlot != webSlot) {
            player.getInventory().setSelectedSlot(originalSlot);
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(originalSlot));
        }
    }

    private void placeSilent(int webSlot, BlockHitResult hitResult, float yaw, float pitch) {
        LocalPlayer player = player();
        if (player == null || mc.gameMode == null || mc.getConnection() == null) return;

        RotationHandler.setRotation(yaw, pitch);
        wasRotating = true;

        int currentSlot = player.getInventory().getSelectedSlot();
        if (currentSlot != webSlot) {
            if (!needsSwapBack) {
                prevSlot = currentSlot;
            }
            player.getInventory().setSelectedSlot(webSlot);
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(webSlot));
            needsSwapBack = true;
        }

        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);
        player.swing(InteractionHand.MAIN_HAND);
    }

    @EventTarget
    public void onRender3D(LevelRenderEvent event) {
        if (!render.getValue() || targetPositions.isEmpty() || renderFade <= 0.01F) return;

        Color fillCol =new Color(255, 255, 255, 244);

        for (BlockPos pos : targetPositions) {
            if (renderType.is("Tile")) {
                Render3D.drawSmoothBox(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5, 0.95F, renderFade * 0.75F, fillCol, true);
            } else {
                Render3D.drawSmoothBox(pos, 1.0F, renderFade, fillCol, true);
            }
        }
    }
}