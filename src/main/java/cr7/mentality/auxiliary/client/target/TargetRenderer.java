package cr7.mentality.auxiliary.client.target;

import cr7.mentality.kitty.module.impl.render.TargetESP;
import net.minecraft.world.entity.LivingEntity;

public final class TargetRenderer {
    public static final TargetRenderer INSTANCE = new TargetRenderer();

    private final ImageTargetRenderer marker = new ImageTargetRenderer();
    private final GhostTargetRenderer ghost = new GhostTargetRenderer();
    private final CircleTargetRenderer circle = new CircleTargetRenderer();
    private final CubesTargetRenderer cubes = new CubesTargetRenderer();
    private final CyndereTargetRenderer cyndere = new CyndereTargetRenderer();

    public void render(TargetESP module, LivingEntity target, float tickDelta, boolean staticPos) {
        if (module == null) return;

        boolean isMarker = module.getMode().is("Marker");
        boolean isGhosts = module.getMode().is("Ghosts");
        boolean isCircle = module.getMode().is("Circle");
        boolean isCyndere = module.getMode().is("Cyndere");
        boolean isCubes = module.getMode().is("Cube");

        int color = module.getColor();

        this.marker.render(isMarker ? target : null, tickDelta, color);
        this.ghost.render(isGhosts ? target : null, tickDelta, color, staticPos);
        this.circle.render(isCircle ? target : null, tickDelta, color);
        this.cyndere.render(isCyndere ? target : null, tickDelta, color);
        this.cubes.render(isCubes ? target : null, tickDelta, color);
    }

    public boolean hasActive() {
        return this.marker.hasActive()
                || this.ghost.hasActive()
                || this.circle.hasActive()
                || this.cubes.hasActive()
                || this.cyndere.hasActive();
    }

    public void release() {
        this.marker.release();
        this.ghost.reset();
        this.circle.reset();
        this.cubes.release();
        this.cyndere.release();
    }
}