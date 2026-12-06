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
    public final ChoiceSetting mode = choiceSetting("Mode",
            new NoWebCollision(),
            new NoWebVelocity()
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

    public static Direction getDirectionToBlock(BlockPos pos) {
        if (mc.player == null) return Direction.UP;
        Vec3 eye = mc.player.getEyePosition();
        if (eye.y >= pos.getY() + 1) return Direction.UP;
        if (eye.y <= pos.getY()) return Direction.DOWN;
        if (eye.x <= pos.getX()) return Direction.WEST;
        if (eye.x >= pos.getX() + 1) return Direction.EAST;
        return eye.z <= pos.getZ() ? Direction.NORTH : Direction.SOUTH;
    }



}