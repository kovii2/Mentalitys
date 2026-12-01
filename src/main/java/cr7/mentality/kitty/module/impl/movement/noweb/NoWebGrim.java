package cr7.mentality.kitty.module.impl.movement.noweb;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.EntityMoveEvent;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.kitty.module.impl.movement.NoWeb;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class NoWebGrim extends Choice {

    private boolean jump;
    private boolean shift;
    private boolean inWeb;
    private Vec3 stuckVelocity = Vec3.ZERO;

    public record Preset(double half, double above, double below, double budget) {}
    private static final Preset PRESET = new Preset(0.15, 0.0599, 0.1599, 0.0108);

    public NoWebGrim() {
        super("Grim");
    }

    @Override
    public void onEvent(Event event) {
        if (mc.player == null || mc.level == null) return;

        if (event instanceof PlayerInputEvent input) {
            this.jump = input.isJump();
            this.shift = input.isShift();
            this.inWeb = NoWeb.isInCobweb();

            if (this.inWeb) {
                this.stuckVelocity = mc.player.getDeltaMovement().multiply(NoWeb.WEB_FACTOR);
                input.setJump(false);
            }
        }

        if (event instanceof EntityMoveEvent move) {
            if (!this.inWeb) return;

            Vec3 calculated = calculateGrimMotion(PRESET);
            this.inWeb = false;
            move.setMovement(calculated);
        }
    }

    private Vec3 calculateGrimMotion(Preset preset) {
        double[] dir = NoWeb.getMovementDirection();
        boolean moving = dir[0] != 0.0 || dir[1] != 0.0;

        double maxUp = this.stuckVelocity.y + preset.above();
        double maxDown = this.stuckVelocity.y - preset.below();
        double speed = moving ? NoWeb.solveBudgetSpeed(dir, preset.half(), preset.budget(), this.stuckVelocity) : 0.0;

        AABB box = moving ? NoWeb.getCollisionBox(dir, speed, this.jump, this.shift) : null;
        boolean blocked = !moving || box != null;
        double budget = blocked ? preset.budget() : 0.0;

        double yMotion;
        if (!this.jump && !this.shift) {
            yMotion = Mth.clamp(0.0, maxDown, maxUp);
        } else {
            yMotion = this.jump ? (maxUp + budget) : -(budget - maxDown);
        }

        boolean inAir = !mc.player.onGround();
        double stepUp = (box != null && yMotion > 0.0 && inAir) ? NoWeb.calculateStepUp(box, yMotion, 0.0) : 0.0;

        if (stepUp > 0.0) {
            yMotion = stepUp;
            double diff = stepUp - maxUp;
            speed = NoWeb.solveBudgetSpeed(dir, preset.half(), Math.sqrt(Math.max(0.0, preset.budget() * preset.budget() - diff * diff)), this.stuckVelocity);
        } else {
            if (blocked) {
                speed = 0.0;
            }
            yMotion = NoWeb.checkYCollision(NoWeb.clampFallInWeb(yMotion, dir, speed, this.stuckVelocity), maxDown);
        }

        return new Vec3(dir[0] * speed, yMotion, dir[1] * speed);
    }
}