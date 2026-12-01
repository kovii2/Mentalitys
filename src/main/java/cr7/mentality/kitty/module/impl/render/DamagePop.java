package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.auxiliary.render.world.GlowUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.GameTickEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public final class DamagePop extends Module {

    public final SliderSetting lifetime = slider("Время жизни ", 1.0F, 0.4F, 2.5F, 0.1F);
    public final SliderSetting size = slider("Размер шрифта", 1.2F, 0.5F, 3.0F, 0.1F);
    public final ModeSetting glowMode = mode("Свечение", "Оба", "Оба", "Bloom", "Sample", "Выкл");
    public final CheckBox shadow = checkbox("Тень шрифта", true);
    public final CheckBox themecolor = checkbox("Цвет от темы", true);
    public final ColorSetting normalColor = color("Обычный цвет", ColorUtil.rgba(255, 255, 255, 255)).visible(() -> !themecolor.getValue());
    public final ColorSetting critColor = color("Цвет крита", ColorUtil.rgba(255, 60, 60, 255));

    private final List<DamageInstance> damagePops = new ArrayList<>();
    private final List<PendingHit> pendingHits = new ArrayList<>();

    public DamagePop() {
        super("DamagePop", "цыферки дамага", Category.RENDER);
        sub("World");
    }

    @Override
    protected void onDisable() {
        damagePops.clear();
        pendingHits.clear();
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (!isEnabled() || mc.player == null) return;

        Entity target = event.getTarget();
        if (target instanceof LivingEntity living) {
            boolean isCrit = mc.player.fallDistance > 0.0F
                    && !mc.player.onGround()
                    && !mc.player.onClimbable()
                    && !mc.player.isInWater()
                    && !mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);

            pendingHits.add(new PendingHit(living, living.getHealth(), System.currentTimeMillis(), isCrit));
        }
    }

    @EventTarget
    public void onTick(GameTickEvent event) {
        if (!isEnabled() || pendingHits.isEmpty() || mc.level == null) return;

        long now = System.currentTimeMillis();
        Iterator<PendingHit> it = pendingHits.iterator();

        while (it.hasNext()) {
            PendingHit hit = it.next();

            if (hit.target.isDeadOrDying()) {
                spawnPop(hit.target, Math.max(0.5F, hit.prevHealth), hit.isCrit);
                it.remove();
                continue;
            }

            float currentHealth = hit.target.getHealth();
            float diff = hit.prevHealth - currentHealth;

            if (diff > 0.05F) {
                spawnPop(hit.target, diff, hit.isCrit);
                it.remove();
                continue;
            }

            if (now - hit.timestamp > 250) {
                float calculated = calculateFallbackDamage(hit.isCrit);
                spawnPop(hit.target, calculated, hit.isCrit);
                it.remove();
            }
        }
    }

    private float calculateFallbackDamage(boolean isCrit) {
        if (mc.player == null) return 1.0F;
        double base = mc.player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (isCrit) base *= 1.5;
        return (float) Math.max(1.0, base);
    }

    private void spawnPop(LivingEntity target, float damage, boolean isCrit) {
        Vec3 pos = target.position().add(
                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.4,
                target.getBbHeight() * 0.75 + (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.2,
                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.4
        );

        Vec3 motion = new Vec3(
                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.02,
                0.04 + ThreadLocalRandom.current().nextDouble() * 0.02,
                (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.02
        );

        int color;
        if (isCrit) {
            color = this.critColor.getValue();
        } else if (this.themecolor.getValue()) {
            color = Theme.getAccentColor();
        } else {
            color = this.normalColor.getValue();
        }

        damagePops.add(new DamageInstance(pos, motion, damage, this.lifetime.getValue(), color, isCrit));
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        Minecraft mc = event.getClient();
        if (mc == null || mc.level == null || mc.player == null || damagePops.isEmpty()) return;

        var extractor = event.getGuiGraphicsExtractor();
        if (extractor == null) return;

        Font font = mc.font;
        float dt = event.getDeltaTracker() != null ? event.getDeltaTracker().getGameTimeDeltaTicks() : 1.0F;
        float actualDt = Math.max(0.001F, Math.min(0.05F, dt * 0.05F));

        GlowUtil.GlowMode glow = GlowUtil.GlowMode.fromString(this.glowMode.getValue());
        Matrix3x2fStack pose = extractor.pose();
        float fontBaseScale = this.size.getValue();

        Iterator<DamageInstance> it = damagePops.iterator();
        while (it.hasNext()) {
            DamageInstance pop = it.next();

            if (pop.update(actualDt)) {
                it.remove();
                continue;
            }

            Render3DUtil.ScreenPoint screenPos = Render3DUtil.projectToScreen(mc, pop.pos);
            if (screenPos == null) continue;

            double dist = mc.player.getEyePosition().distanceTo(pop.pos);
            if (dist <= 0.2) continue;
            float distanceFactor = (float) Math.max(0.3, Math.min(2.0, 5.0 / dist));
            float popProgress = Math.min(1.0F, pop.life / 0.12F);
            float scale = fontBaseScale * distanceFactor * popProgress;
            float progress = pop.life / pop.maxLife;
            float alpha = (float) Math.sin((1.0F - progress) * Math.PI * 0.5);
            if (alpha <= 0.01F) continue;
            String text = pop.getText();
            int textWidth = font.width(text);
            int textHeight = font.lineHeight;

            pose.pushMatrix();
            pose.translate(screenPos.x(), screenPos.y());
            pose.scale(scale, scale);
            float glowSize = Math.max(textWidth * 1.6F, 24.0F);
            GlowUtil.renderGlow(pose, glowSize, pop.color, alpha * 0.85F, glow, false);
            int renderColor = ColorUtil.multiplyAlpha(pop.color, alpha);
            int drawX = -textWidth / 2;
            int drawY = -textHeight / 2;

            extractor.text(font, text, drawX, drawY, renderColor, this.shadow.getValue());

            pose.popMatrix();
        }
    }

    private static class PendingHit {
        final LivingEntity target;
        final float prevHealth;
        final long timestamp;
        final boolean isCrit;

        PendingHit(LivingEntity target, float prevHealth, long timestamp, boolean isCrit) {
            this.target = target;
            this.prevHealth = prevHealth;
            this.timestamp = timestamp;
            this.isCrit = isCrit;
        }
    }

    private static class DamageInstance {
        Vec3 pos;
        Vec3 motion;
        final float damage;
        final float maxLife;
        final int color;
        final boolean isCrit;
        float life;

        DamageInstance(Vec3 pos, Vec3 motion, float damage, float maxLife, int color, boolean isCrit) {
            this.pos = pos;
            this.motion = motion;
            this.damage = damage;
            this.maxLife = maxLife;
            this.color = color;
            this.isCrit = isCrit;
            this.life = 0.0F;
        }

        boolean update(float dt) {
            this.life += dt;
            this.pos = this.pos.add(this.motion);
            this.motion = this.motion.scale(0.94);
            return this.life >= this.maxLife;
        }

        String getText() {
            String val = (Math.abs(damage - (int) damage) < 0.05F)
                    ? String.valueOf((int) damage)
                    : String.format(Locale.US, "%.1f", damage);
            return isCrit ? val + "!" : val;
        }
    }
}