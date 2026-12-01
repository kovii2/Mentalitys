package cr7.mentality.kitty.module.impl.combat;

import com.mojang.datafixers.util.Pair;
import cr7.mentality.auxiliary.client.clients.Targets;
import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.auxiliary.player.PlayerUtil;
import cr7.mentality.auxiliary.render.Render3D;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.cc.utils.RayTraceUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.*;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.combat.crystalaura.*;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CrystalAura extends Module {
    public static CrystalAura INSTANCE;

    private final HeaderSetting mainHeader = header("Настройки таргета");
    public final SliderSetting targetRange = slider("Дистанция", 8.0f, 3.0f, 12.0f, 0.5f);
    public final SliderSetting placeRange = slider("Дистанция установки", 4.5f, 1.0f, 6.0f, 0.1f);
    public final SliderSetting wallRange = slider("Сквозь стены", 3.1f, 1.0f, 5, 0.1f);
    public final SliderSetting minDamage = slider("Мин. урон", 9.0f, 1.0f, 36.0f, 0.5f);
    public final SliderSetting maxSelfDamage = slider("Макс. урон себе", 10.0f, 0.0f, 36.0f, 0.5f);

    private final HeaderSetting logicHeader = header("Логика боя");
    public final CheckBox useAnchors = checkbox("Якори", false);
    public final CheckBox autoKrot = checkbox("Копать (", true);
    public final CheckBox restoreSlot = checkbox("Возвращать слот", true);

    public PlaceData placeData;
    public PlaceData prevData;
    public RotationData rotation;
    public boolean startedMining = false;
    private BlockPos currentMiningPos = null;
    private Direction currentMiningFace = Direction.UP;
    private int miningToolSlot = -1;
    private BlockPos pendingObsidianPos = null;
    private int obsidianCooldown = 0;
    public PlayerUtil playerUtil;

    private static BlockPos renderBasePos = null;
    private static BlockPos renderCrystalPos = null;
    private static Color renderColor = new Color(185, 75, 255);
    private static int renderTimer = 0;

    public record PlaceInfo(BlockPos neighbor, Direction face, Vec3 hitVec, RotationData rotation) {}

    private record BreakCandidate(BlockPos blockToMine, int cost, double damage, Direction face, RotationData rot) {}

    public CrystalAura() {
        super("CrystalAura", "Бебе", Category.COMBAT);
        sub("Basic");
        INSTANCE = this;
    }

    @Override
    protected void onDisable() {
        resetMining();
        this.placeData = null;
        this.prevData = null;
        this.rotation = null;
        this.pendingObsidianPos = null;
        this.obsidianCooldown = 0;
        renderBasePos = null;
        renderCrystalPos = null;
        RotationHandler.disengage("sharp");
    }

    private void resetMining() {
        if (this.startedMining && this.currentMiningPos != null && mc.level != null) {
            NetworkUtils.sendSilentPacket(new ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,
                    this.currentMiningPos,
                    this.currentMiningFace != null ? this.currentMiningFace : Direction.DOWN
            ));
            mc.gameMode.stopDestroyBlock();
        }
        this.startedMining = false;
        this.currentMiningPos = null;
        this.currentMiningFace = Direction.UP;
        this.miningToolSlot = -1;
    }

    @EventTarget
    public void onPlayerTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE || mc.player == null || mc.level == null) return;

        if (renderTimer > 0 && --renderTimer == 0) {
            renderBasePos = null;
            renderCrystalPos = null;
        }

        if (this.obsidianCooldown > 0) {
            this.obsidianCooldown--;
        }

        if (this.pendingObsidianPos != null && mc.level.getBlockState(this.pendingObsidianPos).is(Blocks.OBSIDIAN)) {
            this.pendingObsidianPos = null;
        }

        Player target = Targets.findCrystalTarget(this.targetRange.getValue());
        if (target == null) {
            resetMining();
            this.placeData = null;
            this.rotation = null;
            RotationHandler.disengage("sharp");
            return;
        }

        this.playerUtil = PlayerUtil.projectionOtherPlayer(target, 2);

        int obsidianSlot = findSlot(Items.OBSIDIAN);
        int crystalSlot = findSlot(Items.END_CRYSTAL);
        int anchorSlot = findSlot(Items.RESPAWN_ANCHOR);
        int glowStoneSlot = findSlot(Items.GLOWSTONE);

        PlaceData finalData = null;
        PlaceData crystalAttack = findCrystalAttack(target);
        if (crystalAttack.damage() >= this.minDamage.getValue()) {
            finalData = crystalAttack;
        }

        if (finalData == null && crystalSlot != -1) {
            PlaceData placeCrystal = findPlaceCrystal(target);
            if (placeCrystal != null && placeCrystal.damage() >= this.minDamage.getValue()) {
                finalData = placeCrystal;
            }
        }

        if (finalData == null && this.startedMining && this.currentMiningPos != null && this.autoKrot.get()) {
            PlaceData breakData = findSmartBreak(target);
            if (breakData != null) {
                finalData = breakData;
            }
        }

        if (finalData == null && crystalSlot != -1) {
            int targetFeetY = Mth.floor(target.getBoundingBox().minY);

            PlaceData placeObsidian = null;
            if (this.obsidianCooldown == 0 && this.pendingObsidianPos == null && obsidianSlot != -1) {
                placeObsidian = findPlaceObsidian(target);
            }

            PlaceData breakData = null;
            if (this.autoKrot.get()) {
                breakData = findSmartBreak(target);
            }

            if (placeObsidian != null && breakData != null) {
                BlockPos placedObsidianPos = placeObsidian.pos().relative(placeObsidian.face());
                boolean isFloorObsidian = placedObsidianPos.getY() < targetFeetY;

                if (isFloorObsidian) {
                    finalData = placeObsidian;
                } else {
                    if (breakData.damage() >= this.minDamage.getValue()) {
                        finalData = breakData;
                    } else if (placeObsidian.damage() >= this.minDamage.getValue() + 4.0f) {
                        finalData = placeObsidian;
                    }
                }
            } else if (breakData != null && breakData.damage() >= this.minDamage.getValue()) {
                finalData = breakData;
            } else if (placeObsidian != null && placeObsidian.damage() >= this.minDamage.getValue()) {
                finalData = placeObsidian;
            }
        }

        if (finalData == null && this.useAnchors.get() && anchorSlot != -1 && glowStoneSlot != -1) {
            PlaceData anchorBoom = findYakor(target);
            if (anchorBoom.damage() >= this.minDamage.getValue()) {
                finalData = anchorBoom;
            } else {
                PlaceData placeAnchor = findPlaceYakor(target);
                if (placeAnchor.damage() >= this.minDamage.getValue()) {
                    finalData = placeAnchor;
                }
            }
        }

        if (finalData == null || finalData.action() == Action.AWAITING) {
            if (this.startedMining) resetMining();
            this.placeData = null;
            this.rotation = null;
            RotationHandler.disengage("sharp");
            return;
        }

        this.placeData = finalData;
        this.prevData = finalData;

        if (finalData.rotation() != null) {
            RotationHandler.setRotation(finalData.rotation().getYaw(), finalData.rotation().getPitch(), RotationHandler.Priority.HIGHEST);
            this.rotation = finalData.rotation();
        }

        float curYaw = RotationHandler.getServerYaw();
        float curPitch = RotationHandler.getServerPitch();

        boolean rotationReady = true;
        if (finalData.rotation() != null) {
            float yawDiff = Math.abs(Mth.wrapDegrees(curYaw - finalData.rotation().getYaw()));
            float pitchDiff = Math.abs(curPitch - finalData.rotation().getPitch());
            if (yawDiff > 35.0f || pitchDiff > 35.0f) {
                rotationReady = false;
            }
        }

        if (finalData.action() == Action.ATTACK_CRYSTAL) {
            if (this.startedMining) resetMining();
            if (finalData.entity() != null && rotationReady) {
                Vec3 eye = mc.player.getEyePosition();
                Vec3 nearest = getNearestPoint(eye, finalData.entity().getBoundingBox());
                boolean canSee = mc.player.hasLineOfSight(finalData.entity());
                double maxRange = canSee ? 4.5 : this.wallRange.getValue();

                if (eye.distanceToSqr(nearest) <= maxRange * maxRange) {
                    mc.gameMode.attack(mc.player, finalData.entity());
                    NetworkUtils.sendSilentPacket(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
                }
            }
            return;
        }

        if (finalData.pos() == null || finalData.face() == null) return;

        if (finalData.action() == Action.BREAK) {
            setRender(finalData.pos(), null, new Color(255, 60, 60));
            this.currentMiningPos = finalData.pos();
            this.currentMiningFace = finalData.face();
            this.miningToolSlot = MiningUtil.getBestToolSlot(mc.level.getBlockState(finalData.pos()));

            if (this.miningToolSlot != -1 && this.miningToolSlot != mc.player.getInventory().getSelectedSlot()) {
                mc.player.getInventory().setSelectedSlot(this.miningToolSlot);
            }

            if (!this.startedMining) {
                mc.gameMode.startDestroyBlock(this.currentMiningPos, this.currentMiningFace);
                this.startedMining = true;
            } else {
                mc.gameMode.continueDestroyBlock(this.currentMiningPos, this.currentMiningFace);
            }
            mc.player.swing(InteractionHand.MAIN_HAND);
            return;
        } else {
            if (this.startedMining) resetMining();
        }

        if (!rotationReady) {
            return;
        }

        Vec3 hitVec = RayTraceUtils.getHitVec(finalData.pos(), finalData.face());
        double hitDistSq = mc.player.getEyePosition().distanceToSqr(hitVec);
        boolean canSee = canSeeHitVec(hitVec, finalData.pos());
        double maxDist = canSee ? this.placeRange.getValue() : this.wallRange.getValue();

        if (hitDistSq > maxDist * maxDist) {
            return;
        }

        int prevSlot = mc.player.getInventory().getSelectedSlot();
        int slot = switch (finalData.action()) {
            case OBSIDIAN -> obsidianSlot;
            case CRYSTAL -> crystalSlot;
            case CHARGE -> glowStoneSlot;
            case ANCHOR -> anchorSlot;
            default -> prevSlot;
        };

        if (slot == -1) return;

        if (finalData.action() == Action.OBSIDIAN || finalData.action() == Action.ANCHOR) {
            setRender(finalData.pos().relative(finalData.face()), null, new Color(60, 90, 255));
        } else if (finalData.action() == Action.CRYSTAL) {
            setRender(finalData.pos(), finalData.pos().above(), new Color(185, 75, 255));
        } else if (finalData.action() == Action.ANCHOR_BOOM) {
            setRender(finalData.pos(), null, new Color(255, 170, 0));
        }

        mc.player.getInventory().setSelectedSlot(slot);
        BlockHitResult hitResult = new BlockHitResult(hitVec, finalData.face(), finalData.pos(), false);

        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hitResult);
        NetworkUtils.sendSilentPacket(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));

        if (finalData.action() == Action.OBSIDIAN) {
            this.pendingObsidianPos = finalData.pos().relative(finalData.face());
            this.obsidianCooldown = 4;
        }

        if (this.restoreSlot.get() && slot != prevSlot) {
            mc.player.getInventory().setSelectedSlot(prevSlot);
        }
    }

    public PlaceData findPlaceObsidian(Player target) {
        int targetFeetY = Mth.floor(target.getBoundingBox().minY);
        BlockPos targetPos = BlockPos.containing(target.getX(), targetFeetY, target.getZ());

        BlockPos bestBasePos = null;
        Direction bestFace = null;
        RotationData bestRot = null;
        double bestScore = -99999.0;
        double finalDamage = 0.0;

        Vec3 simPos = this.playerUtil != null ? this.playerUtil.pos : target.position();
        Vec3 eye = mc.player.getEyePosition();

        int[] yOffsets = new int[]{-1, 0};

        for (int yOffset : yOffsets) {
            int currentY = targetFeetY + yOffset;

            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (x == 0 && z == 0) continue;

                    BlockPos obsidianPos = new BlockPos(targetPos.getX() + x, currentY, targetPos.getZ() + z);

                    if (!mc.level.getBlockState(obsidianPos).canBeReplaced()) continue;

                    BlockPos crystalPos = obsidianPos.above();
                    if (!mc.level.getBlockState(crystalPos).isAir()) continue;

                    AABB crystalBox = new AABB(
                            obsidianPos.getX(), obsidianPos.getY() + 1.0, obsidianPos.getZ(),
                            obsidianPos.getX() + 1.0, obsidianPos.getY() + 2.0, obsidianPos.getZ() + 1.0
                    );

                    boolean entityBlocked = !mc.level.getEntities((Entity) null, crystalBox, e -> e.isAlive() && !(e instanceof EndCrystal)).isEmpty();
                    if (entityBlocked) continue;

                    PlaceInfo place = getStrictPlaceInfo(obsidianPos);
                    if (place == null) continue;

                    Vec3 crystalCenter = Vec3.atBottomCenterOf(crystalPos);

                    float damage = SelfExplosion.getDamageIgnoringBlocksAndGhostsAt(
                            crystalCenter, target, simPos, List.of(), List.of(obsidianPos), true
                    );
                    if (damage < this.minDamage.getValue()) continue;

                    float self = SelfExplosion.getDamageIgnoringBlocksAndGhostsAt(
                            crystalCenter, mc.player, mc.player.position(), List.of(), List.of(obsidianPos), true
                    );
                    if (self > this.maxSelfDamage.getValue()) continue;

                    double distToTargetFeet = Math.sqrt(obsidianPos.distToCenterSqr(simPos.x, targetFeetY, simPos.z));
                    double distToPlayerEye = Math.sqrt(eye.distanceToSqr(place.hitVec()));

                    double feetBonus = (crystalPos.getY() == targetFeetY) ? 50.0 : -30.0;
                    double proximityBonus = Math.max(0.0, 3.5 - distToTargetFeet) * 4.0;

                    double score = (damage * 2.5) - (self * 1.5) + feetBonus + proximityBonus - (distToPlayerEye * 0.5);

                    if (score > bestScore) {
                        bestScore = score;
                        finalDamage = damage;
                        bestBasePos = place.neighbor();
                        bestFace = place.face();
                        bestRot = place.rotation();
                    }
                }
            }

            if (bestBasePos != null && yOffset == -1) {
                break;
            }
        }

        return new PlaceData(bestBasePos, bestFace, finalDamage, bestRot, Action.OBSIDIAN, null, null);
    }
    public PlaceData findPlaceCrystal(Player target) {
        int targetFeetY = Mth.floor(target.getBoundingBox().minY);
        BlockPos targetPos = BlockPos.containing(target.getX(), targetFeetY, target.getZ());

        BlockPos bestPos = null;
        Direction bestFace = null;
        RotationData bestRot = null;
        double bestScore = -99999.0;
        double finalDamage = 0.0;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 simPos = this.playerUtil != null ? this.playerUtil.pos : target.position();

        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = -2; y <= 1; y++) {
                    BlockPos checkPos = targetPos.offset(x, y, z);
                    BlockState state = mc.level.getBlockState(checkPos);

                    if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK)) {
                        BlockPos placePos = checkPos.above();
                        if (!mc.level.getBlockState(placePos).isAir()) continue;

                        AABB crystalBox = new AABB(
                                checkPos.getX(), checkPos.getY() + 1.0, checkPos.getZ(),
                                checkPos.getX() + 1.0, checkPos.getY() + 2.0, checkPos.getZ() + 1.0
                        );
                        if (!mc.level.getEntities((Entity) null, crystalBox, e -> e.isAlive() && !(e instanceof EndCrystal)).isEmpty()) {
                            continue;
                        }

                        Pair<RotationData, Direction> face = RayTraceUtils.getBestVisibleFace(checkPos, mc.player, false);
                        if (face != null) {
                            Vec3 hitVec = RayTraceUtils.getHitVec(checkPos, face.getSecond());
                            double distSq = eye.distanceToSqr(hitVec);
                            boolean canSee = canSeeHitVec(hitVec, checkPos);
                            double maxD = canSee ? this.placeRange.getValue() : this.wallRange.getValue();

                            if (distSq > maxD * maxD) continue;

                            Vec3 crystalCenter = Vec3.atBottomCenterOf(placePos);
                            float damage = SelfExplosion.getDamageIgnoringBlockAt(crystalCenter, target, simPos, targetPos, true);
                            if (damage < this.minDamage.getValue()) continue;

                            float self = SelfExplosion.getDamageIgnoringBlock(crystalCenter, mc.player, targetPos, true);
                            if (self > this.maxSelfDamage.getValue()) continue;

                            double distToTargetFeet = Math.sqrt(checkPos.distToCenterSqr(simPos.x, targetFeetY, simPos.z));
                            double distToPlayer = Math.sqrt(distSq);

                            double feetBonus = (placePos.getY() == targetFeetY) ? 35.0 : (placePos.getY() < targetFeetY ? 12.0 : -15.0);
                            double proximityBonus = Math.max(0.0, 3.5 - distToTargetFeet) * 3.5;

                            double score = (damage * 2.2) - (self * 1.4) + feetBonus + proximityBonus - (distToPlayer * 0.4);

                            if (score > bestScore) {
                                bestScore = score;
                                finalDamage = damage;
                                bestPos = checkPos;
                                bestFace = face.getSecond();
                                bestRot = face.getFirst();
                            }
                        }
                    }
                }
            }
        }
        return new PlaceData(bestPos, bestFace, finalDamage, bestRot, Action.CRYSTAL, null, null);
    }


    private boolean hasFastShovel() {
        if (mc.player == null) return false;
        for (int i = 0; i < 9; i++) {
            var stack = mc.player.getInventory().getItem(i);
            if (stack.is(Items.DIAMOND_SHOVEL) || stack.is(Items.NETHERITE_SHOVEL)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasFastPickaxe() {
        if (mc.player == null) return false;
        for (int i = 0; i < 9; i++) {
            var stack = mc.player.getInventory().getItem(i);
            if (stack.is(Items.DIAMOND_PICKAXE) || stack.is(Items.NETHERITE_PICKAXE)) {
                return true;
            }
        }
        return false;
    }

    private boolean isShovelBlock(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                || Items.DIAMOND_SHOVEL.getDefaultInstance().getDestroySpeed(state) > 1.0f;
    }

    private boolean isPickaxeBlock(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                || Items.DIAMOND_PICKAXE.getDefaultInstance().getDestroySpeed(state) > 1.0f;
    }

    private boolean isBreakable(BlockState state) {
        if (state.isAir()
                || state.is(Blocks.BEDROCK)
                || state.is(Blocks.BARRIER)
                || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.RESPAWN_ANCHOR)) {
            return false;
        }

        if (isShovelBlock(state)) {
            return hasFastShovel();
        }

        if (isPickaxeBlock(state)) {
            return hasFastPickaxe();
        }

        return false;
    }

    public PlaceData findSmartBreak(Player target) {
        if (this.currentMiningPos != null) {
            BlockState curState = mc.level.getBlockState(this.currentMiningPos);
            if (!curState.isAir() && isBreakable(curState) && mc.player.getEyePosition().distanceToSqr(Vec3.atCenterOf(this.currentMiningPos)) <= 20.25) {
                Pair<RotationData, Direction> face = RayTraceUtils.getBestVisibleFace(this.currentMiningPos, mc.player, false);
                Direction f = face != null ? face.getSecond() : this.currentMiningFace;
                RotationData r = face != null ? face.getFirst() : new RotationData(Vec3.atCenterOf(this.currentMiningPos), mc.player.getEyePosition());
                return new PlaceData(this.currentMiningPos, f, 20.0, r, Action.BREAK, null, this.currentMiningPos);
            } else {
                resetMining();
            }
        }

        int crystalSlot = findSlot(Items.END_CRYSTAL);
        int obsidianSlot = findSlot(Items.OBSIDIAN);
        if (crystalSlot == -1) return null;

        int targetFeetY = Mth.floor(target.getBoundingBox().minY);
        BlockPos targetFeetPos = BlockPos.containing(target.getX(), targetFeetY, target.getZ());
        Vec3 simPos = this.playerUtil != null ? this.playerUtil.pos : target.position();
        Vec3 eye = mc.player.getEyePosition();

        List<BreakCandidate> candidates = new ArrayList<>();

        BlockPos[] feetPerimeter = new BlockPos[] {
                targetFeetPos.north(), targetFeetPos.south(), targetFeetPos.east(), targetFeetPos.west(),
                targetFeetPos.north().east(), targetFeetPos.north().west(),
                targetFeetPos.south().east(), targetFeetPos.south().west()
        };

        for (BlockPos topPos : feetPerimeter) {
            BlockPos bottomPos = topPos.below();

            BlockState topState = mc.level.getBlockState(topPos);
            BlockState bottomState = mc.level.getBlockState(bottomPos);

            if (topState.is(Blocks.BEDROCK) || topState.is(Blocks.BARRIER) || bottomState.is(Blocks.BEDROCK) || bottomState.is(Blocks.BARRIER)) {
                continue;
            }

            AABB crystalBox = new AABB(
                    bottomPos.getX(), bottomPos.getY() + 1.0, bottomPos.getZ(),
                    bottomPos.getX() + 1.0, bottomPos.getY() + 2.0, bottomPos.getZ() + 1.0
            );
            if (!mc.level.getEntities((Entity) null, crystalBox, e -> e.isAlive() && !(e instanceof EndCrystal)).isEmpty()) {
                continue;
            }

            BlockPos blockToMine = null;
            int cost = 0;

            boolean topBreakable = isBreakable(topState);
            boolean bottomBreakable = isBreakable(bottomState);

            boolean topReady = topState.isAir();
            boolean bottomReady = bottomState.is(Blocks.OBSIDIAN) || bottomState.is(Blocks.BEDROCK);

            if (bottomReady) {
                if (topBreakable) {
                    blockToMine = topPos;
                    cost = 1;
                }
            } else {
                if (obsidianSlot == -1) continue;

                if (topReady && bottomBreakable) {
                    blockToMine = bottomPos;
                    cost = 1;
                } else if (topBreakable && bottomState.canBeReplaced()) {
                    blockToMine = topPos;
                    cost = 1;
                } else if (topBreakable && bottomBreakable) {
                    blockToMine = topPos;
                    cost = 2;
                }
            }

            if (blockToMine == null) continue;

            Pair<RotationData, Direction> face = RayTraceUtils.getBestVisibleFace(blockToMine, mc.player, false);
            if (face == null && blockToMine.equals(bottomPos) && topState.isAir()) {
                Vec3 topCenter = Vec3.atCenterOf(bottomPos).add(0, 0.5, 0);
                face = Pair.of(new RotationData(topCenter, eye), Direction.UP);
            }

            if (face == null) continue;

            Vec3 hitVec = RayTraceUtils.getHitVec(blockToMine, face.getSecond());
            double distSq = eye.distanceToSqr(hitVec);
            boolean canSee = canSeeHitVec(hitVec, blockToMine);
            double maxD = canSee ? this.placeRange.getValue() : this.wallRange.getValue();
            if (distSq > maxD * maxD) continue;

            Vec3 crystalPos = Vec3.atBottomCenterOf(topPos);
            float damage = SelfExplosion.getDamageIgnoringBlocksAndGhostsAt(
                    crystalPos, target, simPos, List.of(topPos), List.of(bottomPos), true
            );
            float self = SelfExplosion.getDamageIgnoringBlocksAndGhostsAt(
                    crystalPos, mc.player, mc.player.position(), List.of(topPos), List.of(bottomPos), true
            );

            if (damage >= this.minDamage.getValue() && self <= this.maxSelfDamage.getValue()) {
                candidates.add(new BreakCandidate(blockToMine, cost, damage, face.getSecond(), face.getFirst()));
            }
        }

        if (candidates.isEmpty()) return null;

        candidates.sort(Comparator.comparingInt(BreakCandidate::cost)
                .thenComparing((a, b) -> Double.compare(b.damage(), a.damage()))
                .thenComparingDouble(c -> eye.distanceToSqr(Vec3.atCenterOf(c.blockToMine()))));

        BreakCandidate best = candidates.get(0);
        return new PlaceData(best.blockToMine(), best.face(), best.damage(), best.rot(), Action.BREAK, null, best.blockToMine());
    }

    private PlaceInfo getStrictPlaceInfo(BlockPos targetPos) {
        Vec3 eye = mc.player.getEyePosition();
        PlaceInfo bestInfo = null;
        double minDistanceSq = Double.MAX_VALUE;

        for (Direction dir : Direction.values()) {
            BlockPos neighbor = targetPos.relative(dir);
            BlockState state = mc.level.getBlockState(neighbor);

            if (!state.isSolid() || state.isAir()) continue;

            Direction face = dir.getOpposite();
            Vec3 hitVec = Vec3.atCenterOf(neighbor).add(
                    face.getStepX() * 0.5,
                    face.getStepY() * 0.5,
                    face.getStepZ() * 0.5
            );

            double distSq = eye.distanceToSqr(hitVec);
            boolean canSee = canSeeHitVec(hitVec, neighbor);
            double maxDist = canSee ? this.placeRange.getValue() : this.wallRange.getValue();

            if (distSq > maxDist * maxDist) continue;

            Vec3 toEye = eye.subtract(hitVec);
            double dot = toEye.x * face.getStepX() + toEye.y * face.getStepY() + toEye.z * face.getStepZ();
            if (dot < -0.1) continue;

            if (distSq < minDistanceSq) {
                minDistanceSq = distSq;
                RotationData rot = new RotationData(hitVec, eye);
                bestInfo = new PlaceInfo(neighbor, face, hitVec, rot);
            }
        }
        return bestInfo;
    }

    public PlaceData findCrystalAttack(Player target) {
        double bestScore = -9999.0;
        double bestDamage = 0.0;
        RotationData bestRot = null;
        Entity bestEntity = null;
        Vec3 eye = mc.player.getEyePosition();

        List<Entity> crystals = mc.level.getEntities((Entity) null, mc.player.getBoundingBox().inflate(6.0), e -> e instanceof EndCrystal && e.isAlive());
        for (Entity entity : crystals) {
            EndCrystal end = (EndCrystal) entity;
            Vec3 nearest = getNearestPoint(eye, end.getBoundingBox());
            double distSq = eye.distanceToSqr(nearest);

            boolean canSee = mc.player.hasLineOfSight(end);
            double maxRange = canSee ? 4.5 : this.wallRange.getValue();
            if (distSq > maxRange * maxRange) continue;

            RotationData rot = new RotationData(nearest, eye);
            float damage = SelfExplosion.getExplosionDamageAt(end.position(), target, this.playerUtil.pos, true);
            float self = SelfExplosion.getExplosionDamage(end.position(), mc.player, true);

            if (damage >= this.minDamage.getValue() && self <= this.maxSelfDamage.getValue()) {
                double dist = Math.sqrt(distSq);
                double score = damage - (dist * 0.5);

                if (score > bestScore) {
                    bestScore = score;
                    bestDamage = damage;
                    bestRot = rot;
                    bestEntity = end;
                }
            }
        }
        return new PlaceData(null, null, bestDamage, bestRot, Action.ATTACK_CRYSTAL, bestEntity, null);
    }

    public PlaceData findYakor(Player target) {
        BlockPos bestPos = null;
        Direction bestFace = null;
        RotationData bestRot = null;
        double bestDamage = 0.0;
        boolean charged = false;
        BlockPos targetPos = target.blockPosition();
        Vec3 eye = mc.player.getEyePosition();

        for (int x = -2; x <= 2; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos checkPos = targetPos.offset(x, y, z);
                    BlockState state = mc.level.getBlockState(checkPos);

                    if (state.is(Blocks.RESPAWN_ANCHOR)) {
                        Pair<RotationData, Direction> face = RayTraceUtils.getBestVisibleFace(checkPos, mc.player, false);
                        if (face != null) {
                            Vec3 hitVec = RayTraceUtils.getHitVec(checkPos, face.getSecond());
                            double distSq = eye.distanceToSqr(hitVec);
                            boolean canSee = canSeeHitVec(hitVec, checkPos);
                            double maxD = canSee ? this.placeRange.getValue() : this.wallRange.getValue();
                            if (distSq > maxD * maxD) continue;

                            boolean isCharged = state.getValue(RespawnAnchorBlock.CHARGE) > 0;
                            float self = ExplosionDamage.getDamageIgnoringBlock(Vec3.atCenterOf(checkPos), mc.player, checkPos, true);
                            float damage = ExplosionDamage.getDamageIgnoringBlockAt(Vec3.atCenterOf(checkPos), target, this.playerUtil.pos, checkPos, true);

                            if (damage >= this.minDamage.getValue() && self <= this.maxSelfDamage.getValue() && damage > bestDamage) {
                                bestPos = checkPos;
                                bestFace = face.getSecond();
                                bestRot = face.getFirst();
                                bestDamage = damage;
                                charged = isCharged;
                            }
                        }
                    }
                }
            }
        }
        return new PlaceData(bestPos, bestFace, bestDamage, bestRot, !charged ? Action.CHARGE : Action.ANCHOR_BOOM, null, null);
    }

    public PlaceData findPlaceYakor(Player target) {
        BlockPos bestPos = null;
        Direction bestFace = null;
        RotationData bestRot = null;
        double bestDamage = 0.0;
        BlockPos targetPos = target.blockPosition();

        for (int x = -2; x <= 2; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos checkPos = targetPos.offset(x, y, z);

                    if (mc.level.getBlockState(checkPos).canBeReplaced() && !RayTraceUtils.isEntityBlocking(new AABB(checkPos))) {
                        PlaceInfo info = getStrictPlaceInfo(checkPos);
                        if (info != null) {
                            float damage = ExplosionDamage.getDamageIgnoringBlockAt(Vec3.atCenterOf(checkPos), target, this.playerUtil.pos, checkPos, true);
                            float self = ExplosionDamage.getDamageIgnoringBlockAt(Vec3.atCenterOf(checkPos), mc.player, mc.player.position(), checkPos, true);

                            if (damage >= this.minDamage.getValue() && self <= this.maxSelfDamage.getValue() && damage > bestDamage) {
                                bestPos = info.neighbor();
                                bestFace = info.face();
                                bestRot = info.rotation();
                                bestDamage = damage;
                            }
                        }
                    }
                }
            }
        }
        return new PlaceData(bestPos, bestFace, bestDamage, bestRot, Action.ANCHOR, null, null);
    }

    private boolean canSeeHitVec(Vec3 hitVec, BlockPos pos) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 dir = eye.subtract(hitVec).normalize().scale(0.01);
        Vec3 testVec = hitVec.add(dir);
        BlockHitResult ray = mc.level.clip(new ClipContext(eye, testVec, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return ray.getType() == BlockHitResult.Type.MISS || ray.getBlockPos().equals(pos);
    }

    private Vec3 getNearestPoint(Vec3 eye, AABB box) {
        return new Vec3(
                Mth.clamp(eye.x, box.minX, box.maxX),
                Mth.clamp(eye.y, box.minY, box.maxY),
                Mth.clamp(eye.z, box.minZ, box.maxZ)
        );
    }

    @EventTarget
    public void onContinueAttack(ContinueAttackEvent e) {
        if (this.currentMiningPos == null || this.placeData == null || this.placeData.action() != Action.BREAK) return;

        if (e.getPhase() == ContinueAttackEvent.Phase.PRE) {
            mc.missTime = 0;
            mc.gameMode.destroyDelay = 0;

            if (this.miningToolSlot != -1 && this.miningToolSlot != mc.player.getInventory().getSelectedSlot()) {
                mc.player.getInventory().setSelectedSlot(this.miningToolSlot);
            }

            mc.hitResult = new BlockHitResult(
                    RayTraceUtils.getHitVec(this.currentMiningPos, this.currentMiningFace),
                    this.currentMiningFace,
                    this.currentMiningPos,
                    false
            );
        }
    }

    @EventTarget
    public void onStartAttack(StartAttackEvent e) {
        if (this.currentMiningPos != null && this.placeData != null && this.placeData.action() == Action.BREAK) {
            mc.missTime = 0;
            mc.hitResult = new BlockHitResult(
                    RayTraceUtils.getHitVec(this.currentMiningPos, this.currentMiningFace),
                    this.currentMiningFace,
                    this.currentMiningPos,
                    false
            );
        }
    }

    @EventTarget
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (this.rotation != null) {
            RotationHandler.setRotation(this.rotation.getYaw(), this.rotation.getPitch(), RotationHandler.Priority.HIGHEST);
        }
    }

    @EventTarget
    public void onMove(MoveInputEvent e) {
        if (this.rotation == null || (e.getForward() == 0.0F && e.getStrafe() == 0.0F) || !e.isKeyStatePass()) return;

        float forward = e.getForward();
        float strafe = e.getStrafe();

        float diff = mc.player.getYRot() - RotationHandler.getServerYaw();
        float rad = diff * ((float) Math.PI / 180.0F);

        float cos = Mth.cos(rad);
        float sin = Mth.sin(rad);

        e.setForward(forward * cos + strafe * sin);
        e.setStrafe(strafe * cos - forward * sin);
    }

    private int findSlot(Item item) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getItem(i).is(item)) return i;
        }
        return -1;
    }

    public static void setRender(BlockPos base, BlockPos crystal, Color col) {
        if (base == null) return;
        renderBasePos = base.immutable();
        renderCrystalPos = crystal != null ? crystal.immutable() : null;
        renderColor = col;
        renderTimer = 8;
    }

    @EventTarget
    public void onRender3D(LevelRenderEvent event) {
        if (renderBasePos == null) return;
        BlockPos target = renderCrystalPos != null ? renderCrystalPos : renderBasePos;
        float fade = Math.min(1.0F, (float) renderTimer / 4.0F);
        Render3D.drawSmoothBox(target, 1.0F, fade, renderColor, true);
    }
}