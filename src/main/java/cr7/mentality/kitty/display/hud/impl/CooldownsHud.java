package cr7.mentality.kitty.display.hud.impl;

import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.enjoy.mixin.accessor.CooldownInstanceAccessor;
import cr7.mentality.enjoy.mixin.accessor.ItemCooldownsAccessor;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;

import java.util.*;

public final class CooldownsHud extends HudElement implements IMinecraft {

    private final ModeSetting shadowMode = mode("Shadow", "Theme", "Off", "Soft", "Theme", "Glow");

    private static final float CORNER_RADIUS = 5.0F;
    private static final float ROW_H = 14.5F;
    private static final float ROW_GAP = 2.0F;
    private static final float PAD_X = 4.5F;
    private static final float PAD_Y = 3.5F;

    private static final List<Item> EXCLUDED = List.of(
            Items.SLIME_BLOCK,
            Items.FIREWORK_ROCKET,
            Items.WATER_BUCKET,
            Items.HONEY_BLOCK
    );

    private static class CdInfo {
        final float remainingSec;
        final float maxSec;

        float formattedFor = Float.NaN;
        String formatted = "";

        CdInfo(float rem, float max) {
            this.remainingSec = rem;
            this.maxSec = max;
        }
    }

    private final Map<Item, CdInfo> activeCooldowns = new LinkedHashMap<>();

    private static final Map<Item, CdInfo> DEMO_COOLDOWNS = new LinkedHashMap<>();

    static {
        DEMO_COOLDOWNS.put(Items.GOLDEN_APPLE, new CdInfo(2.4F, 4.0F));
        DEMO_COOLDOWNS.put(Items.ENDER_PEARL, new CdInfo(8.5F, 15.0F));
        DEMO_COOLDOWNS.put(Items.CHORUS_FRUIT, new CdInfo(1.1F, 2.5F));
    }

    public CooldownsHud() {
        super("cooldowns", "Cooldowns", 10.0F, 80.0F, 92.0F, ROW_H);
    }


    private int getThemeShadowColor(float alphaMult) {
        int accent = Theme.getAccentColor();
        return switch (shadowMode.getValue()) {
            case "Soft" -> ColorUtil.withAlpha(Theme.SHADOW, (int) (65 * alphaMult));
            case "Theme" -> ColorUtil.withAlpha(accent, (int) (115 * alphaMult));
            case "Glow" -> ColorUtil.withAlpha(accent, (int) (175 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (shadowMode.getValue()) {
            case "Soft" -> 5.0F;
            case "Theme" -> 7.5F;
            case "Glow" -> 10.0F;
            default -> 0.0F;
        };
    }

    @Override
    public boolean shouldRender() {
        if (!enabled || mc.player == null) return false;
        updateActiveCooldowns();
        boolean inEdit = HudManager.getInstance().isDraggableScreenOpen();
        return inEdit || !activeCooldowns.isEmpty();
    }

    @Override
    public void draw(Render2DEvent event) {
        boolean inEdit = HudManager.getInstance().isDraggableScreenOpen();
        Map<Item, CdInfo> displayMap = activeCooldowns;

        if (displayMap.isEmpty() && inEdit) {
            displayMap = DEMO_COOLDOWNS;
        }

        if (displayMap.isEmpty()) return;

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();

        float iconSize = 11.0F;
        float ringRadius = 3.5F;
        float ringThickness = 1.1F;
        float pillH = 10.0F;
        float pillRadius = 2.8F;

        float maxNameW = 0.0F;
        float maxPillW = 0.0F;

        for (Map.Entry<Item, CdInfo> entry : displayMap.entrySet()) {
            ItemStack stack = entry.getKey().getDefaultInstance();
            String name = stack.getHoverName().getString();
            float nw = Fonts.SF_MEDIUM.getWidth(name, 7.0F);
            if (nw > maxNameW) maxNameW = nw;

            String timeStr = cachedFormat(entry.getValue());
            float tw = Fonts.SF_MEDIUM.getWidth(timeStr, 6.5F);
            float pw = tw + 6.0F;
            if (pw > maxPillW) maxPillW = pw;
        }

        maxNameW = Math.min(maxNameW, 62.0F);

        float totalW = Math.max(90.0F, PAD_X + iconSize + 4.0F + maxNameW + 6.0F + maxPillW + 3.5F + (ringRadius * 2.0F) + PAD_X);
        float totalH = PAD_Y * 2.0F + (displayMap.size() * ROW_H) + ((displayMap.size() - 1) * ROW_GAP);

        draggable.setSize(totalW, totalH, screenW, screenH);

        float x = getX();
        float y = getY();
        int themeAccent = Theme.getAccentColor();

        if (!shadowMode.is("Off")) {
            Render2D.drawShadow(x, y, totalW, totalH, CORNER_RADIUS, getShadowRadius(), getThemeShadowColor(1.0F));
        }
        Render2D.drawBlur(x, y, totalW, totalH, CORNER_RADIUS, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), 1.0F);
        Render2D.drawGradientRound(x, y, totalW, totalH, CORNER_RADIUS, getThemeBgTop(), getThemeBgTop(), getThemeBgBottom(), getThemeBgBottom());

        var extractor = event.getGuiGraphicsExtractor();

        float curY = y + PAD_Y;
        for (Map.Entry<Item, CdInfo> entry : displayMap.entrySet()) {
            Item item = entry.getKey();
            CdInfo cd = entry.getValue();
            ItemStack stack = item.getDefaultInstance();
            String name = stack.getHoverName().getString();

            float iconX = x + PAD_X;
            float iconY = curY + (ROW_H - iconSize) / 2.0F;
            if (extractor != null) {
                Render2DUtil.flush();
                extractor.pose().pushMatrix();
                extractor.pose().translate(iconX, iconY);
                extractor.pose().scale(iconSize / 16.0F, iconSize / 16.0F);
                extractor.item(stack, 0, 0);
                extractor.pose().popMatrix();
                Render2DUtil.flush();
            }

            float ringCenterX = x + totalW - PAD_X - ringRadius;
            float ringCenterY = curY + ROW_H / 2.0F;

            Render2D.drawCircleOutline(ringCenterX, ringCenterY, ringRadius, ringThickness,
                    ColorUtil.withAlpha(themeAccent, 45));

            float progress = Mth.clamp(cd.remainingSec / Math.max(0.1F, cd.maxSec), 0.0F, 1.0F);
            if (progress > 0.005F) {
                Render2D.drawArc(ringCenterX, ringCenterY, ringRadius, ringThickness,
                        -90.0F, 360.0F * progress, themeAccent);
            }

            String timeStr = cachedFormat(cd);
            float tw = Fonts.SF_MEDIUM.getWidth(timeStr, 6.5F);
            float pillW = tw + 6.0F;
            float pillX = (ringCenterX - ringRadius) - 3.5F - pillW;
            float pillY = curY + (ROW_H - pillH) / 2.0F;

            Render2D.drawRoundedRect(pillX, pillY, pillW, pillH, pillRadius, getSlotBg());
            Fonts.drawString(Fonts.SF_MEDIUM, timeStr, pillX + 3.0F, pillY + pillH / 2.0F - 2.9F, 6.5F, themeAccent);
            float nameX = iconX + iconSize + 4.0F;
            float maxAllowedNameW = pillX - 3.5F - nameX;
            String displayName = name;
            if (Fonts.SF_MEDIUM.getWidth(name, 7.0F) > maxAllowedNameW) {
                float dotsW = Fonts.SF_MEDIUM.getWidth("...", 7.0F);
                if (maxAllowedNameW > dotsW) {
                    displayName = Fonts.SF_MEDIUM.trimToWidth(name, maxAllowedNameW - dotsW, 7.0F) + "...";
                } else {
                    displayName = Fonts.SF_MEDIUM.trimToWidth(name, maxAllowedNameW, 7.0F);
                }
            }
            Fonts.drawString(Fonts.SF_MEDIUM, displayName, nameX, curY + ROW_H / 2.0F - 3.2F, 7.0F, Theme.TEXT_MAIN);

            curY += ROW_H + ROW_GAP;
        }
    }

    private static String cachedFormat(CdInfo info) {
        float step = Math.round(info.remainingSec * 10.0F) / 10.0F;
        if (info.formattedFor != step) {
            info.formattedFor = step;
            info.formatted = formatTime(info.remainingSec);
        }
        return info.formatted;
    }

    private static String formatTime(float sec) {
        if (sec >= 60.0F) {
            int m = (int) (sec / 60.0F);
            int s = (int) (sec % 60.0F);
            return String.format(Locale.US, "%02d:%02d", m, s);
        }
        return String.format(Locale.US, "%.1fs", sec);
    }

    private void updateActiveCooldowns() {
        activeCooldowns.clear();
        LocalPlayer player = mc.player;
        if (player == null) return;

        try {
            ItemCooldownsAccessor acc = (ItemCooldownsAccessor) player.getCooldowns();
            Map<Item, Object> map = acc.getCooldowns();
            int currentTick = acc.getTickCount();

            for (Map.Entry<?, ?> e : map.entrySet()) {
                Object key = e.getKey();
                if (key == null) continue;

                Item item = resolveItemFromKey(key);
                if (item != null && !EXCLUDED.contains(item)) {
                    CooldownInstanceAccessor inst = (CooldownInstanceAccessor) e.getValue();
                    int remTicks = inst.getEndTime() - currentTick;
                    if (remTicks > 0) {
                        float maxTicks = (float) (inst.getEndTime() - inst.getStartTime());
                        activeCooldowns.put(item, new CdInfo(remTicks / 20.0F, Math.max((float) remTicks, maxTicks) / 20.0F));
                    }
                }
            }
        } catch (Throwable t) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (!stack.isEmpty() && !EXCLUDED.contains(stack.getItem())) {
                    if (player.getCooldowns().isOnCooldown(stack)) {
                        Item item = stack.getItem();
                        float pct = player.getCooldowns().getCooldownPercent(stack, 0.0F);
                        if (pct > 0.0F && !activeCooldowns.containsKey(item)) {
                            activeCooldowns.put(item, new CdInfo(pct * 15.0F, 15.0F));
                        }
                    }
                }
            }
        }
    }

    private Item resolveItemFromKey(Object key) {
        if (key instanceof Item item) {
            return item;
        }
        String keyStr = key.toString();
        for (Item item : BuiltInRegistries.ITEM) {
            Object id = BuiltInRegistries.ITEM.getKey(item);
            if (id != null) {
                String idStr = id.toString();
                if (idStr.equals(keyStr) || idStr.endsWith(":" + keyStr)) {
                    return item;
                }
            }
        }
        return null;
    }
}