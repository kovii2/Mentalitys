package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.auxiliary.render.world.module.hitmodels.HitGhostModelRenderer;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import cr7.mentality.kitty.module.settings.impl.*;
import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.*;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.world.module.HitEffectRenderer;

import java.util.List;


public final class HitEffect extends Module {

    public static final String MODE_TARGET = "Per Player";
    public static final String MODE_WORLD = "Per World";
    public static final String MODE_GHOST = "Ghost";

    public static HitEffect INSTANCE;

    public final MultiModeSetting modes = multiMode(
            "Режим",
            List.of(MODE_TARGET, MODE_WORLD, MODE_GHOST),
            MODE_TARGET, MODE_WORLD, MODE_GHOST
    );

    public final CheckBox themeColor = checkbox("Color From Theme", true);
    public final ColorSetting color = color("Color", ColorUtil.rgba(0, 200, 255, 255)).visible(() -> !themeColor.getValue());
    public final SliderSetting targetRadius = slider("Radius Bulk", 1.5f, 0.5f, 3.5f, 0.1f).visible(() -> modes.isEnabled(MODE_TARGET));
    public final SliderSetting worldRadius = slider("Radius wave", 8.0f, 2.0f, 25.0f, 0.5f).visible(() -> modes.isEnabled(MODE_WORLD));
    public final SliderSetting distortion = slider("Strength distortion", 1.6f, 0.2f, 4.0f, 0.1f).visible(() -> modes.isEnabled(MODE_TARGET) || modes.isEnabled(MODE_WORLD));
    public final SliderSetting glow = slider("Brightness glow", 1.2f, 0.1f, 3.0f, 0.1f).visible(() -> modes.isEnabled(MODE_TARGET) || modes.isEnabled(MODE_WORLD));
    public final SliderSetting duration = slider("Duration ", 0.5f, 0.2f, 1.5f, 0.05f).visible(() -> modes.isEnabled(MODE_TARGET) || modes.isEnabled(MODE_WORLD));
    public final HeaderSetting ghostHeader = header("Ghost Settings").visible(() -> modes.isEnabled(MODE_GHOST));
    public final SliderSetting ghostDuration = slider("Ghost Duration", 0.75f, 0.2f, 2.5f, 0.05f).visible(() -> modes.isEnabled(MODE_GHOST));
    public final SliderSetting ghostHeight = slider("Ghost Height", 1.3f, 0.3f, 3.5f, 0.1f).visible(() -> modes.isEnabled(MODE_GHOST));
    public final SliderSetting ghostDistance = slider("Ghost Distance", 1.5f, 0.0f, 4.0f, 0.1f).visible(() -> modes.isEnabled(MODE_GHOST));
    public final SliderSetting ghostSharpness = slider("Ghost Sharpness", 4.5f, 1.0f, 8.0f, 0.1f).visible(() -> modes.isEnabled(MODE_GHOST));
    public final SliderSetting ghostAlpha = slider("Ghost Alpha", 0.85f, 0.1f, 1.0f, 0.05f).visible(() -> modes.isEnabled(MODE_GHOST));

    @Getter
    private final HitEffectRenderer renderer = new HitEffectRenderer();
    private final HitGhostModelRenderer ghostRenderer = new HitGhostModelRenderer();

    public HitEffect() {
        super("HitEffect", "Булькс", Category.RENDER);sub("World");
        INSTANCE = this;
    }

    public int getColor() {
        return this.themeColor.getValue() ? Theme.getAccentColor() : this.color.getValue();
    }

    public boolean hasActiveHits() {
        return this.renderer.hasHits() || (this.modes.isEnabled(MODE_GHOST));
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        Entity target = event.getTarget();
        if (target == null) return;

        Vec3 hitPos;

        if (mc.hitResult instanceof EntityHitResult entityHit && entityHit.getEntity() == target) {
            hitPos = entityHit.getLocation();
        } else {
            hitPos = target.position().add(0, target.getBbHeight() * 0.55D, 0);
        }

        if (this.modes.isEnabled(MODE_TARGET)) {
            this.renderer.addHit(hitPos, this.targetRadius.getValue().floatValue(), false, this);
        }
        if (this.modes.isEnabled(MODE_WORLD)) {
            this.renderer.addHit(hitPos, this.worldRadius.getValue().floatValue(), true, this);
        }

        if (this.modes.isEnabled(MODE_GHOST) && target instanceof AbstractClientPlayer playerTarget) {
            Vec3 knockDir;
            float yawFacingPlayer = playerTarget.getYRot();
            if (mc.player != null) {
                Vec3 awayFromPlayer = playerTarget.position().subtract(mc.player.position());
                Vec3 horizAway = new Vec3(awayFromPlayer.x, 0.0, awayFromPlayer.z);
                knockDir = horizAway.lengthSqr() > 0.0001 ? horizAway.normalize() : playerTarget.getLookAngle();

                Vec3 toPlayer = mc.player.position().subtract(playerTarget.position());
                yawFacingPlayer = (float) Math.toDegrees(Math.atan2(-toPlayer.x, toPlayer.z));
            } else {
                knockDir = new Vec3(0, 0, 0);
            }

            this.ghostRenderer.addGhost(playerTarget, knockDir, yawFacingPlayer, this);
        }
    }
    @EventTarget
    public void onWorldRenderPost(LevelRenderPostEvent event) {
        if (this.modes.isEnabled(MODE_GHOST)) {
            this.ghostRenderer.render();
        }
    }
    @Override
    public void onDisable() {
        super.onDisable();
        this.renderer.clear();
    }
}