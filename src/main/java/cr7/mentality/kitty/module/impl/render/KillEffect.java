package cr7.mentality.kitty.module.impl.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.system.MemoryStack;
import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.sounds.MySoundEvents;
import cr7.mentality.auxiliary.client.sounds.SoundUtil;
import cr7.mentality.auxiliary.render.pipline.FullscreenQuad;
import cr7.mentality.auxiliary.render.pipline.PiplinePost;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;

import java.nio.ByteBuffer;
import java.util.Optional;


public final class KillEffect extends Module {

    public static KillEffect INSTANCE;
    private static final int SATURATION_UNIFORM_SIZE = new Std140SizeCalculator().putVec4().get();
    public final CheckBox onlyPlayers = checkbox("Только игроки", true);

    private GpuBuffer saturationUniforms = null;
    private TextureTarget sceneCopy = null;
    private LivingEntity lastTarget = null;
    private long lastAttackTime = 0L;
    private int lastKilledId = -1;
    private long effectStartTime = 0L;
    private boolean effectActive = false;
    private Integer originalFov = null;

    public KillEffect() {
        super("KillEffect", "Вега скид типо при убике", Category.RENDER);sub("World");
        INSTANCE = this;
    }

    @Override
    protected void onDisable() {
        resetEffect();
        this.lastTarget = null;

        if (this.saturationUniforms != null) {
            this.saturationUniforms.close();
            this.saturationUniforms = null;
        }
        if (this.sceneCopy != null) {
            this.sceneCopy.destroyBuffers();
            this.sceneCopy = null;
        }
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (!isEnabled()) return;

        if (event.getTarget() instanceof LivingEntity living && living != mc.player) {
            if (this.onlyPlayers.getValue() && !(living instanceof Player)) {
                return;
            }
            this.lastTarget = living;
            this.lastAttackTime = System.currentTimeMillis();
        }
    }

    @EventTarget
    public void onLevelRender(LevelRenderEvent event) {
        if (mc == null || mc.player == null || mc.level == null || mc.gameRenderer == null) return;

        checkKill();

        if (!this.effectActive) return;

        long now = System.currentTimeMillis();
        long elapsed = now - this.effectStartTime;
        long totalDurationMs = (long) (3 * 1000.0F);

        if (elapsed >= totalDurationMs) {
            resetEffect();
            return;
        }
        float progress = (float) elapsed / (float) totalDurationMs;
        float intensity;
        if (progress < 0.16F) {
            float inT = progress / 0.16F;
            intensity = (float) Math.sin(inT * Math.PI * 0.5D);
        } else if (progress <= 0.74F) {
            intensity = 1.0F;
        } else {
            float outT = (progress - 0.74F) / 0.26F;
            intensity = 1.0F - (float) Math.pow(outT, 2.4D);
        }

        intensity = Mth.clamp(intensity, 0.0F, 1.0F);

        float targetSlow = 0.05f;
        Client.Timer = 1.0F - ((1.0F - targetSlow) * intensity);

        if (this.originalFov != null) {
            int targetFov = Math.round(this.originalFov - (30 * intensity));
            mc.options.fov().set(Math.max(20, targetFov));
        }

        if (intensity > 0.001F) {
            renderSaturationShader(1.0F - intensity);
        }
    }

    private void renderSaturationShader(float saturationFactor) {
        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        if (target == null || target.width <= 0 || target.height <= 0
                || target.getColorTexture() == null || target.getColorTextureView() == null) {
            return;
        }

        ensureUniforms();
        ensureSceneCopy(target.width, target.height);

        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                target.getColorTexture(),
                this.sceneCopy.getColorTexture(),
                0, 0, 0, 0, 0,
                target.width, target.height
        );

        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, SATURATION_UNIFORM_SIZE)
                    .putVec4(Math.clamp(saturationFactor, 0.0F, 1.0F), 0.0F, 0.0F, 0.0F)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.saturationUniforms.slice(), data);
        }

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "kill effect saturation pass",
                target.getColorTextureView(),
                Optional.empty()
        )) {
            pass.setPipeline(PiplinePost.WORLD_SATURATION);
            RenderSystem.bindDefaultUniforms(pass);
            GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            pass.setUniform("SaturationUniforms", this.saturationUniforms);
            pass.bindTexture("SceneSampler", this.sceneCopy.getColorTextureView(), sampler);
            drawFullscreen(pass);
        }
    }

    private static void drawFullscreen(RenderPass pass) {
        pass.setVertexBuffer(0, FullscreenQuad.buffer().slice());
        pass.draw(FullscreenQuad.vertexCount(), 1, 0, 0);
    }

    private void ensureUniforms() {
        if (this.saturationUniforms == null) {
            this.saturationUniforms = RenderSystem.getDevice().createBuffer(
                    () -> "kill effect satur ubo",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    SATURATION_UNIFORM_SIZE
            );
        }
    }

    private void ensureSceneCopy(int width, int height) {
        if (this.sceneCopy != null && this.sceneCopy.width == width && this.sceneCopy.height == height) return;
        if (this.sceneCopy != null) this.sceneCopy.destroyBuffers();
        this.sceneCopy = new TextureTarget("kill effect scene copy", width, height, false, PiplinePost.EFFECT_FORMAT);
    }

    private void checkKill() {
        if (this.lastTarget != null) {
            long timeSinceAttack = System.currentTimeMillis() - this.lastAttackTime;

            if (timeSinceAttack <= 3500L) {
                boolean isDead = !this.lastTarget.isAlive() || this.lastTarget.isDeadOrDying() || this.lastTarget.getHealth() <= 0.0F;

                if (isDead && this.lastTarget.getId() != this.lastKilledId) {
                    this.lastKilledId = this.lastTarget.getId();
                    this.lastTarget = null;
                    triggerEffect();
                }
            } else {
                this.lastTarget = null;
            }
        }
    }

    private void triggerEffect() {
        this.effectStartTime = System.currentTimeMillis();
        this.effectActive = true;

        if (this.originalFov == null && mc != null && mc.options != null) {
            this.originalFov = mc.options.fov().get();
        }
        {
            try {
                SoundUtil.playSound(MySoundEvents.FRAG_SFX, 1.0F, 1.0F);
            } catch (Throwable ignored) {}
        }
    }

    private void resetEffect() {
        this.effectActive = false;
        this.effectStartTime = 0L;

        Client.Timer = 1.0F;

        if (this.originalFov != null && mc != null && mc.options != null) {
            mc.options.fov().set(this.originalFov);
            this.originalFov = null;
        }
    }
}