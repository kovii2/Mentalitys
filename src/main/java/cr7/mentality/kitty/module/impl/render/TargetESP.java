package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.target.TargetRenderer;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.combat.AuraModule;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import lombok.Getter;
import net.minecraft.world.entity.LivingEntity;

@Getter
public class TargetESP extends Module {
    public static TargetESP INSTANCE;

    private final ModeSetting mode = mode("Режим", "Marker", "Marker", "Ghosts", "Circle", "Cube", "Cyndere");
    private final MultiModeSetting trigger = multiMode("Триггер", "Aura", "Attack", "Hover");
    private final ModeSetting colorMode = mode("Цвет", "Theme", "Theme", "Custom");
    private final ColorSetting customColor = color("Свой цвет", ColorUtil.WHITE).visible(() -> colorMode.is("Custom"));

    private LivingEntity attackTarget;
    private long attackTime = 0L;
    private static final long ATTACK_DURATION = 400L;

    public TargetESP() {
        super("Target ESP", "Пупу", Category.RENDER);
        sub("Esp");
        INSTANCE = this;
    }

    public int getColor() {
        return this.colorMode.is("Custom") ? this.customColor.getValue() : Theme.getAccentColor();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.attackTarget = null;
        this.attackTime = 0L;
        TargetRenderer.INSTANCE.release();
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (!isEnabled() || !this.trigger.isEnabled("Attack") || event.getTarget() == null) return;

        if (event.getTarget() instanceof LivingEntity living && living.isAlive()) {
            this.attackTarget = living;
            this.attackTime = System.currentTimeMillis();
        }
    }

    @EventTarget
    public void onWorldRenderPost(LevelRenderPostEvent event) {
        if (!isEnabled() || mc.player == null || mc.level == null) return;

        TargetResult result = resolveTarget();
        LivingEntity target = result.entity();

        if (target == null && !TargetRenderer.INSTANCE.hasActive()) {
            return;
        }

        float tickDelta = mc.getDeltaTracker() != null ? mc.getDeltaTracker().getGameTimeDeltaPartialTick(false) : 1.0f;
        TargetRenderer.INSTANCE.render(this, target, tickDelta, result.isStatic());
    }

    private TargetResult resolveTarget() {
        if (this.trigger.isEnabled("Aura")) {
            LivingEntity auraTarget = getAuraTarget();
            if (auraTarget != null) {
                return new TargetResult(auraTarget, false);
            }
        }

        if (this.trigger.isEnabled("Hover")) {
            LivingEntity hoverTarget = getHoverTarget();
            if (hoverTarget != null) {
                return new TargetResult(hoverTarget, false);
            }
        }
        if (this.trigger.isEnabled("Attack") && this.attackTarget != null) {
            if (!this.attackTarget.isAlive() || this.attackTarget.isRemoved() || System.currentTimeMillis() - this.attackTime > ATTACK_DURATION) {
                this.attackTarget = null;
                return new TargetResult(null, false);
            }
            return new TargetResult(this.attackTarget, true);
        }

        return new TargetResult(null, false);
    }

    private LivingEntity getAuraTarget() {
        AuraModule aura = Client.INSTANCE.moduleManager.getModule(AuraModule.class);
        return (aura != null && aura.isEnabled()) ? aura.getTarget() : null;
    }

    private LivingEntity getHoverTarget() {
        if (mc.crosshairPickEntity instanceof LivingEntity living && living.isAlive() && living != mc.player) {
            return living;
        }
        return null;
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof LevelRenderPostEvent e) {
            onWorldRenderPost(e);
        } else if (event instanceof AttackEvent e) {
            onAttack(e);
        }
    }

    private record TargetResult(LivingEntity entity, boolean isStatic) {}
}