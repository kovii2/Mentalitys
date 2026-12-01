package cr7.mentality.cc.utils.rocket;

import net.minecraft.world.phys.Vec3;

public record RocketInput(
        Vec3 start,
        Vec3 look,
        Vec3 lastLook,
        float pitch,
        double gravity,
        boolean slowFalling,
        int rockets,
        double residualCap,
        double horizontalExtra,
        double verticalExtra,
        double movementThreshold,
        boolean legacyTrig,
        boolean legacySlowGravity,
        boolean modernClamp,
        boolean hardEntity
) {}