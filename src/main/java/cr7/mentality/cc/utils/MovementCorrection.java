package cr7.mentality.cc.utils;

import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec2;

public final class MovementCorrection implements IMinecraft {

    public static void handleInput(PlayerInputEvent event, CorrectionMode mode, LivingEntity target) {
        if (!RotationHandler.isActive() || mc.player == null || mode == null || mode == CorrectionMode.STRICT) {
            return;
        }

        LocalPlayer player = mc.player;
        float serverYaw = RotationHandler.getServerYaw();
        float clientYaw = RotationHandler.getFreeYaw();

        float forward = getForward(event);
        float strafe = getStrafe(event);

        if (forward == 0.0F && strafe == 0.0F) {
            return;
        }

        switch (mode) {
            case SILENT -> MoveUtility.fixMovement(event,RotationHandler.getFreeYaw());
            case CLIENT -> applyClient(player, serverYaw, RotationHandler.getServerPitch());
            case TARGET -> applyTarget(event, forward, strafe, player, target, serverYaw);
        }
    }

    private static void applySilent(PlayerInputEvent event, float forward, float strafe, float serverYaw, float clientYaw) {
        double delta = Math.toRadians(Mth.wrapDegrees(serverYaw - clientYaw));
        float cos = (float) Math.cos(delta);
        float sin = (float) Math.sin(delta);

        float newForward = forward * cos - strafe * sin;
        float newStrafe  = strafe * cos + forward * sin;

        event.setForward(newForward > 0.3F);
        event.setBackward(newForward < -0.3F);
        event.setLeft(newStrafe > 0.3F);
        event.setRight(newStrafe < -0.3F);

        Vec2 vec = new Vec2(newStrafe, newForward);
        if (event.isShift()) {
            vec = vec.scale(0.3F);
        }
        event.setMoveVector(vec);
    }

    private static void applyStrict(PlayerInputEvent event, float forward, float strafe, float serverYaw, float clientYaw) {
        float intendedAngle = getMoveAngle(clientYaw, forward, strafe);

        float bestForward = 0.0F;
        float bestStrafe = 0.0F;
        float minDifference = Float.MAX_VALUE;

        for (float testF = -1.0F; testF <= 1.0F; testF += 1.0F) {
            for (float testS = -1.0F; testS <= 1.0F; testS += 1.0F) {
                if (testF == 0.0F && testS == 0.0F) continue;

                float testAngle = getMoveAngle(serverYaw, testF, testS);
                float difference = Math.abs(Mth.wrapDegrees(intendedAngle - testAngle));

                if (difference < minDifference) {
                    minDifference = difference;
                    bestForward = testF;
                    bestStrafe = testS;
                }
            }
        }

        applyDiscreteKeys(event, bestForward, bestStrafe);
    }

    private static void applyClient(LocalPlayer player, float serverYaw, float serverPitch) {
        RotationHandler.syncFreeLook(serverYaw, serverPitch);
        player.setYRot(serverYaw);
        player.setXRot(serverPitch);
        player.yHeadRot = serverYaw;
        player.yBodyRot = serverYaw;
    }

    private static void applyTarget(PlayerInputEvent event, float forward, float strafe, LocalPlayer player, LivingEntity target, float serverYaw) {
        if (target == null) {
            applyStrict(event, forward, strafe, serverYaw, RotationHandler.getFreeYaw());
            return;
        }

        double deltaX = target.getX() - player.getX();
        double deltaZ = target.getZ() - player.getZ();
        float angleToTarget = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F);

        float bestForward = 0.0F;
        float bestStrafe = 0.0F;
        float minDifference = Float.MAX_VALUE;

        for (float testF = -1.0F; testF <= 1.0F; testF += 1.0F) {
            for (float testS = -1.0F; testS <= 1.0F; testS += 1.0F) {
                if (testF == 0.0F && testS == 0.0F) continue;

                float moveAngle = getMoveAngle(serverYaw, testF, testS);
                float difference = Math.abs(Mth.wrapDegrees(angleToTarget - moveAngle));

                if (difference < minDifference) {
                    minDifference = difference;
                    bestForward = testF;
                    bestStrafe = testS;
                }
            }
        }

        applyDiscreteKeys(event, bestForward, bestStrafe);
    }

    public static float getMoveAngle(float yaw, float forward, float strafe) {
        if (forward == 0.0F && strafe == 0.0F) return yaw;

        float angle = yaw;
        if (forward > 0.0F) {
            if (strafe > 0.0F) angle -= 45.0F;
            else if (strafe < 0.0F) angle += 45.0F;
        } else if (forward < 0.0F) {
            if (strafe > 0.0F) angle -= 135.0F;
            else if (strafe < 0.0F) angle += 135.0F;
            else angle += 180.0F;
        } else {
            if (strafe > 0.0F) angle -= 90.0F;
            else if (strafe < 0.0F) angle += 90.0F;
        }
        return Mth.wrapDegrees(angle);
    }

    private static void applyDiscreteKeys(PlayerInputEvent event, float bestForward, float bestStrafe) {
        event.setForward(bestForward > 0.0F);
        event.setBackward(bestForward < 0.0F);
        event.setLeft(bestStrafe > 0.0F);
        event.setRight(bestStrafe < 0.0F);
    }

    private static float getForward(PlayerInputEvent event) {
        if (event.getMoveVector() != null && event.getMoveVector().y != 0.0F) {
            return event.getMoveVector().y > 0 ? 1.0F : -1.0F;
        }
        return (event.isForward() ? 1.0F : 0.0F) - (event.isBackward() ? 1.0F : 0.0F);
    }

    private static float getStrafe(PlayerInputEvent event) {
        if (event.getMoveVector() != null && event.getMoveVector().x != 0.0F) {
            return event.getMoveVector().x > 0 ? 1.0F : -1.0F;
        }
        return (event.isLeft() ? 1.0F : 0.0F) - (event.isRight() ? 1.0F : 0.0F);
    }
}