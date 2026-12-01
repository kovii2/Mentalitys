package cr7.mentality.auxiliary.render.world.particles;

import cr7.mentality.kitty.module.impl.render.WorldParticles;


public final class ParticleWorldRenderer {
    private final CubeParticleRenderer cubeRenderer = new CubeParticleRenderer();
    private final FireflyRenderer fireflyRenderer = new FireflyRenderer();

    public void render(WorldParticles module, float tickDelta) {
        if (module == null || !module.isState()) {
            release();
            return;
        }

        if (module.modes.isEnabled("Кубики")) {
            this.cubeRenderer.render(module, tickDelta);
        } else {
            this.cubeRenderer.release();
        }

        if (module.modes.isEnabled("Светлячки")) {
            this.fireflyRenderer.render(module);
        } else {
            this.fireflyRenderer.release();
        }
    }

    public void release() {
        this.cubeRenderer.release();
        this.fireflyRenderer.release();
    }
}