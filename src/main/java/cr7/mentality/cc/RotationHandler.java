package cr7.mentality.cc;

import cr7.mentality.IMinecraft;
import cr7.mentality.cc.utils.CorrectionMode;
import cr7.mentality.cc.utils.MovementCorrection;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.kitty.module.impl.movement.MoveFix;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class RotationHandler implements IMinecraft {
    private static final float MOUSE_TURN_SCALE = 0.15F;

    public enum State {
        IDLE,
        ACTIVE,
        DISENGAGING_SMOOTH
    }

    public enum Priority {
        MIN(0),
        LOW(25),
        NORMAL(50),
        HIGH(100),
        HIGHEST(200);

        private final int level;
        Priority(int level) {
            this.level = level;
        }
        public int getLevel() {
            return level;
        }
    }

    @Getter private static State state = State.IDLE;
    @Getter private static int currentPriority = Priority.MIN.getLevel();

    @Getter private static float freeYaw;
    @Getter private static float freePitch;
    private static boolean hasLastAngle;

    @Getter private static float serverYaw;
    @Getter private static float serverPitch;

    private static float lastYaw;
    private static float lastPitch;
    private static float lastHeadYaw;
    private static float lastBodyYaw;

    @Getter @Setter private static String moveCorrection = "Default";
    @Getter @Setter private static LivingEntity targetEntity = null;

    public RotationHandler() {
        EventManager.register(this);
    }

    public static boolean isActive() {
        return state != State.IDLE;
    }

    @EventTarget
    public static void onPlayerTick(LocalPlayer player) {
        if (player == null) {
            clear();
            return;
        }

        if (state == State.DISENGAGING_SMOOTH) {
            float deltaYaw = Mth.wrapDegrees(freeYaw - serverYaw);
            float deltaPitch = freePitch - serverPitch;

            if (Math.abs(deltaYaw) < 2.0F && Math.abs(deltaPitch) < 2.0F) {
                clear();
            } else {
                rememberRenderAngles(player);
                serverYaw += deltaYaw * 0.45F;
                serverPitch = Mth.clamp(serverPitch + deltaPitch * 0.45F, -90.0F, 90.0F);

                applyAnglesToPlayer(player, serverYaw, serverPitch);
            }
        }
    }

    public final Vec3 toVector() {
        return getRotate().toVector();
    }

    public static boolean apply(float yawDelta, float pitchDelta) {
        return apply(yawDelta, pitchDelta, Priority.MIN.getLevel());
    }

    public static boolean apply(float yawDelta, float pitchDelta, Priority priority) {
        return apply(yawDelta, pitchDelta, priority.getLevel());
    }

    public static boolean apply(float yawDelta, float pitchDelta, int priority) {
        LocalPlayer player = mc.player;
        if (player == null) return false;

        if (isActive() && priority < currentPriority) {
            return false;
        }

        currentPriority = priority;

        if (state == State.IDLE) {
            freeYaw = player.getYRot();
            freePitch = player.getXRot();
            serverYaw = player.getYRot();
            serverPitch = player.getXRot();
        }
        state = State.ACTIVE;

        rememberRenderAngles(player);

        serverYaw = serverYaw + yawDelta;
        serverPitch = Mth.clamp(serverPitch + pitchDelta, -90.0F, 90.0F);

        applyAnglesToPlayer(player, serverYaw, serverPitch);
        return true;
    }

    public static boolean setRotation(Angle angle) {
        return angle != null && setRotation(angle.getYaw(), angle.getPitch(), Priority.MIN.getLevel());
    }

    public static boolean setRotation(Angle angle, Priority priority) {
        return angle != null && setRotation(angle.getYaw(), angle.getPitch(), priority.getLevel());
    }

    public static boolean setRotation(Angle angle, int priority) {
        return angle != null && setRotation(angle.getYaw(), angle.getPitch(), priority);
    }

    public static boolean lookAt(Vec3 targetVec) {
        return setRotation(Angle.fromVec(targetVec));
    }

    public static boolean lookAt(Vec3 targetVec, Priority priority) {
        return setRotation(Angle.fromVec(targetVec), priority);
    }

    public static boolean lookAt(Vec3 targetVec, float minPitch, float maxPitch) {
        return setRotation(Angle.fromVec(targetVec).clampPitch(minPitch, maxPitch));
    }

    public static boolean lookAt(Vec3 targetVec, float minPitch, float maxPitch, Priority priority) {
        return setRotation(Angle.fromVec(targetVec).clampPitch(minPitch, maxPitch), priority);
    }

    public static boolean setRotation(float yaw, float pitch, int priority, String correction, LivingEntity target) {
        moveCorrection = correction;
        targetEntity = target;
        return setRotation(yaw, pitch, priority);
    }

    public static boolean setRotation(float yaw, float pitch) {
        return setRotation(yaw, pitch, Priority.MIN.getLevel());
    }

    public static boolean setRotation(float yaw, float pitch, Priority priority) {
        return setRotation(yaw, pitch, priority.getLevel());
    }

    public static boolean setRotation(float yaw, float pitch, int priority) {
        LocalPlayer player = mc.player;
        if (player == null) return false;

        if (isActive() && priority < currentPriority) {
            return false;
        }

        currentPriority = priority;

        if (state == State.IDLE) {
            freeYaw = player.getYRot();
            freePitch = player.getXRot();
            serverYaw = player.getYRot();
            serverPitch = player.getXRot();
        }
        state = State.ACTIVE;

        float targetPitch = Mth.clamp(pitch, -90.0F, 90.0F);
        float deltaYaw = Mth.wrapDegrees(yaw - serverYaw);
        float deltaPitch = targetPitch - serverPitch;

        double sens = mc.options.sensitivity().get() * 0.6D + 0.2D;
        double gcdStep = sens * sens * sens * 1.2D;
        if (gcdStep >= 1.0E-4D) {
            deltaYaw = (float) (Math.round((double) deltaYaw / gcdStep) * gcdStep);
            deltaPitch = (float) (Math.round((double) deltaPitch / gcdStep) * gcdStep);
        }

        apply(deltaYaw, deltaPitch, priority);
        return true;
    }

    public static void syncFreeLook(float yaw, float pitch) {
        freeYaw = yaw;
        freePitch = pitch;
    }

    public static boolean onMouseTurn(double yawInput, double pitchInput) {
        if (!isActive()) return false;

        boolean isClient = "Client".equalsIgnoreCase(moveCorrection);
        if (!isClient && "Default".equalsIgnoreCase(moveCorrection)) {
            if (MoveFix.INSTANCE != null && MoveFix.INSTANCE.mode.getValue() == CorrectionMode.CLIENT) {
                isClient = true;
            }
        }

        if (isClient) {
            return false;
        }

        freeYaw += (float) yawInput * MOUSE_TURN_SCALE;
        freePitch = Mth.clamp(freePitch + (float) pitchInput * MOUSE_TURN_SCALE, -90.0F, 90.0F);
        return true;
    }

    public static void applyRenderInterpolation() {
        if (!isActive() || !hasLastAngle) return;
        LocalPlayer player = mc.player;
        if (player == null) {
            hasLastAngle = false;
            return;
        }

        player.yRotO = lastYaw;
        player.xRotO = lastPitch;
        player.yHeadRotO = lastHeadYaw;
        player.yBodyRotO = lastBodyYaw;
    }

    public static void disengage(String mode) {
        if (state == State.IDLE) return;

        switch (mode.toLowerCase()) {
            case "instant", "camera" -> clear();
            case "sharp", "fast", "none" -> fasts();
            default -> state = State.DISENGAGING_SMOOTH;
        }
    }

    public static Angle getRotate() {
        if (!isActive()) {
            return Angle.fromPlayer();
        }
        return new Angle(serverYaw, serverPitch);
    }

    public static Angle getRotation() {
        return getRotate();
    }

    public static void fasts() {
        LocalPlayer player = mc.player;
        if (player != null) {
            serverYaw = freeYaw;
            serverPitch = freePitch;

            player.setYRot(freeYaw);
            player.setXRot(freePitch);
            player.yHeadRot = freeYaw;
            player.yBodyRot = freeYaw;

            player.yRotO = freeYaw;
            player.xRotO = freePitch;
            player.yHeadRotO = freeYaw;
            player.yBodyRotO = freeYaw;
        }
        clear();
    }

    public static void clear() {
        LocalPlayer player = mc.player;
        state = State.IDLE;
        hasLastAngle = false;
        currentPriority = Priority.MIN.getLevel();
        moveCorrection = "Default";
        targetEntity = null;

        if (player != null) {
            serverYaw = player.getYRot();
            serverPitch = player.getXRot();
            freeYaw = player.getYRot();
            freePitch = player.getXRot();
        }
    }

    private static void applyAnglesToPlayer(LocalPlayer player, float yaw, float pitch) {
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yHeadRot = yaw;
        player.yBodyRot = yaw;
    }

    private static void rememberRenderAngles(LocalPlayer player) {
        lastYaw = player.getYRot();
        lastPitch = player.getXRot();
        lastHeadYaw = player.yHeadRot;
        lastBodyYaw = player.yBodyRot;
        hasLastAngle = true;
    }
}