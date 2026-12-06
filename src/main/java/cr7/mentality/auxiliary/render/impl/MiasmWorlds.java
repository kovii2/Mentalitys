package cr7.mentality.auxiliary.render.impl;

import cr7.mentality.auxiliary.render.impl.module.*;
import cr7.mentality.kitty.module.impl.render.*;
import cr7.mentality.Client;
import cr7.mentality.auxiliary.render.impl.particles.ParticleWorldRenderer;

import java.util.ArrayList;
import java.util.List;

public final class MiasmWorlds {
    private static final List<AffectedWorlds> Affected = new ArrayList<>();

    private MiasmWorlds() {
    }

    public static void processed() {
        if (!Affected.isEmpty()) {
            return;
        }

        register(AffectedWorlds.lazy(
                () -> {
                    HitEffect hitEffect = Client.INSTANCE.moduleManager.getModule(HitEffect.class);
                    return (hitEffect != null && hitEffect.isEnabled() && hitEffect.hasActiveHits()) ? hitEffect : null;
                },
                () -> Client.INSTANCE.moduleManager.getModule(HitEffect.class).getRenderer(),
                (module, renderer, context) -> renderer.render(module, context.cameraRenderState()),
                HitEffectRenderer::release
        ));

        register(AffectedWorlds.lazy(
                () -> {
                    PopEffect popEffect = Client.INSTANCE.moduleManager.getModule(PopEffect.class);
                    return (popEffect != null && popEffect.isEnabled() && popEffect.hasActiveEffects()) ? popEffect : null;
                },
                () -> Client.INSTANCE.moduleManager.getModule(PopEffect.class).getRenderer(),
                (module, renderer, context) -> renderer.render(module, context.tickDelta()),
                r -> {}
        ));
        register(AffectedWorlds.lazy(
                () -> {
                    MotionBlur motionBlur = Client.INSTANCE.moduleManager.getModule(MotionBlur.class);
                    return (motionBlur != null && motionBlur.isEnabled()) ? motionBlur : null;
                },
                MotionBlurRenderer::new,
                (module, renderer, context) -> renderer.render(module),
                MotionBlurRenderer::release
        ));

        register(AffectedWorlds.lazy(
                () -> {
                    BlockHighlight blockOutline = Client.INSTANCE.moduleManager.getModule(BlockHighlight.class);
                    return (blockOutline != null && blockOutline.enables()) ? blockOutline : null;
                },
                BlockHighlightRenderer::new,
                (module, renderer, context) -> renderer.render(module, context.cameraRenderState()),
                BlockHighlightRenderer::release
        ));

        register(AffectedWorlds.lazy(
                () -> {
                    JumpCircles jump = Client.INSTANCE.moduleManager.getModule(JumpCircles.class);
                    return (jump != null && jump.hasActiveCircles()) ? jump : null;
                },
                JumpCircleRenderer::new,
                (module, renderer, context) -> renderer.render(module, context.cameraRenderState()),
                JumpCircleRenderer::release
        ));

        register(AffectedWorlds.lazy(
                () -> gate(Client.INSTANCE.moduleManager.getAmbience(), Ambience::usesPuddles),
                AmbienceRenderer::new,
                (feature, renderer, context) -> renderer.renderPuddles(feature, context.cameraRenderState()),
                AmbienceRenderer::release
        ));
        register(AffectedWorlds.lazy(
                () -> gate(Client.INSTANCE.moduleManager.getAmbience(), Ambience::usesLightning),
                AmbienceRenderer::new,
                (feature, renderer, context) -> renderer.renderLightning(feature, context.cameraRenderState()),
                AmbienceRenderer::release
        ));
        register(AffectedWorlds.lazy(
                () -> {
                    Chams chams = Client.INSTANCE.moduleManager.getModule(Chams.class);
                    return (chams != null && chams.isEnabled() && chams.getRenderer().hasEntities()) ? chams : null;
                },
                () -> Client.INSTANCE.moduleManager.getModule(Chams.class).getRenderer(),
                (module, renderer, context) -> renderer.render(module, context.cameraRenderState()),
                ChamsRenderer::release
        ));
        register(AffectedWorlds.lazy(
                () -> gate(Client.INSTANCE.moduleManager.getAmbience(), Ambience::usesVolumetricFog),
                AmbienceRenderer::new,
                (feature, renderer, context) -> renderer.renderVolumetricFog(feature, context.cameraRenderState()),
                AmbienceRenderer::release
        ));
        register(AffectedWorlds.lazy(
                () -> gate(Client.INSTANCE.moduleManager.getAmbience(), Ambience::usesSaturation),
                AmbienceRenderer::new,
                (feature, renderer, context) -> renderer.renderSaturation(feature),
                AmbienceRenderer::release
        ));
        register(AffectedWorlds.lazy(
                () -> gate(Client.INSTANCE.moduleManager.getAmbience(), Ambience::usesWinter),
                WinterRenderer::new,
                (feature, renderer, context) -> renderer.render(feature, context.cameraRenderState()),
                WinterRenderer::release
        ));

        register(AffectedWorlds.lazy(
                () -> {
                    GlowESP glow = GlowESP.INSTANCE;
                    boolean active = glow != null && (glow.isState() || glow.isEnabled());
                    return (active && glow.hasOutlines() && GlowRenderer.entityOutlineTarget != null) ? glow : null;
                },
                () -> GlowESP.INSTANCE.getRenderer(),
                (module, renderer, context) -> {
                    if (GlowRenderer.entityOutlineTarget != null) {
                        int color = renderer.getRenderColor(module);
                        renderer.render(module, GlowRenderer.entityOutlineTarget, color);
                    }
                },
                GlowRenderer::release
        ));

        register(AffectedWorlds.lazy(
                () -> {
                    WorldParticles particles = Client.INSTANCE.moduleManager.getModule(WorldParticles.class);
                    return (particles != null && particles.isState()) ? particles : null;
                },
                ParticleWorldRenderer::new,
                (module, renderer, context) -> renderer.render(module, context.tickDelta()),
                ParticleWorldRenderer::release
        ));
    }

    public static void register(AffectedWorlds effect) {
        Affected.add(effect);
    }

    public static void render(RendererWorldProvider context) {
        if (Affected.isEmpty()) {
            processed();
        }
        for (AffectedWorlds afffect : Affected) {
            if (afffect.active()) {
                afffect.render(context);
            } else {
                afffect.release();
            }
        }
    }

    private static <F> F gate(F module, java.util.function.Predicate<F> enabled) {
        return module != null && enabled.test(module) ? module : null;
    }
}