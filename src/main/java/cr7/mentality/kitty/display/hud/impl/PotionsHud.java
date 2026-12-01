package cr7.mentality.kitty.display.hud.impl;

import com.google.gson.JsonObject;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;

import java.util.*;

public final class PotionsHud extends HudElement implements IMinecraft {

    public enum ShadowMode implements EnumChoice {
        OFF("Off"), SOFT("Soft"), DARK("Dark"), GLOW("Glow");
        final String title;
        ShadowMode(String title) { this.title = title; }
        @Override public String getRenderName(){return title;}
    }
    private EnumSetting<ShadowMode> a = enumSetting("Shadow",ShadowMode.OFF);
    private static final int COLOR_RED = ColorUtil.rgba(235, 75, 75, 255);

    private static class AnimatedPotion {
        final Identifier sprite;
        String name;
        String durationStr;
        boolean harmful;
        float fraction;
        float progress = 0.0F;
        boolean removing = false;

        AnimatedPotion(Identifier sprite, String name, String durationStr, boolean harmful, float fraction) {
            this.sprite = sprite;
            this.name = name;
            this.durationStr = durationStr;
            this.harmful = harmful;
            this.fraction = fraction;
        }
    }

    private final List<AnimatedPotion> animatedCards = new ArrayList<>();
    private final Map<Identifier, Integer> maxDurations = new HashMap<>();
    private final Map<ShadowMode, float[]> shadowBounds = new EnumMap<>(ShadowMode.class);

    private long lastTime = System.currentTimeMillis();
    private float animatedWidth = 92.0F;
    private float animatedHeight = 42.0F;
    private float lastMenuH = 24.0F;

    public PotionsHud() {
        super("potionshud", "Potions", 10.0F, 160.0F, 92.0F, 42.0F);
    }


    private int getShadowColor(float alphaMult) {
        return switch (a.get()) {
            case SOFT -> ColorUtil.rgba(0, 0, 0, (int) (90 * alphaMult));
            case DARK -> ColorUtil.rgba(0, 0, 0, (int) (165 * alphaMult));
            case GLOW -> ColorUtil.withAlpha(Theme.getAccentColor(), (int) (110 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (a.get()) {
            case SOFT -> 5.0F;
            case DARK -> 7.5F;
            case GLOW -> 10.0F;
            default -> 0.0F;
        };
    }


    private static String toRoman(int num) {
        return switch (num) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            case 7 -> "VII";
            case 8 -> "VIII";
            case 9 -> "IX";
            case 10 -> "X";
            default -> String.valueOf(num);
        };
    }

    private void updateCards(float delta) {
        Map<Identifier, Integer> seen = new HashMap<>();
        List<AnimatedPotion> current = new ArrayList<>();

        if (mc.player != null) {
            Collection<MobEffectInstance> effects = mc.player.getActiveEffects();
            for (MobEffectInstance instance : effects) {
                Holder<MobEffect> holder = instance.getEffect();
                MobEffect effect = holder.value();

                Identifier effectId = holder.unwrapKey().map(k -> k.identifier()).orElse(null);
                if (effectId == null) continue;

                Identifier spriteId = effectId.withPrefix("mob_effect/");
                boolean harmful = effect.getCategory() == MobEffectCategory.HARMFUL;

                float fraction;
                String timeStr;
                if (instance.isInfiniteDuration()) {
                    fraction = 1.0F;
                    timeStr = "∞";
                } else {
                    int duration = instance.getDuration();
                    int max = Math.max(duration, maxDurations.getOrDefault(spriteId, 0));
                    seen.put(spriteId, max);
                    fraction = max > 0 ? (float) duration / max : 0.0F;

                    int totalSec = duration / 20;
                    timeStr = String.format("%02d:%02d", totalSec / 60, totalSec % 60);
                }

                String name = effect.getDisplayName().getString();
                if (instance.getAmplifier() > 0) {
                    name += " " + toRoman(instance.getAmplifier() + 1);
                }

                current.add(new AnimatedPotion(spriteId, name, timeStr, harmful, fraction));
            }
        }

        if (current.isEmpty() && HudManager.getInstance().isDraggableScreenOpen()) {
            current.add(new AnimatedPotion(effectIcon("health_boost"), "Health Boost", "05:00", false, 0.95F));
            current.add(new AnimatedPotion(effectIcon("regeneration"), "Regeneration", "04:12", false, 0.80F));
            current.add(new AnimatedPotion(effectIcon("resistance"), "Resistance", "02:45", false, 0.55F));
            current.add(new AnimatedPotion(effectIcon("speed"), "Speed III", "01:20", false, 0.30F));
            current.add(new AnimatedPotion(effectIcon("fire_resistance"), "Fire Resistance", "00:30", false, 0.15F));
        }

        maxDurations.clear();
        maxDurations.putAll(seen);

        for (AnimatedPotion anim : animatedCards) {
            AnimatedPotion match = current.stream()
                    .filter(c -> c.sprite.equals(anim.sprite) && c.name.equals(anim.name))
                    .findFirst()
                    .orElse(null);

            if (match != null) {
                anim.durationStr = match.durationStr;
                anim.fraction = match.fraction;
                anim.harmful = match.harmful;
                anim.removing = false;
            } else {
                anim.removing = true;
            }
        }

        for (AnimatedPotion c : current) {
            boolean exists = animatedCards.stream().anyMatch(a -> a.sprite.equals(c.sprite) && a.name.equals(c.name));
            if (!exists) {
                animatedCards.add(c);
            }
        }

        float animSpeed = 10.0F;
        Iterator<AnimatedPotion> iterator = animatedCards.iterator();
        while (iterator.hasNext()) {
            AnimatedPotion anim = iterator.next();
            float target = anim.removing ? 0.0F : 1.0F;
            anim.progress += (target - anim.progress) * Math.min(1.0F, delta * animSpeed);

            if (anim.removing && anim.progress <= 0.01F) {
                iterator.remove();
            }
        }
    }

    private static Identifier effectIcon(String name) {
        return Identifier.withDefaultNamespace("mob_effect/" + name);
    }

    @Override
    public boolean shouldRender() {
        if (!enabled) return false;
        if (HudManager.getInstance().isDraggableScreenOpen()) return true;
        return !animatedCards.isEmpty() || (mc.player != null && !mc.player.getActiveEffects().isEmpty());
    }

    @Override
    public void draw(Render2DEvent event) {
        long now = System.currentTimeMillis();
        float delta = Math.min(1.0F, (now - lastTime) / 1000.0F);
        lastTime = now;

        updateCards(delta);

        if (animatedCards.isEmpty() && !HudManager.getInstance().isDraggableScreenOpen()) {
            return;
        }

        drawPotionsList(event, delta);
    }

    private void drawPotionsList(Render2DEvent event, float delta) {
        float padding = 4.0F;
        float rowH = 14.0F;
        float rowGap = 1.5F;
        float iconSize = 9.5F;
        float pillW = 31.0F;
        float pillH = 10.5F;

        float maxW = 68.0F;
        float totalListH = 0.0F;
        int visibleCount = 0;

        for (AnimatedPotion c : animatedCards) {
            if (c.progress > 0.02F) {
                float tw = Fonts.SF_MEDIUM.getWidth(c.name, 6.8F) + pillW + 18.0F;
                maxW = Math.max(maxW, tw);
                totalListH += (rowH + rowGap) * c.progress;
                visibleCount++;
            }
        }

        float targetW = maxW + padding * 2.0F;
        float targetH = (padding * 2.0F) + Math.max(0.0F, totalListH - (visibleCount > 0 ? rowGap : 0.0F));

        animatedWidth += (targetW - animatedWidth) * Math.min(1.0F, delta * 12.0F);
        animatedHeight += (targetH - animatedHeight) * Math.min(1.0F, delta * 12.0F);

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();
        draggable.setSize(animatedWidth, animatedHeight, screenW, screenH);

        float x = getX();
        float y = getY();
        float width = getWidth();
        float height = getHeight();

        if (a.get() != ShadowMode.OFF) {
            Render2D.drawShadow(x, y, width, height, 6.0F, getShadowRadius(), getShadowColor(1.0F));
        }

        Render2D.drawBlur(x, y, width, height, 6.0F, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), 1.0F);

        Render2D.drawGradientRound(x, y, width, height, 6.0F, getThemeBgTop(), getThemeBgTop(), getThemeBgBottom(), getThemeBgBottom());

        var extractor = event.getGuiGraphicsExtractor();
        float curY = y + padding;

        for (AnimatedPotion card : animatedCards) {
            if (card.progress <= 0.02F) continue;

            float currentRowH = rowH * card.progress;
            float alphaMul = card.progress;
            float slideX = (1.0F - card.progress) * -3.5F;

            float curIconSize = iconSize * card.progress;
            float iconX = x + padding + slideX;
            float iconY = curY + (currentRowH - curIconSize) / 2.0F;

            if (extractor != null && curIconSize > 1.5F) {
                Render2DUtil.flush();
                extractor.pose().pushMatrix();
                extractor.pose().translate(iconX, iconY);
                float scale = curIconSize / 18.0F;
                extractor.pose().scale(scale, scale);
                extractor.blitSprite(RenderPipelines.GUI_TEXTURED, card.sprite, 0, 0, 18, 18, alphaMul);
                extractor.pose().popMatrix();
            }
            int nameColor = card.harmful ? COLOR_RED : Theme.TEXT_MAIN;
            Fonts.drawString(Fonts.SF_MEDIUM, card.name, iconX + curIconSize + 4.0F, curY + (currentRowH - 6.8F) / 2.0F, 6.8F, ColorUtil.multiplyAlpha(nameColor, alphaMul));
            float pillX = x + width - padding - pillW;
            float pillY = curY + (currentRowH - pillH) / 2.0F;
            float pillRadius = 3.0F;

            Render2D.drawRoundedRect(pillX, pillY, pillW, pillH, pillRadius, getSlotBg());
            int themeAccent = Theme.getAccentColor();
            int themedTextCol = ColorUtil.multiplyAlpha(themeAccent, alphaMul);
            float timeTextW = Fonts.SF_MEDIUM.getWidth(card.durationStr, 6.0F);
            float ringRadius = 2.4F;
            float ringThickness = 0.8F;
            float gap = 2.5F;

            float totalInnerW = timeTextW + gap + (ringRadius * 2.0F);
            float startContentX = pillX + (pillW - totalInnerW) / 2.0F;

            Fonts.drawString(Fonts.SF_MEDIUM, card.durationStr, startContentX, pillY + (pillH - 6.0F) / 2.0F + 0.2F, 6.0F, themedTextCol);

            float cx = startContentX + timeTextW + gap + ringRadius;
            float cy = pillY + pillH / 2.0F;
            int ringTrackColor = ColorUtil.rgba(255, 255, 255, (int) (18 * alphaMul));
            Render2D.drawCircleOutline(cx, cy, ringRadius, ringThickness, ringTrackColor);
            float sweepAngle = 360.0F * Math.max(0.0F, Math.min(1.0F, card.fraction));
            if (sweepAngle > 1.0F) {
                int ringActiveColor = ColorUtil.multiplyAlpha(themeAccent, alphaMul);
                Render2D.drawArc(cx, cy, ringRadius, ringThickness, -90.0F, sweepAngle, ringActiveColor);
            }

            curY += (rowH + rowGap) * card.progress;
        }
    }

}