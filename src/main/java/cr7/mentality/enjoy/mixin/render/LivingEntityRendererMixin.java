package cr7.mentality.enjoy.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.auxiliary.render.state.IChamsState;
import cr7.mentality.kitty.module.impl.render.Chams;
import cr7.mentality.kitty.module.impl.render.EntityTransparency;
import cr7.mentality.kitty.module.impl.render.GlowESP;
import cr7.mentality.kitty.module.impl.render.cosmetic.PlayerModelCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.WearableModule;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;


@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>> {

    @Shadow protected M model;
    @Shadow @Final protected List<RenderLayer<S, M>> layers;

    @Unique
    private static final Map<RenderType, RenderType> mentality$TRANSLUCENT_CACHE = new ConcurrentHashMap<>();

    @Unique
    private static final Map<LivingEntityRenderState, Boolean> mentality$HAS_ARMOR = new WeakHashMap<>();

    @Unique
    private static final Map<RenderType, Boolean> mentality$OUTLINE_TYPES = new ConcurrentHashMap<>();

    @Unique
    private SubmitNodeCollector mentality$delegate;

    @Unique
    private LivingEntityRenderState mentality$delegateState;

    @Unique
    private SubmitNodeCollector mentality$delegatingProxy;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void onExtractRenderState(T entity, S state, float partialTicks, CallbackInfo ci) {
        IChamsState chamsState = (IChamsState) state;

        Chams chams = Chams.INSTANCE;
        boolean activeChams = chams != null && chams.isEnabled() && chams.isValidTarget(entity);
        chamsState.mentality$setChams(activeChams);

        GlowESP glow = GlowESP.INSTANCE;
        if (glow != null && glow.isEnabled() && glow.isValidTarget(entity)) {
            state.outlineColor = glow.getColor(entity);
            glow.noteOutline();

            boolean hasArmor = !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                    || !entity.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                    || !entity.getItemBySlot(EquipmentSlot.FEET).isEmpty()
                    || !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
            mentality$HAS_ARMOR.put(state, hasArmor);
        } else {
            state.outlineColor = 0;
            mentality$HAS_ARMOR.remove(state);
        }

        PlayerModelCosmetic playerModel = PlayerModelCosmetic.INSTANCE;
        if (playerModel != null && playerModel.isSmall() && entity == Minecraft.getInstance().player) {
            state.scale *= playerModel.scale();
        }

        EntityTransparency transparency = EntityTransparency.INSTANCE;
        if (transparency != null && transparency.isEnabled() && transparency.isValidTarget(entity)) {
            float alpha = transparency.calculateAlpha(entity);
            chamsState.mentality$setTransparencyAlpha(alpha);
        } else {
            chamsState.mentality$setTransparencyAlpha(1.0F);
        }
    }

    @ModifyVariable(method = "getRenderType", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private boolean makeTranslucent(boolean translucent, S state) {
        IChamsState chamsState = (IChamsState) state;
        if (chamsState.mentality$getTransparencyAlpha() < 0.99F) {
            return true;
        }
        return translucent;
    }

    @Inject(method = "shouldRenderLayers", at = @At("HEAD"), cancellable = true)
    private void onShouldRenderLayers(S state, CallbackInfoReturnable<Boolean> cir) {

        IChamsState chamsState = (IChamsState) state;
        if (chamsState.mentality$isChams()) {
            Chams chams = Chams.INSTANCE;
            if (chams != null && !chams.showArmor.getValue()) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void onPreSubmitCheckZero(S state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera, CallbackInfo ci) {
        float alpha = ((IChamsState) state).mentality$getTransparencyAlpha();
        if (alpha <= 0.01F) {
            ci.cancel();
        }
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
    private void mentality$renderCosmetics(S state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera, CallbackInfo ci) {
        WearableModule.afterBody(this.model, state, poseStack, submitNodeCollector);
    }

    @ModifyVariable(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"), argsOnly = true)
    private SubmitNodeCollector wrapSubmitCollector(SubmitNodeCollector collector, S state) {

        float alpha = ((IChamsState) state).mentality$getTransparencyAlpha();
        boolean hasTransp = alpha < 0.99F && alpha > 0.01F;

        GlowESP glow = GlowESP.INSTANCE;
        boolean glowActive = glow != null && glow.isEnabled() && glow.hideBodyUnderArmor.getValue() && state.outlineColor != 0;

        if (!hasTransp && !glowActive) {
            return collector;
        }

        mentality$delegate = collector;
        mentality$delegateState = state;
        if (mentality$delegatingProxy == null) {
            mentality$delegatingProxy = mentality$createProxy();
        }
        return mentality$delegatingProxy;
    }

    @Unique
    private SubmitNodeCollector mentality$createProxy() {
        EntityModel<?> ownerModel = this.model;
        return (SubmitNodeCollector) Proxy.newProxyInstance(
                SubmitNodeCollector.class.getClassLoader(),
                new Class<?>[]{SubmitNodeCollector.class},
                (p, method, args) -> {
                    SubmitNodeCollector target = mentality$delegate;
                    LivingEntityRenderState targetState = mentality$delegateState;
                    if (target == null || targetState == null) {
                        return null;
                    }

                    String mName = method.getName();
                    float currentAlpha = ((IChamsState) targetState).mentality$getTransparencyAlpha();
                    boolean translucency = currentAlpha < 0.99F && currentAlpha > 0.01F;
                    GlowESP currentGlow = GlowESP.INSTANCE;
                    boolean glow = currentGlow != null && currentGlow.isEnabled()
                            && currentGlow.hideBodyUnderArmor.getValue() && targetState.outlineColor != 0;

                    if ("submitModel".equals(mName) && args != null && args.length >= 4) {
                        if (glow && args[0] == ownerModel) {
                            if (args[3] instanceof RenderType rt && mentality$isOutlineRenderType(rt)) {
                                if (Boolean.TRUE.equals(mentality$HAS_ARMOR.get(targetState))) {
                                    return null;
                                }
                            }
                        }

                        if (translucency && args.length >= 7) {
                            if (args[3] instanceof RenderType rt && !rt.hasBlending()) {
                                RenderType translucentRt = mentality$getTranslucentRenderType(rt);
                                if (translucentRt != null) {
                                    args[3] = translucentRt;
                                }
                            }

                            if (args[6] instanceof Integer currentColor) {
                                int currentA = (currentColor >> 24) & 0xFF;
                                if (currentA == 0) currentA = 255;
                                int newA = Math.max(0, Math.min(255, (int) (currentA * currentAlpha)));
                                args[6] = (currentColor & 0x00FFFFFF) | (newA << 24);
                            }
                        }
                    }
                    else if (translucency && "submitItem".equals(mName) && args != null && args.length >= 3) {
                        mentality$applyItemAlpha(args[2], currentAlpha);
                    }

                    return method.invoke(target, args);
                }
        );
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"),
            cancellable = true)
    private void onChamsCapture(S state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera, CallbackInfo ci) {

        if (!((IChamsState) state).mentality$isChams()) {
            return;
        }

        Chams chams = Chams.INSTANCE;
        if (chams == null || !chams.isEnabled()) {
            return;
        }

        this.model.setupAnim(state);
        chams.getRenderer().captureModel(this.model, poseStack);

        if (chams.showArmor.getValue() && !this.layers.isEmpty()) {
            float armorAlpha = chams.armorAlpha.getValue();
            SubmitNodeCollector finalCollector = submitNodeCollector;

            if (armorAlpha < 0.98F) {
                int alphaByte = (int) (armorAlpha * 255.0F);
                finalCollector = (SubmitNodeCollector) Proxy.newProxyInstance(
                        SubmitNodeCollector.class.getClassLoader(),
                        new Class<?>[]{SubmitNodeCollector.class},
                        (proxy, method, args) -> {
                            if ("submitModel".equals(method.getName()) && args != null && args.length >= 7) {
                                if (args[6] instanceof Integer color) {
                                    args[6] = (color & 0x00FFFFFF) | (alphaByte << 24);
                                }
                            }
                            return method.invoke(submitNodeCollector, args);
                        }
                );
            }

            for (RenderLayer<S, M> layer : this.layers) {
                layer.submit(poseStack, finalCollector, state.lightCoords, state, state.yRot, state.xRot);
            }
        }

        poseStack.popPose();
        ci.cancel();
    }

    @Unique
    private static boolean mentality$isOutlineRenderType(RenderType rt) {
        Boolean cached = mentality$OUTLINE_TYPES.get(rt);
        if (cached != null) return cached;

        String simple = rt.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        boolean outline = simple.contains("outline") || rt.toString().toLowerCase(Locale.ROOT).contains("outline");
        if (mentality$OUTLINE_TYPES.size() > 512) mentality$OUTLINE_TYPES.clear();
        mentality$OUTLINE_TYPES.put(rt, outline);
        return outline;
    }

    @Unique
    private static void mentality$applyItemAlpha(Object itemState, float alpha) {
        if (itemState == null) return;
        try {
            for (Field f : itemState.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object val = f.get(itemState);
                if (val != null && val.getClass().isArray()) {
                    int len = Array.getLength(val);
                    for (int i = 0; i < len; i++) {
                        Object layer = Array.get(val, i);
                        if (layer != null) mentality$applyItemLayerAlpha(layer, alpha);
                    }
                } else if (val instanceof List<?> list) {
                    for (Object layer : list) {
                        if (layer != null) mentality$applyItemLayerAlpha(layer, alpha);
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    @Unique
    private static void mentality$applyItemLayerAlpha(Object layer, float alpha) {
        try {
            for (Field lf : layer.getClass().getDeclaredFields()) {
                lf.setAccessible(true);
                if (RenderType.class.isAssignableFrom(lf.getType())) {
                    RenderType rt = (RenderType) lf.get(layer);
                    if (rt != null && !rt.hasBlending()) {
                        lf.set(layer, mentality$getTranslucentRenderType(rt));
                    }
                } else if (lf.getType() == int.class) {
                    String name = lf.getName().toLowerCase();
                    if (name.contains("tint") || name.contains("color")) {
                        int c = lf.getInt(layer);
                        int a = (c >> 24) & 0xFF;
                        if (a == 0) a = 255;
                        int newA = Math.max(0, Math.min(255, (int) (a * alpha)));
                        lf.setInt(layer, (c & 0x00FFFFFF) | (newA << 24));
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    @Unique
    private static RenderType mentality$getTranslucentRenderType(RenderType original) {
        return mentality$TRANSLUCENT_CACHE.computeIfAbsent(original, rt -> {
            Identifier texture = mentality$extractTexture(rt);
            if (texture == null) return rt;

            RenderType translucent = mentality$resolveTranslucent(texture);
            return translucent != null ? translucent : rt;
        });
    }

    @Unique
    private static Identifier mentality$extractTexture(RenderType rt) {
        try {
            for (Field f : RenderType.class.getDeclaredFields()) {
                if (f.getType().getSimpleName().contains("RenderSetup")) {
                    f.setAccessible(true);
                    Object setup = f.get(rt);
                    for (Field sf : setup.getClass().getDeclaredFields()) {
                        if (Map.class.isAssignableFrom(sf.getType())) {
                            sf.setAccessible(true);
                            Map<?, ?> map = (Map<?, ?>) sf.get(setup);
                            if (map != null && !map.isEmpty()) {
                                Object texObj = map.values().iterator().next();
                                for (Method m : texObj.getClass().getMethods()) {
                                    if (m.getReturnType() == Identifier.class && m.getParameterCount() == 0) {
                                        return (Identifier) m.invoke(texObj);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static RenderType mentality$resolveTranslucent(Identifier texture) {
        for (Method m : RenderTypes.class.getMethods()) {
            String name = m.getName().toLowerCase();
            if (name.contains("translucent") && m.getReturnType() == RenderType.class) {
                try {
                    Class<?>[] p = m.getParameterTypes();
                    if (p.length == 1 && p[0] == Identifier.class) {
                        return (RenderType) m.invoke(null, texture);
                    } else if (p.length == 2 && p[0] == Identifier.class && p[1] == boolean.class) {
                        return (RenderType) m.invoke(null, texture, false);
                    }
                } catch (Throwable ignored) {}
            }
        }

        for (Field f : RenderTypes.class.getFields()) {
            String name = f.getName().toLowerCase();
            if (name.contains("translucent")) {
                try {
                    Object val = f.get(null);
                    if (val instanceof Function func) {
                        return (RenderType) func.apply(texture);
                    } else if (val instanceof BiFunction biFunc) {
                        return (RenderType) biFunc.apply(texture, false);
                    }
                } catch (Throwable ignored) {}
            }
        }
        return null;
    }
}