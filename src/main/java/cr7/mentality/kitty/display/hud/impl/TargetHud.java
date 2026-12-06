package cr7.mentality.kitty.display.hud.impl;

import cr7.mentality.kitty.module.impl.utility.InfoSpoof;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import cr7.mentality.kitty.module.settings.impl.MultiEnumSetting;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import cr7.mentality.Client;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Targets;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.render.impl.particles.HudParticleEngine;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.module.impl.combat.AuraModule;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class TargetHud extends HudElement implements IMinecraft {

    public enum ShadowMode implements EnumChoice {
        OFF("Off"), SOFT("Soft"), DARK("Dark"), GLOW("Glow");
        final String title;
        ShadowMode(String title) { this.title = title; }
        @Override public String getRenderName(){return title;}
    }

    private EnumSetting<ShadowMode> s = enumSetting("Shadow",ShadowMode.OFF);
    private EnumSetting<Mode> a = enumSetting("Mode",Mode.Bar);
    private EnumSetting<HeadMode> head = enumSetting("HeadMOde",HeadMode.LEFT).visible(()->a.is(Mode.Circle));
    private MultiEnumSetting<Other> ba= multiEnum("Other",Other.particles);
    public enum HeadMode implements EnumChoice { LEFT("Left"), INSIDE_CIRCLE("Inside Circle") ;final String  title;HeadMode(String title){this.title = title;} @Override public String getRenderName(){return title;}}
    public enum Other implements EnumChoice{ShowOnHove,particles}
    public enum Mode { Bar, Circle }

    private LivingEntity lastHoveredTarget = null;
    private long lastHoverTime = 0;

    private static final int GOLD_COLOR = ColorUtil.rgba(255, 210, 45, 230);
    private float animatedHp = 20.0F;
    private float animatedAbsorption = 0.0F;
    private final List<DigitAnimation> digitAnimations = new ArrayList<>();
    private String lastHpString = "";
    private final HudParticleEngine particleEngine = new HudParticleEngine();
    private LivingEntity previousTargetEntity = null;
    private float previousTargetHp = -1.0F;

    public TargetHud() {
        super("targethud", "Target HUD", 150.0F, 120.0F, 124.0F, 33.0F);
    }

    private int getShadowColor(float alphaMult) {
        return switch (s.get()) {
            case SOFT -> ColorUtil.rgba(0, 0, 0, (int) (90 * alphaMult));
            case DARK -> ColorUtil.rgba(0, 0, 0, (int) (165 * alphaMult));
            case GLOW -> ColorUtil.withAlpha(Theme.getAccentColor(), (int) (110 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (s.get()) {
            case SOFT -> 5.0F;
            case DARK -> 8.0F;
            case GLOW -> 10.0F;
            default -> 0.0F;
        };
    }

    private String getTargetName(LivingEntity target) {
        String name = (target instanceof AbstractClientPlayer player) ? player.getGameProfile().name() : target.getName().getString();
        return InfoSpoof.filter(name);
    }

    private LivingEntity resolveTarget() {
        if (!enabled) return null;

        if (Client.INSTANCE != null && Client.INSTANCE.moduleManager != null) {
            AuraModule aura = Client.INSTANCE.moduleManager.getAuraModule();
            if (Targets.getCurrentTarget() != null && Targets.getCurrentTarget().isAlive()) {
                return Targets.getCurrentTarget();
            }
        }

        if (ba.isEnabled(Other.ShowOnHove)) {
            if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity living && living.isAlive() && !living.isDeadOrDying()) {
                lastHoveredTarget = living;
                lastHoverTime = System.currentTimeMillis();
            }
            if (lastHoveredTarget != null && lastHoveredTarget.isAlive() && (System.currentTimeMillis() - lastHoverTime < 1800)) {
                return lastHoveredTarget;
            }
        }

        if (HudManager.getInstance().isDraggableScreenOpen()) {
            return mc.player;
        }

        return null;
    }

    @Override
    public boolean shouldRender() {
        return enabled && resolveTarget() != null;
    }

    @Override
    public void draw(Render2DEvent event) {
        LivingEntity target = resolveTarget();
        if (target == null) {
            previousTargetEntity = null;
            particleEngine.clear();
            return;
        }

        float currentHp = target.getHealth();
        float currentAbsorb = target.getAbsorptionAmount();
        this.animatedHp = Mth.lerp(0.18F, this.animatedHp, currentHp);
        this.animatedAbsorption = Mth.lerp(0.18F, this.animatedAbsorption, currentAbsorb);

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();
        draggable.setSize(124.0F, 33.0F, screenW, screenH);

        boolean damaged = false;
        if (target != previousTargetEntity) {
            previousTargetEntity = target;
            previousTargetHp = currentHp;
        } else if (previousTargetHp > currentHp + 0.05F) {
            damaged = true;
            previousTargetHp = currentHp;
        } else if (previousTargetHp < currentHp) {
            previousTargetHp = currentHp;
        }

        if (a.get() == Mode.Bar) {
            drawBarMode(event, target, damaged);
        } else {
            drawCircleMode(event, target, damaged);
        }

        particleEngine.render();
    }

    private void drawBarMode(Render2DEvent event, LivingEntity target, boolean damaged) {
        float x = getX();
        float y = getY();
        float width = getWidth();
        float height = getHeight();

        if (s.get() != ShadowMode.OFF) {
            Render2D.drawShadow(x, y, width, height, 6.0F, getShadowRadius(), getShadowColor(1.0F));
        }

        Render2D.drawBlur(x, y, width, height, 6.0F, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), 1.0F);

        Render2D.drawGradientRound(x, y, width, height, 6.0F, getThemeBgTop(), getThemeBgTop(), getThemeBgBottom(), getThemeBgBottom());

        float padding = 4.0F;
        float avatarSize = 21.0F;
        float avatarX = x + padding;
        float avatarY = y + (height - avatarSize) / 2.0F - 1.0F;

        if (target instanceof AbstractClientPlayer player) {
            Render2D.drawHead(player.getSkin().body().texturePath(), avatarX, avatarY, avatarSize, 3.5F);
        } else {
            Render2D.drawRoundedRect(avatarX, avatarY, avatarSize, avatarSize, 3.5F, Theme.BG_ELEMENT);
            Fonts.drawCenteredIcon(IconUse.CROSS, avatarX + avatarSize / 2.0F, avatarY + avatarSize / 2.0F - 2.5F, 7.0F, Theme.TEXT_MUTED);
        }

        float contentX = avatarX + avatarSize + 4.5F;

        float pillW = 28.0F;
        float pillX = x + width - padding - pillW +4;
        float pillY = y + 4.0F;
      //  Render2D.drawRoundedRect(pillX, pillY, pillW, pillH, 3.0F, getPillBg(1.0F));

        String hpText = String.format("%.1f", target.getHealth());
        if (target.getAbsorptionAmount() > 0.0F) {
            hpText += String.format("+%.0f", target.getAbsorptionAmount());
        }
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, hpText, pillX + pillW / 2.0F, pillY + 1.8F, 6.2F, Theme.getAccentColor());

        float maxNameW = pillX - contentX - 3.0F;
        String name = getTargetName(target);
        name = Fonts.SF_MEDIUM.trimToWidth(name, maxNameW, 7.5F);
        Fonts.drawString(Fonts.SF_MEDIUM, name, contentX, y + 4.5F, 7.5F, Theme.TEXT_MAIN);

        float equipW = width - (contentX - x) - padding;
        drawEquipmentRow(event, target, contentX, y + 14.5F, equipW);

        float barY = y + 26.0F;
        float barH = 2.2F;
        drawHealthBar(contentX, barY, equipW, barH, target);

        if (damaged && ba.isEnabled(Other.particles)) {
            float maxHp = Math.max(1.0F, target.getMaxHealth());
            float effectiveMax = Math.max(maxHp, animatedHp + animatedAbsorption);
            float hpWidth = Math.max(0.0F, Math.min(equipW, (animatedHp / effectiveMax) * equipW));
            int count = ThreadLocalRandom.current().nextInt(8, 14);
            particleEngine.spawn(contentX + hpWidth, barY + barH / 2.0F, getHealthColor(target), count);
        }
    }

    private void drawCircleMode(Render2DEvent event, LivingEntity target, boolean damaged) {
        float x = getX();
        float y = getY();
        float width = getWidth();
        float height = getHeight();

        if (s.get() != ShadowMode.OFF) {
            Render2D.drawShadow(x, y, width, height, 6.0F, getShadowRadius(), getShadowColor(1.0F));
        }
        Render2D.drawBlur(x, y, width, height, 6.0F, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), 1.0F);
        Render2D.drawGradientRound(x, y, width, height, 6.0F, getThemeBgTop(), getThemeBgTop(), getThemeBgBottom(), getThemeBgBottom());

        float padding = 4.0F;
        float circleR = 9.5F;
        float ringThickness = 1.6F;
        float circleCenterX = x + width - circleR - 5.5F;
        float circleCenterY = y + height / 2.0F;

        boolean isPlayer = target instanceof AbstractClientPlayer;
        float avatarX = x + padding;
        float avatarY = y + (height - 21.0F) / 1.8f;
        float contentX = x + padding;

        if (head.get() == HeadMode.LEFT) {
            if (isPlayer) {
                Render2D.drawHead(((AbstractClientPlayer) target).getSkin().body().texturePath(), avatarX, avatarY, 21.0F, 3.5F);
            } else {
                Render2D.drawRoundedRect(avatarX, avatarY, 21.0F, 21.0F, 3.5F, Theme.BG_ELEMENT);
                Fonts.drawCenteredIcon(IconUse.CROSS, avatarX + 10.5F, avatarY + 8.0F, 7.0F, Theme.TEXT_MUTED);
            }
            contentX += 25.5F;
        }

        float maxNameW = circleCenterX - circleR - contentX - 5.0F;
        String name = getTargetName(target);
        name = Fonts.SF_MEDIUM.trimToWidth(name, maxNameW, 7.5F);
        Fonts.drawString(Fonts.SF_MEDIUM, name, contentX, y + 5.0F, 7.5F, Theme.TEXT_MAIN);

        drawEquipmentRow(event, target, contentX, y + 18.5F, maxNameW);
        Render2D.drawCircleOutline(circleCenterX, circleCenterY, circleR, ringThickness, ColorUtil.rgba(255, 255, 255, 14));

        if (head.get() == HeadMode.INSIDE_CIRCLE && isPlayer) {
            AbstractClientPlayer clientPlayer = (AbstractClientPlayer) target;
            Render2D.drawHead(clientPlayer.getSkin().body().texturePath(), circleCenterX - circleR + 2.0F, circleCenterY - circleR + 2.0F, (circleR - 2.0F) * 2, circleR - 2.0F);
        } else {
            int totalInt = (int) Math.ceil(animatedHp + animatedAbsorption);
            drawRollingDigits(String.valueOf(totalInt), circleCenterX, circleCenterY, 7.5F);
        }

        float maxHp = Math.max(1.0F, target.getMaxHealth());
        float effectiveMax = Math.max(maxHp, animatedHp + animatedAbsorption);

        float hpFrac = Math.max(0.0F, Math.min(1.0F, animatedHp / effectiveMax));
        float absFrac = Math.max(0.0F, Math.min(1.0F - hpFrac, animatedAbsorption / effectiveMax));

        float hpSweep = 360.0F * hpFrac;
        float absSweep = 360.0F * absFrac;

        int hpColor = getHealthColor(target);
        if (hpSweep > 0.5F) {
            Render2D.drawArc(circleCenterX, circleCenterY, circleR, ringThickness, -90.0F, hpSweep, hpColor);
        }
        if (absSweep > 0.5F) {
            Render2D.drawArc(circleCenterX, circleCenterY, circleR, ringThickness, -90.0F + hpSweep, absSweep, GOLD_COLOR);
        }

        if (damaged && ba.isEnabled(Other.particles)) {
            double angleRad = Math.toRadians(-90.0D + hpSweep);
            float spawnX = circleCenterX + (float) Math.cos(angleRad) * circleR;
            float spawnY = circleCenterY + (float) Math.sin(angleRad) * circleR;
            int count = ThreadLocalRandom.current().nextInt(8, 14);
            particleEngine.spawn(spawnX, spawnY, hpColor, count);
        }
    }

    private void drawEquipmentRow(Render2DEvent event, LivingEntity target, float areaX, float itemY, float areaWidth) {
        EquipmentSlot[] slots = {
                EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND
        };

        float slotSize = 8.5F;
        float gap = 1.5F;
        Render2DUtil.flush();
        var extractor = event.getGuiGraphicsExtractor();

        float startX = areaX;
        for (EquipmentSlot slot : slots) {
            ItemStack stack = target.getItemBySlot(slot);
            Render2D.drawRoundedRect(startX, itemY, slotSize, slotSize, 2.0F, getSlotBg());

            if (stack.isEmpty()) {
                Fonts.drawCenteredIcon(IconUse.CROSS, startX + slotSize / 2.0F, itemY + 1.2F, 5.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, 0.4F));
            } else if (extractor != null) {
                Render2DUtil.flush();
                extractor.pose().pushMatrix();
                extractor.pose().translate(startX, itemY);
                float scale = slotSize / 16.0F;
                extractor.pose().scale(scale, scale);
                extractor.item(stack, 0, 0);
                extractor.pose().popMatrix();
            }
            startX += slotSize + gap;
        }
    }

    private void drawHealthBar(float bx, float by, float bw, float bh, LivingEntity target) {
        float maxHp = Math.max(1.0F, target.getMaxHealth());
        float effectiveMax = Math.max(maxHp, animatedHp + animatedAbsorption);

        float hpWidth = Math.max(0.0F, Math.min(bw, (animatedHp / effectiveMax) * bw));
        float totalWidth = Math.max(0.0F, Math.min(bw, ((animatedHp + animatedAbsorption) / effectiveMax) * bw));

        Render2D.drawRoundedRect(bx, by, bw, bh, bh / 2.0F, ColorUtil.rgba(255, 255, 255, 14));

        if (totalWidth > 0.5F) {
            Render2D.drawRoundedRect(bx, by, totalWidth, bh, bh / 2.0F, GOLD_COLOR);
        }

        if (hpWidth > 0.5F) {
            Render2D.drawRoundedRect(bx, by, hpWidth, bh, bh / 2.0F, getHealthColor(target));
        }
    }

    private void drawRollingDigits(String currentStr, float centerX, float centerY, float fontSize) {
        if (!currentStr.equals(lastHpString)) {
            updateDigitAnimations(lastHpString, currentStr);
            lastHpString = currentStr;
        }

        float totalW = Fonts.SF_MEDIUM.getWidth(currentStr, fontSize);
        float curX = centerX - totalW / 2.0F;
        float textY = Fonts.SF_MEDIUM.centeredTextY(centerY, fontSize);

        for (int i = 0; i < currentStr.length(); i++) {
            char targetChar = currentStr.charAt(i);
            float charW = Fonts.SF_MEDIUM.getWidth(String.valueOf(targetChar), fontSize);

            if (i < digitAnimations.size()) {
                DigitAnimation anim = digitAnimations.get(i);
                anim.update();
                float progress = anim.anim.getValue();

                if (anim.isAnimating()) {
                    float offsetOld = anim.direction * progress * 5.0F;
                    float offsetNew = -anim.direction * (1.0F - progress) * 5.0F;

                    int alphaOld = (int) ((1.0F - progress) * 255);
                    int alphaNew = (int) (progress * 255);

                    Fonts.drawString(Fonts.SF_MEDIUM, String.valueOf(anim.oldChar), curX, textY + offsetOld, fontSize, ColorUtil.rgba(255, 255, 255, alphaOld));
                    Fonts.drawString(Fonts.SF_MEDIUM, String.valueOf(targetChar), curX, textY + offsetNew, fontSize, ColorUtil.rgba(255, 255, 255, alphaNew));
                } else {
                    Fonts.drawString(Fonts.SF_MEDIUM, String.valueOf(targetChar), curX, textY, fontSize, Theme.TEXT_MAIN);
                }
            } else {
                Fonts.drawString(Fonts.SF_MEDIUM, String.valueOf(targetChar), curX, textY, fontSize, Theme.TEXT_MAIN);
            }
            curX += charW;
        }
    }

    private void updateDigitAnimations(String oldStr, String newStr) {
        digitAnimations.clear();
        int oldVal = parseSafeInt(oldStr);
        int newVal = parseSafeInt(newStr);
        int dir = newVal > oldVal ? -1 : 1;

        for (int i = 0; i < newStr.length(); i++) {
            char nCh = newStr.charAt(i);
            char oCh = (i < oldStr.length()) ? oldStr.charAt(i) : ' ';
            DigitAnimation anim = new DigitAnimation(oCh, nCh, dir);
            if (oCh != nCh && oCh != ' ') anim.start();
            digitAnimations.add(anim);
        }
    }

    private int parseSafeInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    private static class DigitAnimation {
        char oldChar, newChar;
        int direction;
        Animation anim = new Animation(0.0F, 0.16F);
        boolean animating = false;

        DigitAnimation(char oldChar, char newChar, int direction) {
            this.oldChar = oldChar; this.newChar = newChar; this.direction = direction;
        }
        void start() { animating = true; anim.setValue(0.0F); anim.setTarget(1.0F); }
        void update() { anim.update(); if (anim.getValue() >= 0.99F) animating = false; }
        boolean isAnimating() { return animating; }
    }

    private int getHealthColor(LivingEntity target) {
        float max = Math.max(1.0F, target.getMaxHealth());
        float percent = Math.max(0.0F, Math.min(1.0F, target.getHealth() / max));
        return ColorUtil.rgba((int) (255 * (1.0F - percent)), (int) (225 * percent + 30), 80, 255);
    }

}