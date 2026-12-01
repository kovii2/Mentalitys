package cr7.mentality.kitty.module.impl.combat.crystalaura;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;

public record PlaceData(BlockPos pos, Direction face, double damage, RotationData rotation, Action action, Entity entity, BlockPos checkPos) {}