package cr7.mentality.auxiliary.player;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;

import static cr7.mentality.IMinecraft.mc;


public final class MoveUtility {

    public static boolean isMoving() {
        if (mc.player == null) return false;
        Vec2 moveVector = mc.player.input.getMoveVector();
        return moveVector.x != 0.0F || moveVector.y != 0.0F;
    }

    public static void setSpeed(double speed) {
        if (mc.player == null) return;

        if (!isMoving()) {
            mc.player.setDeltaMovement(0.0, mc.player.getDeltaMovement().y, 0.0);
            return;
        }

        double yaw = getDirection();
        mc.player.setDeltaMovement(-Math.sin(yaw) * speed, mc.player.getDeltaMovement().y, Math.cos(yaw) * speed);
    }

    public static double getDirection() {
        if (mc.player == null) return 0.0;

        float rotationYaw = mc.player.getYRot();
        Vec2 moveVector = mc.player.input.getMoveVector();
        float forward = moveVector.y;
        float strafe = moveVector.x;

        return direction(rotationYaw, forward, strafe);
    }

    public static void fixMovement(PlayerInputEvent event, float targetYaw) {
        if (mc.player == null) return;

        Vec2 moveVec = event.getMoveVector();
        float forward = moveVec.y;
        float strafe = moveVec.x;

        if (forward == 0.0F && strafe == 0.0F) return;

        double angle = Mth.wrapDegrees((float) Math.toDegrees(direction(targetYaw, forward, strafe)));
        float serverYaw = RotationHandler.isActive() ? RotationHandler.getServerYaw() : mc.player.getYRot();

        float closestForward = 0.0F, closestStrafe = 0.0F;
        double closestDiff = Double.MAX_VALUE;

        for (float predF = -1.0F; predF <= 1.0F; predF += 1.0F) {
            for (float predS = -1.0F; predS <= 1.0F; predS += 1.0F) {
                if (predS == 0.0F && predF == 0.0F) continue;
                double predAngle = Mth.wrapDegrees((float) Math.toDegrees(direction(serverYaw, predF, predS)));
                double diff = Math.abs(angle - predAngle);
                if (diff < closestDiff) {
                    closestDiff = diff;
                    closestForward = predF;
                    closestStrafe = predS;
                }
            }
        }

        event.setMoveVector(new Vec2(closestStrafe, closestForward));
        Input in = event.getKeyPresses();
        event.setKeyPresses(new Input(
                closestForward > 0.0F, closestForward < 0.0F,
                closestStrafe > 0.0F, closestStrafe < 0.0F,
                in.jump(), in.shift(), in.sprint()
        ));
    }

    private static double direction(float yaw, double forward, double strafe) {
        if (forward < 0.0D) yaw += 180.0F;
        float f = 1.0F;
        if (forward < 0.0D) f = -0.5F;
        else if (forward > 0.0D) f = 0.5F;

        if (strafe > 0.0D) yaw -= 90.0F * f;
        if (strafe < 0.0D) yaw += 90.0F * f;
        return Math.toRadians(yaw);
    }
}