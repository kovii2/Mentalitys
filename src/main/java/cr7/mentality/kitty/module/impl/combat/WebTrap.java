package cr7.mentality.kitty.module.impl.combat;

import cr7.mentality.auxiliary.client.clients.Targets;
import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.auxiliary.render.Render3D;
import cr7.mentality.cc.Angle;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.cc.utils.RayTraceUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.combat.crystalaura.RotationData;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class WebTrap extends Module {
    public final ModeSetting fillMode = mode("Fill", "All hitbox", "Only feet", "All hitbox");
    public final SliderSetting range = slider("Range", 4.5f, 1.0f, 6.0f, 0.1f);
    public final SliderSetting delay = slider("Delay", 1.0f, 0.0f, 10.0f, 1.0f);

    public final CheckBox predict = checkbox("Predict", true);
    public final SliderSetting predictTicks = slider("Tick predict", 2.0f, 0.0f, 5.0f, 0.5f).visible(predict::getValue);

    public final CheckBox restoreSlot = checkbox("Restore Slot", true);

    private final HeaderSetting renderHeader = header("Display");
    public final CheckBox render = checkbox("Render", true);
    public final ModeSetting renderType = mode("Mode", "Tile", "Tile", "Cube").visible(render::getValue);

    private record PlaceCandidate(BlockPos placePos, BlockPos neighbor, Direction face, Vec3 hitVec, RotationData rot) {}

    private final List<BlockPos> targetPositions = new ArrayList<>();
    private PlaceCandidate currentCandidate = null;
    private int delayTimer = 0;
    private int originalSlot = -1;
    private float renderFade = 0.0f;

    public WebTrap() {
        super("WebTrap", "Застраивает цель паутиной", Category.COMBAT);
        sub("Rage");
    }

    @Override
    protected void onDisable() {
        if (this.originalSlot != -1 && mc.player != null) {
            mc.player.getInventory().setSelectedSlot(this.originalSlot);
        }

        RotationHandler.disengage("sharp", RotationHandler.OWNER_CRYSTAL);
        this.delayTimer = 0;
        this.originalSlot = -1;
        this.currentCandidate = null;
        this.targetPositions.clear();
        this.renderFade = 0.0f;
        Targets.reset();
    }

    @EventTarget
    public void onPlayerTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE || !inGame() || mc.player == null || mc.level == null) return;

        LocalPlayer player = mc.player;

        if (this.delayTimer > 0) {
            this.delayTimer--;
            this.renderFade = Math.max(0.0f, this.renderFade - 0.08f);
            return;
        }

        Player target = Targets.findCrystalTarget(this.range.getValue());
        if (target == null) {
            restoreSlotIfNeeded();
            this.targetPositions.clear();
            this.currentCandidate = null;
            this.renderFade = Math.max(0.0f, this.renderFade - 0.15f);
            RotationHandler.disengage("sharp", RotationHandler.OWNER_CRYSTAL);
            return;
        }

        int webSlot = findWebSlot();
        if (webSlot == -1) {
            restoreSlotIfNeeded();
            this.targetPositions.clear();
            this.currentCandidate = null;
            this.renderFade = Math.max(0.0f, this.renderFade - 0.15f);
            RotationHandler.disengage("sharp", RotationHandler.OWNER_CRYSTAL);
            return;
        }

        this.currentCandidate = findBestCandidate(target);

        if (this.currentCandidate == null) {
            restoreSlotIfNeeded();
            this.renderFade = Math.max(0.0f, this.renderFade - 0.08f);
            RotationHandler.disengage("sharp", RotationHandler.OWNER_CRYSTAL);
            return;
        }

        this.renderFade = 1.0f;

        RotationData rot = this.currentCandidate.rot();
        RotationHandler.setRotation(new Angle(rot.getYaw(), rot.getPitch()), RotationHandler.Priority.HIGHEST, RotationHandler.OWNER_CRYSTAL);

        float curYaw = RotationHandler.getServerYaw();
        float curPitch = RotationHandler.getServerPitch();

        float yawDiff = Math.abs(Mth.wrapDegrees(curYaw - rot.getYaw()));
        float pitchDiff = Math.abs(curPitch - rot.getPitch());

        if (yawDiff > 12.0f || pitchDiff > 12.0f) {
            return;
        }

        executePlacement(this.currentCandidate, webSlot);
    }

    private void restoreSlotIfNeeded() {
        if (this.restoreSlot.get() && this.originalSlot != -1 && mc.player != null) {
            if (mc.player.getInventory().getSelectedSlot() != this.originalSlot) {
                mc.player.getInventory().setSelectedSlot(this.originalSlot);
            }
            this.originalSlot = -1;
        }
    }

    private void executePlacement(PlaceCandidate cand, int webSlot) {
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null) return;

        int currentSlot = player.getInventory().getSelectedSlot();
        if (currentSlot != webSlot) {
            if (this.originalSlot == -1) {
                this.originalSlot = currentSlot;
            }
            player.getInventory().setSelectedSlot(webSlot);
        }

        BlockHitResult hitResult = new BlockHitResult(cand.hitVec(), cand.face(), cand.neighbor(), false);

        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);
        NetworkUtils.sendSilentPacket(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));

        this.delayTimer = this.delay.getValue().intValue();
        this.currentCandidate = null;
    }

    private PlaceCandidate findBestCandidate(Player target) {
        Vec3 simPos = target.position();
        if (this.predict.getValue() && this.predictTicks.getValue() > 0.0f) {
            simPos = simPos.add(target.getDeltaMovement().scale(this.predictTicks.getValue()));
        }

        List<BlockPos> desiredPositions = new ArrayList<>();
        int feetY = Mth.floor(simPos.y + 0.05);

        this.targetPositions.clear();

        if (this.fillMode.is("Only feet")) {
            BlockPos feet = new BlockPos(Mth.floor(simPos.x), feetY, Mth.floor(simPos.z));
            desiredPositions.add(feet);
            this.targetPositions.add(feet);
        } else {
            AABB box = target.getBoundingBox().move(simPos.subtract(target.position()));
            int minX = Mth.floor(box.minX);
            int minZ = Mth.floor(box.minZ);
            int maxX = Mth.floor(box.maxX - 0.001);
            int maxZ = Mth.floor(box.maxZ - 0.001);

            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos p = new BlockPos(x, feetY, z);
                    desiredPositions.add(p);
                    this.targetPositions.add(p);
                }
            }
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos p = new BlockPos(x, feetY + 1, z);
                    desiredPositions.add(p);
                    this.targetPositions.add(p);
                }
            }
        }

        Vec3 eye = mc.player.getEyePosition();
        double maxDistSq = this.range.getValue() * this.range.getValue();

        for (BlockPos pos : desiredPositions) {
            BlockState state = mc.level.getBlockState(pos);
            if (state.is(Blocks.COBWEB)) continue;
            if (!state.isAir() && !state.canBeReplaced()) continue;
            if (!state.getFluidState().isEmpty()) continue;
            PlaceCandidate candidate = getStrictPlaceCandidate(pos, eye, maxDistSq);
            if (candidate != null) {
                return candidate;
            }
        }

        return null;
    }


    private PlaceCandidate getStrictPlaceCandidate(BlockPos placePos, Vec3 eye, double maxDistSq) {
        PlaceCandidate best = null;
        double minD = Double.MAX_VALUE;

        for (Direction dir : Direction.values()) {
            BlockPos neighbor = placePos.relative(dir);
            BlockState neighborState = mc.level.getBlockState(neighbor);

            if (neighborState.isAir() || neighborState.canBeReplaced() || !neighborState.getFluidState().isEmpty()) {
                continue;
            }

            Direction face = dir.getOpposite();
            boolean canSupport = neighborState.is(Blocks.COBWEB) || neighborState.isFaceSturdy(mc.level, neighbor, face);
            if (!canSupport) continue;

            Vec3 hitVec = getJitteredHitVec(neighbor, face);
            double distSq = eye.distanceToSqr(hitVec);
            if (distSq > maxDistSq) continue;
            Vec3 toEye = eye.subtract(hitVec);
            double dot = toEye.x * face.getStepX() + toEye.y * face.getStepY() + toEye.z * face.getStepZ();
            if (dot <= 0.0) continue;

            if (!RayTraceUtils.canSeeHitVec(hitVec, neighbor)) continue;

            if (distSq < minD) {
                minD = distSq;
                RotationData rot = new RotationData(hitVec, eye);
                best = new PlaceCandidate(placePos, neighbor, face, hitVec, rot);
            }
        }

        return best;
    }

    private Vec3 getJitteredHitVec(BlockPos pos, Direction face) {
        double r1 = ThreadLocalRandom.current().nextDouble(0.25, 0.75);
        double r2 = ThreadLocalRandom.current().nextDouble(0.25, 0.75);

        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();

        switch (face) {
            case DOWN -> {
                x += r1;
                z += r2;
            }
            case UP -> {
                x += r1;
                y += 1.0;
                z += r2;
            }
            case NORTH -> {
                x += r1;
                y += r2;
            }
            case SOUTH -> {
                x += r1;
                y += r2;
                z += 1.0;
            }
            case WEST -> {
                y += r1;
                z += r2;
            }
            case EAST -> {
                x += 1.0;
                y += r1;
                z += r2;
            }
        }
        return new Vec3(x, y, z);
    }


    private int findWebSlot() {
        if (mc.player == null) return -1;
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getItem(i).is(Items.COBWEB)) {
                return i;
            }
        }
        return -1;
    }

    @EventTarget
    public void onRender3D(LevelRenderEvent event) {
        if (!this.render.getValue() || this.targetPositions.isEmpty() || this.renderFade <= 0.01F) return;

        Color fillCol = new Color(255, 255, 255, 200);

        for (BlockPos pos : this.targetPositions) {
            if (this.renderType.is("Tile")) {
                Render3D.drawSmoothBox(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5, 0.95F, this.renderFade * 0.75F, fillCol, true);
            } else {
                Render3D.drawSmoothBox(pos, 1.0F, this.renderFade, fillCol, true);
            }
        }
    }
}