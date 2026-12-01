package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.kitty.module.impl.movement.noweb.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.movement.noweb.*;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;

public final class NoWeb extends Module {
    public static NoWeb INSTANCE;

    public static final Vec3 WEB_FACTOR = new Vec3(0.25, 0.05, 0.25);
    public final ChoiceSetting mode = choiceSetting("Mode",
            new NoWebGrim(),
            new NoWebCollision(),
            new NoWebMatrix(),
            new NoWebVelocity(),
            new NoWebCustom()
    );

    public NoWeb() {
        super("NoWeb", "Убирает замедление в паутине", Category.MOVEMENT);
        sub("Rage");
        INSTANCE = this;
    }

    @Override
    protected void onEnable() {
        mode.onEnabled();
    }

    @Override
    protected void onDisable() {
        mode.onDisabled();
    }

    @Override
    @EventTarget
    public void onEvent(Event event) {
        if (mc.player == null || mc.level == null) return;
        mode.onEvent(event);
    }
    public static boolean isInCobweb() {
        if (mc.player == null || mc.level == null) return false;

        AABB box = mc.player.getBoundingBox();
        BlockPos playerPos = mc.player.blockPosition();

        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos pos = playerPos.offset(x, y, z);
                    if (box.intersects(new AABB(pos)) && mc.level.getBlockState(pos).is(Blocks.COBWEB)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static double[] getMovementDirection() {
        if (!MoveUtility.isMoving()) {
            return new double[]{0.0, 0.0};
        }
        double rad = MoveUtility.getDirection();
        return new double[]{-Math.sin(rad), Math.cos(rad)};
    }

    public static Direction getDirectionToBlock(BlockPos pos) {
        if (mc.player == null) return Direction.UP;
        Vec3 eye = mc.player.getEyePosition();
        if (eye.y >= pos.getY() + 1) return Direction.UP;
        if (eye.y <= pos.getY()) return Direction.DOWN;
        if (eye.x <= pos.getX()) return Direction.WEST;
        if (eye.x >= pos.getX() + 1) return Direction.EAST;
        return eye.z <= pos.getZ() ? Direction.NORTH : Direction.SOUTH;
    }

    public static AABB getCollisionBox(double[] dir, double speed, boolean jump, boolean shift) {
        if (speed != 0.0 && (jump || shift) && mc.player != null && mc.level != null) {
            AABB box = mc.player.getBoundingBox().move(dir[0] * speed, 0.0, dir[1] * speed);
            return mc.level.noCollision(mc.player, box) ? null : box;
        }
        return null;
    }

    public static double calculateStepUp(AABB box, double yOffset, double margin) {
        if (mc.player == null || mc.level == null) return 0.0;
        double minY = box.minY;
        double maxY = Double.NEGATIVE_INFINITY;
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        int topY = Mth.floor(minY + 0.6);

        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
            for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                for (int y = Mth.floor(minY); y <= topY; y++) {
                    mutable.set(x, y, z);
                    VoxelShape shape = mc.level.getBlockState(mutable).getCollisionShape(mc.level, mutable);
                    if (!shape.isEmpty()) {
                        maxY = Math.max(maxY, y + shape.max(Direction.Axis.Y));
                    }
                }
            }
        }

        double step = maxY - minY + 0.001;
        if (step <= 0.0 || step > yOffset + margin) {
            return 0.0;
        }
        step = Math.max(step, yOffset);
        return mc.level.noCollision(mc.player, box.move(0.0, step, 0.0)) ? step : 0.0;
    }

    public static double getCobwebTopY(AABB box, double yOffset) {
        if (mc.level == null) return Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        int top = Mth.floor(box.maxY + yOffset);

        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
            for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                for (int y = Mth.floor(box.minY); y <= top; y++) {
                    if (mc.level.getBlockState(mutable.set(x, y, z)).is(Blocks.COBWEB)) {
                        maxY = Math.max(maxY, y + 1.0);
                    }
                }
            }
        }
        return maxY;
    }

    public static double clampFallInWeb(double yMotion, double[] dir, double speed, Vec3 stuckVel) {
        if (yMotion <= 0.0 || mc.player == null || mc.level == null) {
            return yMotion;
        }
        AABB movedBox = mc.player.getBoundingBox().move(dir[0] * speed, 0.0, dir[1] * speed);
        double cobwebTop = getCobwebTopY(movedBox, yMotion) - 0.001 - movedBox.minY;
        if (cobwebTop >= yMotion) {
            return yMotion;
        }
        return cobwebTop >= -stuckVel.y ? cobwebTop : Math.min(yMotion, stuckVel.y);
    }

    public static double checkYCollision(double targetY, double fallbackY) {
        if (targetY >= fallbackY || mc.player == null || mc.level == null) {
            return targetY;
        }
        return mc.level.noCollision(mc.player, mc.player.getBoundingBox().move(0.0, targetY, 0.0)) ? targetY : fallbackY;
    }

    public static double solveBudgetSpeed(double[] dir, double half, double budget, Vec3 stuckVel) {
        double absX = Math.abs(dir[0]);
        double absZ = Math.abs(dir[1]);
        double xBound = Math.max(0.0, half + Math.signum(dir[0]) * stuckVel.x);
        double zBound = Math.max(0.0, half + Math.signum(dir[1]) * stuckVel.z);

        double minBound = Math.min((xBound + budget) / absX, (zBound + budget) / absZ);
        if (minBound * absX > xBound || minBound * absZ > zBound) {
            double dot = absX * xBound + absZ * zBound;
            double discriminant = dot * dot - xBound * xBound - zBound * zBound + budget * budget;
            return dot + Math.sqrt(Math.max(0.0, discriminant));
        }
        return minBound;
    }
}