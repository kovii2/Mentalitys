package cr7.mentality.kitty.display.hud.impl;

import cr7.mentality.kitty.module.impl.utility.InfoSpoof;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import cr7.mentality.kitty.module.settings.impl.MultiEnumSetting;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import cr7.mentality.Client;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class NotificationHud extends HudElement implements IMinecraft {

    public enum ShadowMode implements EnumChoice {
        OFF("Off"), SOFT("Soft"), DARK("Dark"), GLOW("Glow");
        final String title;
        ShadowMode(String title) { this.title = title; }
        @Override public String getRenderName() { return title; }
    }

    public enum NotifType implements EnumChoice {
        MODULES("Modules"),
        POTIONS_EXPIRE("Expire Pots"),
        TOTEM_POP("Totem Pop"),
        PLAYER_POTS("Player Pots"),
        ELYTRA_SWAP("Elytra Swap");

        final String title;
        NotifType(String title) { this.title = title; }
        @Override public String getRenderName() { return title; }
    }

    private final EnumSetting<ShadowMode> shadow = enumSetting("Shadow", ShadowMode.DARK);
    private final MultiEnumSetting<NotifType> elements = multiEnum("Elements", NotifType.values());

    public static class Notification {
        final String title;
        final String description;
        final IconUse icon;
        final int iconColor;
        final long durationMs;
        final long startTime;

        float animProgress = 0.0F;
        float currentY = -999.0F;
        boolean dead = false;

        public Notification(String title, String description, IconUse icon, int iconColor, long durationMs) {
            this.title = title;
            this.description = description;
            this.icon = icon;
            this.iconColor = iconColor;
            this.durationMs = durationMs;
            this.startTime = System.currentTimeMillis();
        }

        public float getProgress() {
            long elapsed = System.currentTimeMillis() - startTime;
            return Math.max(0.0F, Math.min(1.0F, 1.0F - ((float) elapsed / (float) durationMs)));
        }

        public boolean isExpired() {
            return System.currentTimeMillis() - startTime >= durationMs;
        }
    }

    private static final List<Notification> NOTIFICATIONS = new CopyOnWriteArrayList<>();

    private static final int COLOR_GREEN = ColorUtil.rgba(65, 225, 120, 255);
    private static final int COLOR_RED = ColorUtil.rgba(235, 75, 75, 255);
    private static final int COLOR_POTION_WHITE = ColorUtil.rgba(245, 245, 250, 255);

    private static class TotemData {
        int count;
        long lastPopTime;
        TotemData(int count, long time) { this.count = count; this.lastPopTime = time; }
    }

    private final Map<UUID, TotemData> totemPops = new ConcurrentHashMap<>();
    private final Set<Holder<MobEffect>> warned15Sec = new HashSet<>();
    private final Map<Holder<MobEffect>, Integer> lastBeneficialEffects = new HashMap<>();

    private static final float BASE_WIDTH = 115.0F;
    private static final float ITEM_HEIGHT = 14.5F;
    private static final float GAP = 4.0F;
    private static final float PAD_X = 5.5F;
    private static final float ICON_SIZE = 6.5F;
    private static final float ICON_GAP = 3.5F;
    private static final float TEXT_GAP = 3.5F;
    private static final float CIRCLE_GAP = 5.0F;
    private static final float CIRCLE_R = 3.2F;

    private long lastTime = System.currentTimeMillis();
    private float animatedW = BASE_WIDTH;
    private float animatedH = ITEM_HEIGHT;

    public NotificationHud() {
        super("notifications", "Notifications", 10.0F, 220.0F, BASE_WIDTH, ITEM_HEIGHT);
        try {
            if (Client.getInstance() != null && Client.getInstance().getEventManager() != null) {
                Client.getInstance().getEventManager().register(this);
            }
        } catch (Exception ignored) {}
    }


    private int getShadowColor(float alphaMult) {
        return switch (shadow.get()) {
            case SOFT -> ColorUtil.rgba(0, 0, 0, (int) (90 * alphaMult));
            case DARK -> ColorUtil.rgba(0, 0, 0, (int) (165 * alphaMult));
            case GLOW -> ColorUtil.withAlpha(Theme.getAccentColor(), (int) (110 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (shadow.get()) {
            case SOFT -> 5.0F;
            case DARK -> 7.5F;
            case GLOW -> 10.0F;
            default -> 0.0F;
        };
    }


    public static void post(String title, String description, IconUse icon, int iconColor, long durationMs) {
        NotificationHud inst = getInst();
        if (inst != null && !inst.isEnabled()) return;
        NOTIFICATIONS.add(new Notification(title, description, icon, iconColor, durationMs));
    }

    public static boolean isNotifyElytraSwapEnabled() {
        NotificationHud inst = getInst();
        return inst != null && inst.isEnabled() && inst.elements.isEnabled(NotifType.ELYTRA_SWAP);
    }

    public static void onModuleToggle(String moduleName, boolean enabled) {
        NotificationHud instance = getInst();
        if (instance == null || !instance.isEnabled() || !instance.elements.isEnabled(NotifType.MODULES)) return;

        IconUse icon = enabled ? IconUse.ONMODULE : IconUse.OFFMODULE;
        int iconCol = enabled ? COLOR_GREEN : COLOR_RED;
        String desc = enabled ? "включен" : "выключен";

        post(moduleName, desc, icon, iconCol, 2200L);
    }

    private static NotificationHud getInst() {
        for (HudElement el : HudManager.getInstance().getElements()) {
            if (el instanceof NotificationHud nh) return nh;
        }
        return null;
    }

    @Override
    public boolean shouldRender() {
        if (!enabled) return false;
        checkPotionExpirations();
        if (HudManager.getInstance().isDraggableScreenOpen()) return true;
        return !NOTIFICATIONS.isEmpty();
    }

    @Override
    public void draw(Render2DEvent event) {
        if (!enabled) return;

        long now = System.currentTimeMillis();
        float delta = Math.min(0.1F, (now - lastTime) / 1000.0F);
        lastTime = now;

        if (NOTIFICATIONS.isEmpty() && HudManager.getInstance().isDraggableScreenOpen()) {
            NOTIFICATIONS.add(new Notification("Aura", "включен", IconUse.ONMODULE, COLOR_GREEN, 3000L));
            NOTIFICATIONS.add(new Notification("Скорость II", "скоро закончится", IconUse.POTION, COLOR_POTION_WHITE, 3000L));
        }

        int activeCount = 0;
        for (int i = NOTIFICATIONS.size() - 1; i >= 0; i--) {
            Notification n = NOTIFICATIONS.get(i);
            if (!n.dead && !n.isExpired()) {
                activeCount++;
                if (activeCount > 2) {
                    n.dead = true;
                }
            }
        }

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();

        float maxCardW = BASE_WIDTH;
        int aliveCount = 0;

        for (Notification n : NOTIFICATIONS) {
            float titleW = Fonts.SF_MEDIUM.getWidth(n.title, 7.0F);
            float descW = Fonts.SF_MEDIUM.getWidth(n.description, 6.5F);
            float hasIconW = (n.icon != null ? ICON_SIZE + ICON_GAP : 0.0F);
            float cardW = PAD_X + hasIconW + titleW + TEXT_GAP + descW + CIRCLE_GAP + (CIRCLE_R * 2.0F) + PAD_X;
            maxCardW = Math.max(maxCardW, cardW);
            if (!n.dead) aliveCount++;
        }

        float targetTotalH = Math.max(ITEM_HEIGHT, aliveCount * ITEM_HEIGHT + Math.max(0, aliveCount - 1) * GAP);
        animatedW += (maxCardW - animatedW) * Math.min(1.0F, delta * 12.0F);
        animatedH += (targetTotalH - animatedH) * Math.min(1.0F, delta * 12.0F);
        draggable.setSize(animatedW, animatedH, screenW, screenH);

        float x = getX();
        float y = getY();
        float width = getWidth();
        float anchorCenterX = x + (width / 2.0F);

        int slotIdx = 0;

        for (Notification n : NOTIFICATIONS) {
            if (n.isExpired() && !n.dead) {
                n.dead = true;
            }

            float targetAnim = n.dead ? 0.0F : 1.0F;
            float animSpeed = n.dead ? 10.0F : 12.0F;
            n.animProgress += (targetAnim - n.animProgress) * Math.min(1.0F, delta * animSpeed);

            if (n.dead && n.animProgress <= 0.02F) {
                NOTIFICATIONS.remove(n);
                continue;
            }

            float targetSlotY;
            if (!n.dead) {
                targetSlotY = y + (slotIdx * (ITEM_HEIGHT + GAP));
                slotIdx++;
            } else {
                targetSlotY = n.currentY;
            }

            if (n.currentY < -900.0F) {
                n.currentY = targetSlotY;
            } else if (!n.dead) {
                n.currentY += (targetSlotY - n.currentY) * Math.min(1.0F, delta * 10.0F);
            }

            float progress = Math.max(0.0F, Math.min(1.0F, n.animProgress));

            float titleW = Fonts.SF_MEDIUM.getWidth(n.title, 7.0F);
            float descW = Fonts.SF_MEDIUM.getWidth(n.description, 6.5F);
            float hasIconW = (n.icon != null ? ICON_SIZE + ICON_GAP : 0.0F);
            float cardW = PAD_X + hasIconW + titleW + TEXT_GAP + descW + CIRCLE_GAP + (CIRCLE_R * 2.0F) + PAD_X;

            float cardX = anchorCenterX - (cardW / 2.0F);

            float verticalOffset = n.dead ? -(1.0F - progress) * 3.0F : (1.0F - progress) * 3.0F;
            float cardY = n.currentY + verticalOffset;
            float cardH = ITEM_HEIGHT;
            float centerY = cardY + cardH / 2.0F;

            if (shadow.get() != ShadowMode.OFF) {
                Render2D.drawShadow(cardX, cardY, cardW, cardH, 5.0F, getShadowRadius(), getShadowColor(progress));
            }

            Render2D.drawBlur(cardX, cardY, cardW, cardH, 5.0F, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F * progress), 1.0F);
            int bgTop = getThemeBgTop();
            int bgBottom = getThemeBgBottom();
            Render2D.drawGradientRound(cardX, cardY, cardW, cardH, 5.0F, bgTop, bgTop, bgBottom, bgBottom);
            float curContentX = cardX + PAD_X;
            if (n.icon != null) {
                Fonts.drawIcon(n.icon, curContentX, centerY - ICON_SIZE / 2.0F - 0.2F, ICON_SIZE, ColorUtil.multiplyAlpha(n.iconColor, progress));
                curContentX += ICON_SIZE + ICON_GAP;
            }

            float textY = Fonts.SF_MEDIUM.centeredTextY(centerY, 7.0F);
            Fonts.drawString(Fonts.SF_MEDIUM, n.title, curContentX, textY, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, progress));
            curContentX += titleW + TEXT_GAP;

            Fonts.drawString(Fonts.SF_MEDIUM, n.description, curContentX, textY + 0.1F, 6.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));

            float circleCX = cardX + cardW - PAD_X - CIRCLE_R;
            float circleCY = centerY;
            drawSmoothRing(circleCX, circleCY, CIRCLE_R, 0.9F, n.getProgress(), ColorUtil.multiplyAlpha(Theme.getAccentColor(), progress), progress);
        }
    }

    private void drawSmoothRing(float cx, float cy, float radius, float thickness, float progress, int activeColor, float animAlpha) {
        int bgTrackColor = ColorUtil.rgba(255, 255, 255, (int) (18 * animAlpha));
        Render2D.drawCircleOutline(cx, cy, radius, thickness, bgTrackColor);
        float sweepAngle = 360.0F * Math.max(0.0F, Math.min(1.0F, progress));
        if (sweepAngle > 0.5F) {
            Render2D.drawArc(cx, cy, radius, thickness, -90.0F, sweepAngle, activeColor);
        }
    }

    private void checkPotionExpirations() {
        if (!elements.isEnabled(NotifType.POTIONS_EXPIRE) || mc.player == null) return;

        Map<Holder<MobEffect>, Integer> currentBeneficial = new HashMap<>();
        for (MobEffectInstance inst : mc.player.getActiveEffects()) {
            Holder<MobEffect> holder = inst.getEffect();
            if (holder.value().getCategory() == MobEffectCategory.BENEFICIAL) {
                int duration = inst.getDuration();
                currentBeneficial.put(holder, duration);

                if (duration <= 300 && duration > 20 && !warned15Sec.contains(holder)) {
                    warned15Sec.add(holder);
                    String effName = holder.value().getDisplayName().getString();
                    if (inst.getAmplifier() > 0) effName += " " + (inst.getAmplifier() + 1);
                    post(effName, "скоро закончится", IconUse.POTION, COLOR_POTION_WHITE, 3000L);
                } else if (duration > 300) {
                    warned15Sec.remove(holder);
                }
            }
        }

        for (Map.Entry<Holder<MobEffect>, Integer> entry : lastBeneficialEffects.entrySet()) {
            if (!currentBeneficial.containsKey(entry.getKey())) {
                warned15Sec.remove(entry.getKey());
                String effName = entry.getKey().value().getDisplayName().getString();
                post(effName, "закончился", IconUse.POTION, COLOR_POTION_WHITE, 2500L);
            }
        }

        lastBeneficialEffects.clear();
        lastBeneficialEffects.putAll(currentBeneficial);
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (!enabled || mc.level == null) return;

        if (elements.isEnabled(NotifType.TOTEM_POP) && event.getPacket() instanceof ClientboundEntityEventPacket packet) {
            if (packet.getEventId() == 35) {
                Entity entity = packet.getEntity(mc.level);
                if (entity instanceof Player player) {
                    long now = System.currentTimeMillis();
                    TotemData data = totemPops.getOrDefault(player.getUUID(), new TotemData(0, now));

                    if (now - data.lastPopTime > 120_000L) {
                        data.count = 0;
                    }

                    data.count++;
                    data.lastPopTime = now;
                    totemPops.put(player.getUUID(), data);

                    String targetName = InfoSpoof.filter(player.getGameProfile().name());
                    post(targetName, "потерял тотем x" + data.count, IconUse.CROSS, Theme.getAccentColor(), 3000L);
                }
            }
        }

        if (elements.isEnabled(NotifType.PLAYER_POTS) && event.getPacket() instanceof ClientboundUpdateMobEffectPacket packet) {
            Entity entity = mc.level.getEntity(packet.getEntityId());
            if (entity instanceof Player player && player != mc.player) {
                Holder<MobEffect> holder = packet.getEffect();
                String effName = holder.value().getDisplayName().getString();
                int amp = packet.getEffectAmplifier() + 1;
                int sec = packet.getEffectDurationTicks() / 20;
                String timeStr = String.format("%d:%02d", sec / 60, sec % 60);

                String targetName = InfoSpoof.filter(player.getGameProfile().name());
                post(targetName, effName + " " + amp + " (" + timeStr + ")", IconUse.POTION, COLOR_POTION_WHITE, 3000L);
            }
        }
    }
}