package cr7.mentality.enjoy.mixin.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.kitty.module.impl.utility.Optimizer;


@Mixin(ParticleEngine.class)
public abstract class ParticleCullMixin {

    @Inject(method = "createParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("HEAD"), cancellable = true)
    private void onCreateParticle(ParticleOptions options, double x, double y, double z, double xa, double ya, double za, CallbackInfoReturnable<Particle> cir) {
        if (!Optimizer.isParticleCullActive()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        double dx = mc.player.getX() - x;
        double dy = mc.player.getY() - y;
        double dz = mc.player.getZ() - z;
        double distSq = dx * dx + dy * dy + dz * dz;

        double maxDist = Optimizer.INSTANCE.getParticleDist().getValue();
        if (distSq > maxDist * maxDist) {
            cir.setReturnValue(null);
        }
    }
}