package cr7.mentality.enjoy.event.list;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import cr7.mentality.enjoy.event.Event;


@Getter
@Setter
public final class PlayerInputEvent extends Event {
    private final KeyboardInput keyboardInput;
    private Vec2 moveVector;
    private Input keyPresses;
    @Getter
    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;
    private boolean jump;
    private boolean shift;
    private boolean sprint;

    public PlayerInputEvent(KeyboardInput keyboardInput, Input keyPresses, Vec2 moveVector) {
        this.keyboardInput = keyboardInput;
        this.keyPresses = keyPresses;
        this.moveVector = moveVector;
        if (keyPresses != null) {
            this.forward = keyPresses.forward();
            this.backward = keyPresses.backward();
            this.left = keyPresses.left();
            this.right = keyPresses.right();
            this.jump = keyPresses.jump();
            this.shift = keyPresses.shift();
            this.sprint = keyPresses.sprint();
        }
    }

    public void setForward(boolean forward) {
        this.forward = forward;
        syncKeyPressesAndVector();
    }

    public void setBackward(boolean backward) {
        this.backward = backward;
        syncKeyPressesAndVector();
    }

    public void setLeft(boolean left) {
        this.left = left;
        syncKeyPressesAndVector();
    }

    public void setRight(boolean right) {
        this.right = right;
        syncKeyPressesAndVector();
    }

    public void setJump(boolean jump) {
        this.jump = jump;
        syncKeyPressesAndVector();
    }

    public void setShift(boolean shift) {
        this.shift = shift;
        syncKeyPressesAndVector();
    }

    public void setSprint(boolean sprint) {
        this.sprint = sprint;
        syncKeyPressesAndVector();
    }

    public void setKeyPresses(Input keyPresses) {
        this.keyPresses = keyPresses;
        if (keyPresses != null) {
            this.forward = keyPresses.forward();
            this.backward = keyPresses.backward();
            this.left = keyPresses.left();
            this.right = keyPresses.right();
            this.jump = keyPresses.jump();
            this.shift = keyPresses.shift();
            this.sprint = keyPresses.sprint();
        }
    }

    private void syncKeyPressesAndVector() {
        this.keyPresses = new Input(forward, backward, left, right, jump, shift, sprint);
        float f = getImpulse(forward, backward);
        float l = getImpulse(left, right);
        Vec2 vec = new Vec2(l, f);
        if (shift) {
            vec = vec.scale(0.3F);
        }
        this.moveVector = vec;
    }

    private static float getImpulse(boolean positive, boolean negative) {
        if (positive == negative) return 0.0F;
        return positive ? 1.0F : -1.0F;
    }
}