package cr7.mentality.kitty.module.impl.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.cc.Angle;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;

public final class AutoExplosion extends Module {

    public final CheckBox onClickObsidian = checkbox("Click on Obsidian", true);
    public final CheckBox keepCrystal = checkbox("Keep Crystal", false);

    private enum Stage {
        IDLE,
        PLACE_CRYSTAL,
        BREAK_CRYSTAL
    }

    private Stage stage = Stage.IDLE;
    private BlockPos targetPos = null;
    private int originalSlot = -1;
    private int stageTicks = 0;

    private boolean wasUseDown = false;
    private boolean wasAttackDown = false;

    public AutoExplosion() {
        super("AutoExplosion", "Бурмалда", Category.COMBAT);
        sub("Legit");
    }

    @Override
    protected void onDisable() {
        resetState();
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;
        if (!inGame() || player() == null || mc.level == null || mc.gameMode == null) {
            resetState();
            return;
        }

        boolean isUsing = mc.options.keyUse.isDown();
        boolean isAttacking = mc.options.keyAttack.isDown();

        switch (stage) {
            case PLACE_CRYSTAL -> {
                stageTicks++;
                if (targetPos != null) {
                    int crystalSlot = findCrystalSlot();
                    if (crystalSlot == -1) {
                        resetState();
                        break;
                    }

                    Vec3 placeVec = new Vec3(targetPos.getX() + 0.5, targetPos.getY() + 1.0, targetPos.getZ() + 0.5);
                    float[] rots = calculateRotations(mc.player.getEyePosition(), placeVec);
                    RotationHandler.setRotation(new Angle(rots[0], rots[1]));

                    InteractionHand hand = (crystalSlot == 40) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                    BlockHitResult hit = new BlockHitResult(placeVec, Direction.UP, targetPos, false);

                    mc.gameMode.useItemOn(mc.player, hand, hit);
                    mc.player.swing(hand);

                    stage = Stage.BREAK_CRYSTAL;
                    stageTicks = 0;
                } else {
                    resetState();
                }
            }

            case BREAK_CRYSTAL -> {
                stageTicks++;
                if (targetPos != null) {
                    EndCrystal crystal = findCrystalAbove(targetPos);
                    if (crystal != null) {
                        Vec3 crystalCenter = crystal.position().add(0, 0.5, 0);
                        float[] rots = calculateRotations(mc.player.getEyePosition(), crystalCenter);
                        RotationHandler.setRotation(new Angle(rots[0], rots[1]));

                        mc.gameMode.attack(mc.player, crystal);
                        mc.player.swing(InteractionHand.MAIN_HAND);

                        resetState();
                        break;
                    }
                }

                if (stageTicks > 5) {
                    resetState();
                }
            }

            case IDLE -> {
                if (onClickObsidian.getValue() && isUsing && !wasAttackDown) {
                    if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                        BlockPos clickedPos = hit.getBlockPos();
                        BlockState state = mc.level.getBlockState(clickedPos);

                        if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK)) {
                            if (mc.level.getBlockState(clickedPos.above()).isAir()) {
                                prepareExplosion(clickedPos);
                            }
                        }
                    }
                }

                if (isUsing && !wasUseDown) {
                    ItemStack held = mc.player.getMainHandItem();
                    ItemStack off = mc.player.getOffhandItem();
                    boolean holdingObby = held.is(Blocks.OBSIDIAN.asItem()) || off.is(Blocks.OBSIDIAN.asItem());

                    if (holdingObby && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                        BlockPos placedPos = hit.getBlockPos().relative(hit.getDirection());
                        prepareExplosion(placedPos);
                    }
                }
            }
        }

        wasUseDown = isUsing;
        wasAttackDown = isAttacking;
    }

    private void prepareExplosion(BlockPos obbyPos) {
        int crystalSlot = findCrystalSlot();
        if (crystalSlot == -1) return;

        this.originalSlot = mc.player.getInventory().getSelectedSlot();
        this.targetPos = obbyPos.immutable();

        if (crystalSlot != 40) {
            mc.player.getInventory().setSelectedSlot(crystalSlot);
        }

        Vec3 placeVec = new Vec3(obbyPos.getX() + 0.5, obbyPos.getY() + 1.0, obbyPos.getZ() + 0.5);
        float[] rots = calculateRotations(mc.player.getEyePosition(), placeVec);
        RotationHandler.setRotation(new Angle(rots[0], rots[1]));

        this.stage = Stage.PLACE_CRYSTAL;
        this.stageTicks = 0;
    }

    private void resetState() {
        restoreOriginalSlot();
        targetPos = null;
        originalSlot = -1;
        stage = Stage.IDLE;
        stageTicks = 0;
        RotationHandler.disengage("Smooth");
    }

    private void restoreOriginalSlot() {
        if (!keepCrystal.getValue() && originalSlot >= 0 && originalSlot < 9) {
            mc.player.getInventory().setSelectedSlot(originalSlot);
        }
        originalSlot = -1;
    }

    private EndCrystal findCrystalAbove(BlockPos pos) {
        AABB box = new AABB(
                pos.getX() - 0.2, pos.getY() + 0.5, pos.getZ() - 0.2,
                pos.getX() + 1.2, pos.getY() + 2.5, pos.getZ() + 1.2
        );
        for (Entity e : mc.level.getEntities((Entity) null, box, entity -> entity instanceof EndCrystal && entity.isAlive())) {
            return (EndCrystal) e;
        }
        return null;
    }

    private int findCrystalSlot() {
        if (mc.player.getOffhandItem().is(Items.END_CRYSTAL)) return 40;
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getItem(i).is(Items.END_CRYSTAL)) return i;
        }
        return -1;
    }

    private float[] calculateRotations(Vec3 eyes, Vec3 target) {
        double dx = target.x - eyes.x;
        double dy = target.y - eyes.y;
        double dz = target.z - eyes.z;
        double xz = Math.sqrt(dx * dx + dz * dz);
        return new float[]{
                Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F),
                Mth.clamp((float) -Math.toDegrees(Math.atan2(dy, xz)), -90.0F, 90.0F)
        };
    }
}