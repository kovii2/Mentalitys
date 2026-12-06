package cr7.mentality.auxiliary.render.impl;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.client.Camera;
import net.minecraft.world.item.ItemUseAnimation;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import cr7.mentality.kitty.module.impl.render.HandShader;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.kitty.render.util.FullscreenQuad;
import cr7.mentality.kitty.render.Post;

import java.nio.ByteBuffer;
import java.util.Optional;

import static cr7.mentality.IMinecraft.mc;


public final class HandShaderRenderer {
    private static final Vector4f CLEAR_COLOR = new Vector4f(0.0F, 0.0F, 0.0F, 0.0F);

    private static final int MASK_SIZE = new Std140SizeCalculator().putVec2().putVec2().get();
    private static final int FILL_SIZE = new Std140SizeCalculator().putVec4().putVec4().get();
    private static final int GLASS_SIZE = new Std140SizeCalculator().putVec4().putFloat().get();
    private static final int OUTLINE_SIZE = new Std140SizeCalculator().putVec4().putFloat().get();
    private static final int HALO_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().get();
    private static final int GLOW_OUTLINE_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().putVec4().get();
    private static final int TRAIL_SIZE = new Std140SizeCalculator().putVec2().putFloat().putFloat().putFloat().putFloat().get();
    private static final int FLAME_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().get();
    private static final int BLUR_SIZE = new Std140SizeCalculator().putVec2().putFloat().putFloat().get();
    private static final int TRAIL_DISPLACE_SIZE = new Std140SizeCalculator().putVec2().putVec2().putVec4().putVec4().get();
    private static final int TRAIL_STYLE_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().get();

    private GpuBuffer maskUniforms;
    private GpuBuffer fillUniforms;
    private GpuBuffer glassUniforms;
    private GpuBuffer outlineUniforms;
    private GpuBuffer haloUniforms;
    private GpuBuffer glowOutlineUniforms;
    private GpuBuffer trailUniforms;
    private GpuBuffer flameUniforms;
    private GpuBuffer blurUniforms;
    private GpuBuffer trailDisplaceUniforms;
    private GpuBuffer trailEnergyUniforms;
    private GpuBuffer trailRibbonUniforms;

    private TextureTarget beforeTarget;
    private TextureTarget maskRawTarget;
    private TextureTarget maskTarget;
    private TextureTarget trailA;
    private TextureTarget trailB;
    private TextureTarget blurTargetA;
    private TextureTarget blurTargetB;
    private TextureTarget trailPingA;
    private TextureTarget trailPingB;
    private TextureTarget itemColorTarget;

    private boolean trailUsesA = false;
    private boolean flameHistoryActive = false;
    private boolean trailPingUsesA = false;
    private int trailMode = -1;
    private long trailLastNanos;
    private float trailLastYaw;
    private float trailLastPitch;
    private boolean trailCameraValid;
    private float trailRibbonLifetime = 1.0F;
    private float trailRibbonPower = 1.0F;
    private float trailRibbonTime;
    private int trailSeed;
    private boolean trailRibbonValid;

    public void render(HandShader module, Runnable handDraw) {
        if (!module.hasAnyEffect()) {
            handDraw.run();
            return;
        }

        RenderTarget mainTarget = mc.gameRenderer.mainRenderTarget();
        if (!valid(mainTarget)) {
            handDraw.run();
            return;
        }

        initBuffers();
        ensureTargets(mainTarget.width, mainTarget.height);

        var encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(
                mainTarget.getColorTexture(),
                this.beforeTarget.getColorTexture(),
                0, 0, 0, 0, 0,
                mainTarget.width,
                mainTarget.height
        );
        encoder.copyTextureToTexture(
                mainTarget.getDepthTexture(),
                this.beforeTarget.getDepthTexture(),
                0, 0, 0, 0, 0,
                mainTarget.width,
                mainTarget.height
        );

        handDraw.run();

        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        GpuSampler depthSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

        writeMaskUniforms(module, mainTarget.width, mainTarget.height);
        renderMask(mainTarget, sampler, depthSampler);

        if (module.hasFill()) {
            if (module.fillType.is(HandShader.GLASS)) {
                writeGlassUniforms(module);
                renderGlass(mainTarget, sampler);
            } else {
                writeFillUniforms(module);
                renderFill(module, mainTarget, sampler);
            }
        }

        boolean outlineOn = module.hasOutline();
        boolean glowOn = module.hasGlow();
        int passes = (int) module.blurPasses.getValue().floatValue();
        GpuTextureView blurredMask = null;

        if (glowOn) {
            blurredMask = blurMask(bloomSource(module, sampler), mainTarget.width, mainTarget.height,
                    module.glowRadius.getValue().floatValue(), passes, sampler);
            if (module.hasFlame()) {
                float time = Post.shaderTime() * module.flameSpeed.getValue().floatValue();
                writeTrailUniforms(module, mainTarget.width, mainTarget.height, time);
                GpuTextureView flame = renderTrail(blurredMask, sampler);

                writeFlameUniforms(module, time);
                renderFlame(mainTarget, flame, sampler);
                this.flameHistoryActive = true;
                if (outlineOn) {
                    writeGlowOutlineUniforms(module, mainTarget, 0.0F, module.outlineThickness.getValue().floatValue());
                    renderGlowOutline(mainTarget, blurredMask, sampler);
                }
            } else {
                clearFlameHistoryIfNeeded();
                writeGlowOutlineUniforms(module, mainTarget, module.glowStrength.getValue().floatValue(),
                        outlineOn ? module.outlineThickness.getValue().floatValue() : 0.0F);
                if (outlineOn) {
                    renderGlowOutline(mainTarget, blurredMask, sampler);
                } else {
                    renderOuterGlow(mainTarget, blurredMask, sampler);
                }
            }

            if (module.hasTrail()) {
                renderHandTrail(module, mainTarget, blurredMask, sampler);
            } else {
                clearTrailIfNeeded();
            }
        } else {
            clearFlameHistoryIfNeeded();
            clearTrailIfNeeded();
            if (outlineOn) {
                GpuTextureView outlineMask = blurMask(bloomSource(module, sampler), mainTarget.width, mainTarget.height,
                        module.glowRadius.getValue().floatValue(), passes, sampler);
                writeGlowOutlineUniforms(module, mainTarget, 0.0F, module.outlineThickness.getValue().floatValue());
                renderGlowOutline(mainTarget, outlineMask, sampler);
            }
        }
    }

    private void renderMask(RenderTarget mainTarget, GpuSampler linearSampler, GpuSampler depthSampler) {
        try (RenderPass pass = renderPass("hand mask raw", this.maskRawTarget)) {
            pass.setPipeline(PiplinePost.HAND_MASK);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("HandMaskUniforms", this.maskUniforms);
            pass.bindTexture("BeforeTexture", this.beforeTarget.getColorTextureView(), linearSampler);
            pass.bindTexture("AfterTexture", mainTarget.getColorTextureView(), linearSampler);
            pass.bindTexture("BeforeDepth", this.beforeTarget.getDepthTextureView(), depthSampler);
            pass.bindTexture("AfterDepth", mainTarget.getDepthTextureView(), depthSampler);
            draw(pass);
        }

        try (RenderPass pass = renderPass("hand mask smooth", this.maskTarget)) {
            pass.setPipeline(PiplinePost.HAND_MASK_SMOOTH);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("HandMaskUniforms", this.maskUniforms);
            pass.bindTexture("RawMask", this.maskRawTarget.getColorTextureView(), linearSampler);
            draw(pass);
        }
    }

    private void renderItemColor(GpuSampler sampler) {
        try (RenderPass pass = renderPass("hand item color", this.itemColorTarget)) {
            pass.setPipeline(PiplinePost.HAND_ITEM_COLOR);
            pass.bindTexture("MaskSampler", this.maskTarget.getColorTextureView(), sampler);
            draw(pass);
        }
    }

    private GpuTextureView bloomSource(HandShader module, GpuSampler sampler) {
        if (!module.itemColor.getValue()) return this.maskTarget.getColorTextureView();
        renderItemColor(sampler);
        return this.itemColorTarget.getColorTextureView();
    }

    private void renderFill(HandShader module, RenderTarget mainTarget, GpuSampler sampler) {
        try (RenderPass pass = renderPass("hand fill", mainTarget)) {
            if (module.fillType.is(HandShader.PLASMA)) {
                pass.setPipeline(PiplinePost.HAND_PLASMA);
            } else if (module.fillType.is(HandShader.NOISE)) {
                pass.setPipeline(PiplinePost.HAND_NOISE);
            } else if (module.fillType.is(HandShader.HOLOGRAM)) {
                pass.setPipeline(PiplinePost.HAND_HOLOGRAM);
            } else {
                pass.setPipeline(PiplinePost.HAND_FILL);
            }
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("HandFillUniforms", this.fillUniforms);
            pass.bindTexture("MaskSampler", this.maskTarget.getColorTextureView(), sampler);
            draw(pass);
        }
    }

    private void renderGlass(RenderTarget mainTarget, GpuSampler sampler) {
        try (RenderPass pass = renderPass("hand glass", mainTarget)) {
            pass.setPipeline(PiplinePost.HAND_GLASS);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("HandGlassUniforms", this.glassUniforms);
            pass.bindTexture("SceneSampler", this.beforeTarget.getColorTextureView(), sampler);
            pass.bindTexture("MaskSampler", this.maskTarget.getColorTextureView(), sampler);
            draw(pass);
        }
    }



    private void renderOuterGlow(RenderTarget mainTarget, GpuTextureView blurredMask, GpuSampler sampler) {
        try (RenderPass pass = renderPass("hand outer glow", mainTarget)) {
            pass.setPipeline(PiplinePost.HAND_OUTER_GLOW);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("HandGlowOutline", this.glowOutlineUniforms);
            pass.bindTexture("BloomSampler", blurredMask, sampler);
            pass.bindTexture("MaskSampler", this.maskTarget.getColorTextureView(), sampler);
            draw(pass);
        }
    }

    private void renderGlowOutline(RenderTarget mainTarget, GpuTextureView blurredMask, GpuSampler sampler) {
        try (RenderPass pass = renderPass("hand glow outline", mainTarget)) {
            pass.setPipeline(PiplinePost.HAND_GLOW_OUTLINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("HandGlowOutline", this.glowOutlineUniforms);
            pass.bindTexture("BloomSampler", blurredMask, sampler);
            pass.bindTexture("MaskSampler", this.maskTarget.getColorTextureView(), sampler);
            pass.bindTexture("HandSampler", this.maskTarget.getColorTextureView(), sampler);
            draw(pass);
        }
    }

    private void writeGlowOutlineUniforms(HandShader module, RenderTarget target, float brightness, float outlineThickness) {
        int leftCol = module.getLeftGlowColor();
        int rightCol = module.getRightGlowColor();
        int outlineCol = module.getBaseColor();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, GLOW_OUTLINE_SIZE)
                    .putVec4(brightness, module.itemColor.getValue() ? 1.0F : 0.0F, 0.0F, 0.0F)
                    .putVec4(ColorUtil.red(leftCol) / 255.0F, ColorUtil.green(leftCol) / 255.0F, ColorUtil.blue(leftCol) / 255.0F, 1.0F)
                    .putVec4(ColorUtil.red(rightCol) / 255.0F, ColorUtil.green(rightCol) / 255.0F, ColorUtil.blue(rightCol) / 255.0F, 1.0F)
                    .putVec4(ColorUtil.red(outlineCol) / 255.0F, ColorUtil.green(outlineCol) / 255.0F, ColorUtil.blue(outlineCol) / 255.0F, outlineThickness > 0.001F ? 1.0F : 0.0F)
                    .putVec4((float) target.width, (float) target.height, outlineThickness, 0.0F)
                    .get();
            write(this.glowOutlineUniforms, data);
        }
    }

    private void renderHandTrail(HandShader module, RenderTarget mainTarget, GpuTextureView blurredMask, GpuSampler sampler) {
        int mode = module.getTrailMode();
        if (mode == 0) {
            clearTrailIfNeeded();
            return;
        }
        if (mode != this.trailMode) {
            clearTrailHistory();
            this.trailMode = mode;
        }

        int width = mainTarget.width;
        int height = mainTarget.height;
        TextureTarget history = this.trailPingUsesA ? this.trailPingA : this.trailPingB;
        TextureTarget output = this.trailPingUsesA ? this.trailPingB : this.trailPingA;

        long now = System.nanoTime();
        float delta = this.trailLastNanos > 0L ? Math.min(0.1F, (float) (now - this.trailLastNanos) / 1.0E9F) : 1.0F / 60.0F;
        this.trailLastNanos = now;

        boolean ribbon = mode == 2;
        float time;
        float rise;
        float sway;
        if (ribbon) {
            updateRibbonResponse(module, delta);
            this.trailRibbonTime += delta * module.ribbonSpeed.getValue().floatValue();
            this.trailSeed = (this.trailSeed + 1) & 4095;
            time = this.trailRibbonTime;
            rise = module.ribbonRise.getValue().floatValue() * delta;
            sway = 0.0F;
        } else {
            float turbulence = module.energyTurbulence.getValue().floatValue();
            time = Post.shaderTime();
            rise = 0.035F * turbulence * delta;
            float phase = (float) (Math.PI * 8.0 / 5.0);
            sway = ((float) Math.sin(time * phase) - (float) Math.sin((time - delta) * phase)) * 0.018F * turbulence;
        }

        float offsetX = sway;
        float offsetY = rise;
        float inertia = ribbon ? module.ribbonInertia.getValue().floatValue() : module.energyInertia.getValue().floatValue();
        Camera camera = mc.gameRenderer != null ? mc.gameRenderer.mainCamera() : null;
        if (camera != null) {
            float yaw = camera.yRot();
            float pitch = camera.xRot();
            if (this.trailCameraValid) {
                float yawDelta = yaw - this.trailLastYaw;
                while (yawDelta > 180.0F) yawDelta -= 360.0F;
                while (yawDelta < -180.0F) yawDelta += 360.0F;
                float pitchDelta = pitch - this.trailLastPitch;
                float fov = Math.max(1.0F, mc.options.fov().get());
                offsetX += Math.clamp(-(yawDelta / fov) * inertia, -0.25F, 0.25F);
                offsetY += Math.clamp(pitchDelta / fov * inertia, -0.25F, 0.25F);
            }
            this.trailLastYaw = yaw;
            this.trailLastPitch = pitch;
            this.trailCameraValid = true;
        }

        writeTrailDisplaceUniforms(module, ribbon, width, height, delta, time, offsetX, offsetY);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "hand trail displace", output.getColorTextureView(), Optional.of(CLEAR_COLOR))) {
            pass.setPipeline(ribbon ? PiplinePost.HAND_TRAIL_DISPLACE_RIBBON : PiplinePost.HAND_TRAIL_DISPLACE_ENERGY);
            pass.setUniform("TrailDisplace", this.trailDisplaceUniforms);
            pass.bindTexture("TrailSampler", history.getColorTextureView(), sampler);
            draw(pass);
        }

        float trailIntensity = module.glowStrength.getValue().floatValue()
                * (ribbon ? module.ribbonIntensity.getValue().floatValue() * this.trailRibbonPower : 1.0F);
        if (!ribbon || trailIntensity > 0.001F) {
            writeTrailStyleUniforms(module, ribbon, delta, time, width, height);
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "hand trail", output.getColorTextureView(), Optional.empty())) {
                pass.setPipeline(ribbon ? PiplinePost.HAND_TRAIL_RIBBON : PiplinePost.HAND_TRAIL_ENERGY);
                pass.setUniform(ribbon ? "TrailRibbon" : "TrailEnergy", ribbon ? this.trailRibbonUniforms : this.trailEnergyUniforms);
                pass.bindTexture("BloomSampler", blurredMask, sampler);
                draw(pass);
            }
        }

        try (RenderPass pass = renderPass("hand trail blit", mainTarget)) {
            pass.setPipeline(PiplinePost.HAND_TRAIL_BLIT);
            pass.bindTexture("TrailSampler", output.getColorTextureView(), sampler);
            pass.bindTexture("MaskSampler", this.maskRawTarget.getColorTextureView(), sampler);
            draw(pass);
        }

        this.trailPingUsesA = !this.trailPingUsesA;
    }

    private void updateRibbonResponse(HandShader module, float delta) {
        float targetLifetime = module.ribbonLifetime.getValue().floatValue();
        float targetPower = 1.0F;
        if (mc.player != null && mc.player.isUsingItem()) {
            ItemUseAnimation animation = mc.player.getUseItem().getUseAnimation();
            if (animation == ItemUseAnimation.EAT || animation == ItemUseAnimation.DRINK) {
                boolean enabled = module.ribbonEatingResponse.getValue();
                targetLifetime = enabled ? module.ribbonResponseLifetime.getValue().floatValue() : 0.15F;
                targetPower = enabled ? module.ribbonPower.getValue().floatValue() : 0.0F;
            }
        } else if (mc.player != null && mc.player.swinging) {
            boolean enabled = module.ribbonSwingResponse.getValue();
            targetLifetime = enabled ? module.ribbonResponseLifetime.getValue().floatValue() : 0.15F;
            targetPower = enabled ? module.ribbonPower.getValue().floatValue() : 0.0F;
        }
        float ease = this.trailRibbonValid ? 1.0F - (float) Math.exp(-delta * 16.0F) : 1.0F;
        this.trailRibbonValid = true;
        this.trailRibbonLifetime += (targetLifetime - this.trailRibbonLifetime) * ease;
        this.trailRibbonPower += (targetPower - this.trailRibbonPower) * ease;
    }

    private void writeTrailDisplaceUniforms(HandShader module, boolean ribbon, int width, int height, float delta, float time, float offsetX, float offsetY) {
        float fade = ribbon
                ? 0.045F / Math.max(0.15F, this.trailRibbonLifetime)
                : 0.048F / Math.max(0.4F, module.energyLifetime.getValue().floatValue());
        float amplitude = ribbon ? module.ribbonWobble.getValue().floatValue() : module.energyTurbulence.getValue().floatValue();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, TRAIL_DISPLACE_SIZE)
                    .putVec2(offsetX, offsetY)
                    .putVec2(width, height)
                    .putVec4(fade, time, delta, amplitude)
                    .putVec4(ribbon ? module.ribbonSpeed.getValue().floatValue() : 0.0F, this.trailSeed, 0.0F, 0.0F)
                    .get();
            write(this.trailDisplaceUniforms, data);
        }
    }

    private void writeTrailStyleUniforms(HandShader module, boolean ribbon, float delta, float time, int width, int height) {
        int leftCol = module.getLeftGlowColor();
        int rightCol = module.getRightGlowColor();
        float itemColorFlag = module.itemColor.getValue() ? 1.0F : 0.0F;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder builder;
            if (ribbon) {
                float intensity = module.glowStrength.getValue().floatValue()
                        * module.ribbonIntensity.getValue().floatValue()
                        * this.trailRibbonPower;
                builder = Std140Builder.onStack(stack, TRAIL_STYLE_SIZE)
                        .putVec4(intensity, time, delta, module.ribbonWidth.getValue().floatValue())
                        .putVec4(module.ribbonWobble.getValue().floatValue(), (float) width / Math.max(1, height), itemColorFlag, 0.0F);
            } else {
                builder = Std140Builder.onStack(stack, TRAIL_STYLE_SIZE)
                        .putVec4(module.glowStrength.getValue().floatValue(), itemColorFlag, 0.0F, delta)
                        .putVec4(time, module.energyThickness.getValue().floatValue(), module.energySmoothness.getValue().floatValue(), 0.0F);
            }
            ByteBuffer data = builder
                    .putVec4(ColorUtil.red(leftCol) / 255.0F, ColorUtil.green(leftCol) / 255.0F, ColorUtil.blue(leftCol) / 255.0F, 1.0F)
                    .putVec4(ColorUtil.red(rightCol) / 255.0F, ColorUtil.green(rightCol) / 255.0F, ColorUtil.blue(rightCol) / 255.0F, 1.0F)
                    .get();
            write(ribbon ? this.trailRibbonUniforms : this.trailEnergyUniforms, data);
        }
    }

    private void clearTrailIfNeeded() {
        if (this.trailMode != 0) {
            clearTrailHistory();
            this.trailMode = 0;
        }
    }

    private void clearTrailHistory() {
        this.trailPingUsesA = false;
        this.trailLastNanos = 0L;
        this.trailCameraValid = false;
        this.trailRibbonTime = 0.0F;
        this.trailSeed = 0;
        this.trailRibbonValid = false;
        this.trailRibbonLifetime = 1.0F;
        this.trailRibbonPower = 1.0F;
        clearTarget(this.trailPingA);
        clearTarget(this.trailPingB);
    }

    private static void clearTarget(TextureTarget target) {
        if (target != null && target.getColorTexture() != null) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(target.getColorTexture(), CLEAR_COLOR);
        }
    }

    private GpuTextureView renderTrail(GpuTextureView injectTexture, GpuSampler sampler) {
        TextureTarget src = this.trailUsesA ? this.trailA : this.trailB;
        TextureTarget dst = this.trailUsesA ? this.trailB : this.trailA;

        try (RenderPass pass = renderPass("hand trail accum", dst)) {
            pass.setPipeline(PiplinePost.HAND_TRAIL);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("HandTrailUniforms", this.trailUniforms);
            pass.bindTexture("PrevSampler", src.getColorTextureView(), sampler);
            pass.bindTexture("InjectSampler", injectTexture, sampler);
            draw(pass);
        }

        this.trailUsesA = !this.trailUsesA;
        return dst.getColorTextureView();
    }

    private void renderFlame(RenderTarget mainTarget, GpuTextureView flame, GpuSampler sampler) {
        try (RenderPass pass = renderPass("hand flame composite", mainTarget)) {
            pass.setPipeline(PiplinePost.SHADER_HANDS);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("HandCompositeUniforms", this.flameUniforms);
            pass.bindTexture("BlurredSampler", flame, sampler);
            pass.bindTexture("MaskSampler", this.maskTarget.getColorTextureView(), sampler);
            draw(pass);
        }
    }

    private GpuTextureView blurMask(GpuTextureView source, int width, int height, float radius, int passes, GpuSampler sampler) {
        GpuTextureView currentInput = source;
        float baseOffset = radius / 16.0F;

        for (int i = 0; i < passes; i++) {
            float passOffset = baseOffset * (i + 1);
            writeBlurUniforms(width, height, passOffset);

            TextureTarget target = (i % 2 == 0) ? this.blurTargetA : this.blurTargetB;
            try (RenderPass pass = renderPass("hand blur down " + i, target)) {
                pass.setPipeline(PiplinePost.HAND_BLUR_DOWN);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("HandBlurUniforms", this.blurUniforms);
                pass.bindTexture("CurrentInput", currentInput, sampler);
                draw(pass);
            }
            currentInput = target.getColorTextureView();
        }

        for (int i = passes - 1; i >= 1; i--) {
            float passOffset = baseOffset * (i + 0.5f);
            writeBlurUniforms(width, height, passOffset);

            TextureTarget target = (i % 2 == 0) ? this.blurTargetB : this.blurTargetA;
            try (RenderPass pass = renderPass("hand blur up " + i, target)) {
                pass.setPipeline(PiplinePost.HAND_BLUR_UP);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("HandBlurUniforms", this.blurUniforms);
                pass.bindTexture("CurrentInput", currentInput, sampler);
                draw(pass);
            }
            currentInput = target.getColorTextureView();
        }

        return currentInput;
    }

    private void writeMaskUniforms(HandShader module, int width, int height) {
        boolean left = module.bothHands.getValue();
        boolean right = module.bothHands.getValue();
        if (!module.bothHands.getValue() && mc.player != null) {
            left = mc.player.getMainArm() == HumanoidArm.LEFT;
            right = mc.player.getMainArm() == HumanoidArm.RIGHT;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, MASK_SIZE).putVec2(1.0F / width, 1.0F / height).putVec2(left ? 1.0F : 0.0F, right ? 1.0F : 0.0F).get();
            write(this.maskUniforms, data);
        }
    }

    private void writeFillUniforms(HandShader module) {
        int color = module.getBaseColor();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, FILL_SIZE)
                    .putVec4(ColorUtil.red(color) / 255.0F, ColorUtil.green(color) / 255.0F, ColorUtil.blue(color) / 255.0F, module.fillOpacity.getValue().floatValue())
                    .putVec4(Post.shaderTime() * module.speeds.getValue().floatValue(), 0.0F, 0.0F, 0.0F)
                    .get();
            write(this.fillUniforms, data);
        }
    }

    private void writeGlassUniforms(HandShader module) {
        int color = module.getBaseColor();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, GLASS_SIZE).putVec4(ColorUtil.red(color) / 255.0F, ColorUtil.green(color) / 255.0F, ColorUtil.blue(color) / 255.0F, module.fillOpacity.getValue().floatValue()).putFloat(1.0F).get();
            write(this.glassUniforms, data);
        }
    }

    private void writeOutlineUniforms(HandShader module) {
        int color = module.getBaseColor();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, OUTLINE_SIZE).putVec4(ColorUtil.red(color) / 255.0F, ColorUtil.green(color) / 255.0F, ColorUtil.blue(color) / 255.0F, 1.0F).putFloat(module.outlineThickness.getValue().floatValue()).get();
            write(this.outlineUniforms, data);
        }
    }

    private void writeHaloUniforms(HandShader module) {
        int leftCol = module.getLeftGlowColor();
        int rightCol = module.getRightGlowColor();
        float strength = module.glowStrength.getValue().floatValue();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, HALO_SIZE)
                    .putVec4(ColorUtil.red(leftCol) / 255.0F, ColorUtil.green(leftCol) / 255.0F, ColorUtil.blue(leftCol) / 255.0F, strength)
                    .putVec4(ColorUtil.red(rightCol) / 255.0F, ColorUtil.green(rightCol) / 255.0F, ColorUtil.blue(rightCol) / 255.0F, strength)
                    .putVec4(module.glowRadius.getValue().floatValue() / 12.0F, 0.0F, 0.0F, 0.0F)
                    .get();
            write(this.haloUniforms, data);
        }
    }

    private void writeTrailUniforms(HandShader module, int width, int height, float time) {
        float dirCode = 2.0F;
        if (module.flameDirection.is(HandShader.FLAME_UP)) {
            dirCode = 0.0F;
        } else if (module.flameDirection.is(HandShader.FLAME_DOWN)) {
            dirCode = 1.0F;
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, TRAIL_SIZE)
                    .putVec2(1.0F / width, -1.0F / height)
                    .putFloat(module.flameTrail.getValue().floatValue())
                    .putFloat(module.flameSpeed.getValue().floatValue())
                    .putFloat(time)
                    .putFloat(dirCode)
                    .get();
            write(this.trailUniforms, data);
        }
    }

    private void writeFlameUniforms(HandShader module, float time) {
        int leftCol = module.getLeftGlowColor();
        int rightCol = module.getRightGlowColor();
        float strength = module.glowStrength.getValue().floatValue();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, FLAME_SIZE)
                    .putVec4(ColorUtil.red(leftCol) / 255.0F, ColorUtil.green(leftCol) / 255.0F, ColorUtil.blue(leftCol) / 255.0F, strength)
                    .putVec4(ColorUtil.red(rightCol) / 255.0F, ColorUtil.green(rightCol) / 255.0F, ColorUtil.blue(rightCol) / 255.0F, strength)
                    .putVec4(time, module.itemColor.getValue() ? 1.0F : 0.0F, 0.0F, 0.0F)
                    .get();
            write(this.flameUniforms, data);
        }
    }

    private void writeBlurUniforms(int width, int height, float offset) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, BLUR_SIZE).putVec2(1.0F / width, 1.0F / height).putFloat(offset).putFloat(1.0F).get();
            write(this.blurUniforms, data);
        }
    }

    private void initBuffers() {
        if (this.maskUniforms == null) this.maskUniforms = ubo("Arm Mask UBO", MASK_SIZE);
        if (this.fillUniforms == null) this.fillUniforms = ubo("Arm Fill UBO", FILL_SIZE);
        if (this.glassUniforms == null) this.glassUniforms = ubo("Arm Glass UBO", GLASS_SIZE);
        if (this.outlineUniforms == null) this.outlineUniforms = ubo("Arm Outline UBO", OUTLINE_SIZE);
        if (this.haloUniforms == null) this.haloUniforms = ubo("Arm Halo UBO", HALO_SIZE);
        if (this.glowOutlineUniforms == null) this.glowOutlineUniforms = ubo("Arm Glow Outline UBO", GLOW_OUTLINE_SIZE);
        if (this.trailUniforms == null) this.trailUniforms = ubo("Arm Trail UBO", TRAIL_SIZE);
        if (this.flameUniforms == null) this.flameUniforms = ubo("Arm Flame UBO", FLAME_SIZE);
        if (this.blurUniforms == null) this.blurUniforms = ubo("Arm Blur UBO", BLUR_SIZE);
        if (this.trailDisplaceUniforms == null) this.trailDisplaceUniforms = ubo("Arm Trail Displace UBO", TRAIL_DISPLACE_SIZE);
        if (this.trailEnergyUniforms == null) this.trailEnergyUniforms = ubo("Arm Trail Energy UBO", TRAIL_STYLE_SIZE);
        if (this.trailRibbonUniforms == null) this.trailRibbonUniforms = ubo("Arm Trail Ribbon UBO", TRAIL_STYLE_SIZE);
    }

    private void ensureTargets(int width, int height) {
        boolean resetTrail = this.trailA == null || this.trailA.width != width || this.trailA.height != height;
        boolean resetHandTrail = this.trailPingA == null || this.trailPingA.width != width || this.trailPingA.height != height;

        this.beforeTarget = ensureTarget(this.beforeTarget, "arm before", width, height, true, PiplinePost.EFFECT_FORMAT);
        this.maskRawTarget = ensureTarget(this.maskRawTarget, "arm mask raw", width, height, false, PiplinePost.MASK_RAW_FORMAT);
        this.maskTarget = ensureTarget(this.maskTarget, "arm mask smooth", width, height, false, PiplinePost.EFFECT_FORMAT);
        this.itemColorTarget = ensureTarget(this.itemColorTarget, "arm item color", width, height, false, PiplinePost.EFFECT_FORMAT);
        this.trailA = ensureTarget(this.trailA, "arm trail A", width, height, false, PiplinePost.EFFECT_FORMAT);
        this.trailB = ensureTarget(this.trailB, "arm trail B", width, height, false, PiplinePost.EFFECT_FORMAT);
        this.blurTargetA = ensureTarget(this.blurTargetA, "arm blur A", width, height, false, PiplinePost.EFFECT_FORMAT);
        this.blurTargetB = ensureTarget(this.blurTargetB, "arm blur B", width, height, false, PiplinePost.EFFECT_FORMAT);
        this.trailPingA = ensureTarget(this.trailPingA, "arm hand trail A", width, height, false, PiplinePost.EFFECT_FORMAT);
        this.trailPingB = ensureTarget(this.trailPingB, "arm hand trail B", width, height, false, PiplinePost.EFFECT_FORMAT);

        if (resetTrail) {
            clearHistory();
        }
        if (resetHandTrail) {
            clearTrailHistory();
        }
    }

    private TextureTarget ensureTarget(TextureTarget target, String label, int width, int height, boolean useDepth, GpuFormat format) {
        if (target != null && target.width == width && target.height == height) return target;
        if (target != null) target.destroyBuffers();
        return new TextureTarget(label, width, height, useDepth, format);
    }

    private static RenderPass renderPass(String label, RenderTarget target) {
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> label, target.getColorTextureView(), Optional.empty());
    }

    private static void draw(RenderPass pass) {
        pass.setVertexBuffer(0, FullscreenQuad.buffer().slice());
        pass.draw(FullscreenQuad.vertexCount(), 1, 0, 0);
    }

    private static void write(GpuBuffer buffer, ByteBuffer data) {
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data);
    }

    private static GpuBuffer ubo(String label, int size) {
        return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, size);
    }

    private static boolean valid(RenderTarget target) {
        return target != null && target.width > 0 && target.height > 0 && target.getColorTexture() != null && target.getDepthTexture() != null;
    }

    public void clearHistory() {
        this.trailUsesA = false;
        this.flameHistoryActive = false;
        if (this.trailA != null && this.trailA.getColorTexture() != null) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(this.trailA.getColorTexture(), CLEAR_COLOR);
        }
        if (this.trailB != null && this.trailB.getColorTexture() != null) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(this.trailB.getColorTexture(), CLEAR_COLOR);
        }
        clearTrailHistory();
    }

    private void clearFlameHistoryIfNeeded() {
        if (this.flameHistoryActive) clearHistory();
    }

    public void release() {
        clearHistory();
        if (this.beforeTarget != null) this.beforeTarget.destroyBuffers();
        if (this.maskRawTarget != null) this.maskRawTarget.destroyBuffers();
        if (this.maskTarget != null) this.maskTarget.destroyBuffers();
        if (this.itemColorTarget != null) this.itemColorTarget.destroyBuffers();
        if (this.trailA != null) this.trailA.destroyBuffers();
        if (this.trailB != null) this.trailB.destroyBuffers();
        if (this.blurTargetA != null) this.blurTargetA.destroyBuffers();
        if (this.blurTargetB != null) this.blurTargetB.destroyBuffers();
        if (this.trailPingA != null) this.trailPingA.destroyBuffers();
        if (this.trailPingB != null) this.trailPingB.destroyBuffers();
        if (this.maskUniforms != null) this.maskUniforms.close();
        if (this.fillUniforms != null) this.fillUniforms.close();
        if (this.glassUniforms != null) this.glassUniforms.close();
        if (this.outlineUniforms != null) this.outlineUniforms.close();
        if (this.haloUniforms != null) this.haloUniforms.close();
        if (this.trailUniforms != null) this.trailUniforms.close();
        if (this.flameUniforms != null) this.flameUniforms.close();
        if (this.blurUniforms != null) this.blurUniforms.close();
        if (this.trailDisplaceUniforms != null) this.trailDisplaceUniforms.close();
        if (this.trailEnergyUniforms != null) this.trailEnergyUniforms.close();
        if (this.trailRibbonUniforms != null) this.trailRibbonUniforms.close();
    }
}