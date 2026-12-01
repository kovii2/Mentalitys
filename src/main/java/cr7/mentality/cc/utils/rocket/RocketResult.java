package cr7.mentality.cc.utils.rocket;

import net.minecraft.world.phys.Vec3;

public record RocketResult(
        Vec3 velocity,
        Vec3 movement,
        Vec3 centre,
        Vec3 min,
        Vec3 max,
        boolean aligned
) {}