package cr7.mentality.auxiliary.render.world.module.cw;

public final class FogClock {
    public long previous;
    public double seconds;
    public boolean started;

    public float advance(long now, boolean paused) {
        if (this.started && !paused) {
            this.seconds = this.seconds + Math.clamp((now - this.previous) / 1.0E9, 0.0, 0.1);
        }

        this.previous = now;
        this.started = true;
        return (float)this.seconds;
    }

    public void suspend() {
        this.started = false;
    }

    public void reset() {
        this.suspend();
        this.seconds = 0.0;
    }
}
