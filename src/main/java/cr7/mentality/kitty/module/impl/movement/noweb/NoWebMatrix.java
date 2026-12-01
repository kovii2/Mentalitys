package cr7.mentality.kitty.module.impl.movement.noweb;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.EntityMoveEvent;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.kitty.module.impl.movement.NoWeb;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;


public class NoWebMatrix extends Choice {

    public final CheckBox legacy117 = checkbox("1.17.1", false);

    public record MatrixPreset(double groundHorizontal, double airborneHorizontal, double descendHorizontal, double ascend, double descend, double idleAscend, double idleDescend) {}
    private static final MatrixPreset PRESET_1_17 = new MatrixPreset(0.078, 0.058, 0.056, 0.046, 0.054, 0.0499, 0.072);
    private static final MatrixPreset PRESET_1_18 = new MatrixPreset(0.115, 0.1, 0.068, 0.058, 0.064, 0.068, 0.085);

    private boolean jump;
    private boolean shift;
    private boolean inWeb;

    public NoWebMatrix() {
        super("Matrix");
    }

    @Override
    public void onEvent(Event event) {
        if (mc.player == null || mc.level == null) return;

        if (event instanceof PlayerInputEvent input) {
            this.jump = input.isJump();
            this.shift = input.isShift();
            this.inWeb = NoWeb.isInCobweb();

            if (this.inWeb) {
                input.setJump(false);
            }
        }

        if (event instanceof EntityMoveEvent move) {
            if (!this.inWeb) return;

            MatrixPreset preset = legacy117.getValue() ? PRESET_1_17 : PRESET_1_18;
            move.setMovement(calculateMatrixMotion(preset));
            this.inWeb = false;
        }
    }

    private Vec3 calculateMatrixMotion(MatrixPreset preset) {
        double[] dir = NoWeb.getMovementDirection();
        boolean moving = dir[0] != 0.0 || dir[1] != 0.0;

        double speed = 0.0;
        if (moving) {
            if (!this.shift) {
                speed = !mc.player.onGround() ? preset.airborneHorizontal() : preset.groundHorizontal();
            } else {
                speed = preset.descendHorizontal();
            }
        }

        AABB box = moving ? NoWeb.getCollisionBox(dir, speed, this.jump, this.shift) : null;
        boolean blocked = !moving || box != null;

        double asc = blocked ? preset.idleAscend() : preset.ascend();
        double desc = blocked ? preset.idleDescend() : preset.descend();
        double yMotion = this.jump ? asc : (this.shift ? -desc : 0.0);

        double stepUp = (box != null && yMotion > 0.0 && !mc.player.onGround())
                ? NoWeb.calculateStepUp(box, yMotion, 0.015) : 0.0;

        if (stepUp > 0.0) {
            yMotion = stepUp;
        } else if (blocked) {
            speed = 0.0;
        }

        return new Vec3(dir[0] * speed, yMotion, dir[1] * speed);
    }
}