package cr7.mentality.auxiliary.player;

import lombok.experimental.UtilityClass;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import cr7.mentality.IMinecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;


@UtilityClass
public final class MaceUtility implements IMinecraft {

    public static boolean canMace(LocalPlayer player) {
        return InventoryUtil.hasItems(player, Items.MACE.getDefaultInstance()) || InventoryUtil.find(Items.MACE,0,9) != -1 || InventoryUtil.find(Items.MACE,9,36) != -1;
    }

    public static boolean shouldMace(LocalPlayer player, LivingEntity target) {
        if (player == null || target == null) return false;

        if (player.onGround() || player.getDeltaMovement().y >= 0 || player.getY() <= target.getY()) {
            return false;
        }

        if (player.fallDistance < 1.0f) {
            return false;
        }

        if (player.getCooldowns().isOnCooldown(Items.MACE.getDefaultInstance())) {
            return false;
        }

        return canMace(player);
    }

    public static void performMaceAttack(LocalPlayer player, Runnable attackAction) {
        if (player == null) return;

        if (player.getMainHandItem().is(Items.MACE)) {
            attackAction.run();
            return;
        }

        int hotbarSlot = InventoryUtil.find(Items.MACE,0,9);
        int invSlot = InventoryUtil.find(Items.MACE,9,36) ;

        if (hotbarSlot != -1) {
            int oldSlot = player.getInventory().getSelectedSlot();

            player.getInventory().setSelectedSlot(hotbarSlot);
            if (mc.getConnection() != null) {
                mc.getConnection().send(new ServerboundSetCarriedItemPacket(hotbarSlot));
            }

            attackAction.run();

            player.getInventory().setSelectedSlot(oldSlot);
            if (mc.getConnection() != null) {
                mc.getConnection().send(new ServerboundSetCarriedItemPacket(oldSlot));
            }
        } else if (invSlot != -1 && mc.gameMode != null) {
            int currentSlot = player.getInventory().getSelectedSlot();
            int containerId = player.inventoryMenu.containerId;

            mc.gameMode.handleContainerInput(containerId, invSlot, currentSlot, ContainerInput.SWAP, player);

            attackAction.run();

            mc.gameMode.handleContainerInput(containerId, invSlot, currentSlot, ContainerInput.SWAP, player);
        } else {
            attackAction.run();
        }
    }

    public static Optional<Vec3> predictLandingPos(LocalPlayer player, Level world) {
        if (world == null || player == null || player.onGround()) {
            return Optional.empty();
        }
        if (player.getAbilities().flying || player.isFallFlying() || player.isPassenger() || player.onClimbable()) {
            return Optional.empty();
        }
        if (player.hasEffect(MobEffects.LEVITATION)) {
            return Optional.empty();
        }
        if (player.isInWater() || player.isInLava()) {
            return Optional.empty();
        }

        double gravity = 0.08;
        if (player.getAttribute(Attributes.GRAVITY) != null) {
            gravity = player.getAttributeValue(Attributes.GRAVITY);
        }

        AABB baseBox = player.getBoundingBox();
        double ox = 0.0, oy = 0.0, oz = 0.0;
        Vec3 velocity = player.getDeltaMovement();

        for (int tick = 0; tick < 400; tick++) {
            double vx = velocity.x * 0.98;
            double vy = (velocity.y - gravity) * 0.98;
            double vz = velocity.z * 0.98;
            Vec3 step = new Vec3(vx, vy, vz);

            AABB simBox = baseBox.move(ox, oy, oz);
            Vec3 allowed = adjustMovementForCollisions(player, world, step, simBox);

            if (step.y < -0.0001 && allowed.y > step.y + 0.0001) {
                return Optional.of(player.position().add(ox + allowed.x, oy + allowed.y, oz + allowed.z));
            }

            ox += allowed.x;
            oy += allowed.y;
            oz += allowed.z;

            if (containsFluid(world, baseBox.move(ox, oy, oz))) {
                return Optional.of(player.position().add(ox, oy, oz));
            }

            if (Math.abs(allowed.x - step.x) > 0.0001) vx = 0.0;
            if (Math.abs(allowed.y - step.y) > 0.0001) vy = 0.0;
            if (Math.abs(allowed.z - step.z) > 0.0001) vz = 0.0;

            velocity = new Vec3(vx, vy, vz);

            if (velocity.lengthSqr() < 1e-12 && step.y >= -0.0001) {
                break;
            }
        }

        return Optional.empty();
    }

    public static boolean willLandInHazard() {
        if (mc.level == null || mc.player == null) return false;
        LocalPlayer player = mc.player;

        double gravity = 0.08;
        if (player.getAttribute(Attributes.GRAVITY) != null) {
            gravity = player.getAttributeValue(Attributes.GRAVITY);
        }

        double offsetY = 0.0;
        Vec3 velocity = player.getDeltaMovement();

        for (int tick = 0; tick < 2; tick++) {
            double nextVy = (velocity.y - gravity) * 0.98;
            Vec3 step = new Vec3(0.0, nextVy, 0.0);
            AABB box = player.getBoundingBox().move(0.0, offsetY, 0.0);

            Vec3 allowed = adjustMovementForCollisions(player, mc.level, step, box);

            if (nextVy < 0.0 && isHazardBlock(mc.level, box.move(allowed.x, allowed.y, allowed.z))) {
                return true;
            }

            offsetY += allowed.y;
            velocity = new Vec3(velocity.x, allowed.y, velocity.z);
        }

        return false;
    }

    private static Vec3 adjustMovementForCollisions(LocalPlayer player, Level world, Vec3 movement, AABB box) {
        List<VoxelShape> collisions = new ArrayList<>();
        for (VoxelShape shape : world.getBlockCollisions(player, box.expandTowards(movement))) {
            collisions.add(shape);
        }
        return Entity.collideBoundingBox(player, movement, box, world, collisions);
    }

    private static boolean containsFluid(Level world, AABB box) {
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            FluidState fluid = world.getFluidState(pos);
            if (!fluid.isEmpty() && (fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHazardBlock(Level world, AABB box) {
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = world.getBlockState(pos);
            if (state.is(Blocks.COBWEB) || state.is(Blocks.SWEET_BERRY_BUSH)) {
                return true;
            }
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty() && (fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA))) {
                return true;
            }
        }
        return false;
    }
}