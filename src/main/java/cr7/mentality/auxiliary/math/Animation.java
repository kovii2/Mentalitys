package cr7.mentality.auxiliary.math;

import lombok.Getter;
import lombok.Setter;


@Getter
public class Animation {
    private float value;
    @Setter
    private float target;
    private float speed;

    public Animation(float initialValue, float speed) {
        this.value = initialValue;
        this.target = initialValue;
        this.speed = speed;
    }

    private long lastUpdateNanos;
    private boolean clockStarted;


    public void update() {
        long now = System.nanoTime();
        if (!this.clockStarted) {
            this.clockStarted = true;
            this.lastUpdateNanos = now;
            this.value = MathUtil.lerp(this.value, this.target, this.speed);
        } else {
            float delta = (now - this.lastUpdateNanos) / 1.0E9F;
            this.lastUpdateNanos = now;
            if (delta <= 0.0F) return;
            delta = Math.min(delta, 0.1F);
            double remaining = Math.max(0.0D, 1.0D - this.speed);
            this.value += (this.target - this.value) * (1.0F - (float) Math.pow(remaining, delta * 60.0D));
        }
        if (Math.abs(this.target - this.value) < 0.0001F) {
            this.value = this.target;
        }
    }

    public void setValue(float value) {
        this.value = value;
        this.target = value;
    }

    public boolean isFinished() {
        return Math.abs(this.target - this.value) < 0.0001F;
    }
}