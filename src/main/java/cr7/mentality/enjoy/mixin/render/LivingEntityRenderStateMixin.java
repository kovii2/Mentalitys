package cr7.mentality.enjoy.mixin.render;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import cr7.mentality.auxiliary.render.world.module.IChamsState;


@Mixin(LivingEntityRenderState.class)
public class LivingEntityRenderStateMixin implements IChamsState {

    @Unique
    private boolean mentality$chams = false;

    @Unique
    private float mentality$transparencyAlpha = 1.0F;

    @Override
    public void mentality$setTransparencyAlpha(float alpha) {
        this.mentality$transparencyAlpha = alpha;
    }

    @Override
    public float mentality$getTransparencyAlpha() {
        return this.mentality$transparencyAlpha;
    }

    @Override
    public boolean mentality$isChams() {
        return this.mentality$chams;
    }

    @Override
    public void mentality$setChams(boolean chams) {
        this.mentality$chams = chams;
    }
}