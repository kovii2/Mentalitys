package cr7.mentality.kitty.module.impl.render;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PlayerUseItem extends Module {

    public final MultiModeSetting filter = multiMode("Показывать", "Оружие", "Зелья", "Еда", "Прочее");
    public final CheckBox showSelf = checkbox("На себе", false);
    public final SliderSetting scaleSetting = slider("Размер", 1.0F, 0.5F, 1.5F, 0.05F);
    public final SliderSetting distance = slider("Дистанция", 48.0F, 8.0F, 96.0F, 2.0F);

    private   int BG_COLOR = ColorUtil.rgba(14, 14, 18, 220);
    private  int SHADOW_COLOR = ColorUtil.rgba(0, 0, 0,80 );

    private final Map<UUID, TrackedUse> trackedPlayers = new HashMap<>();

    private static class TrackedUse {
        final Animation scaleAnim = new Animation(0.0F, 0.22F);
        final Animation progressAnim = new Animation(0.0F, 0.18F);
        ItemStack stack = ItemStack.EMPTY;
        boolean active = false;
    }

    private record RenderEntry(float cx, float cy, float progress, float scale, ItemStack stack) {}

    public PlayerUseItem() {
        super("PlayerUseItem", "Показивает че юзает игрок", Category.RENDER);sub("Esp");
    }

    @Override
    protected void onDisable() {
        trackedPlayers.clear();
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        Minecraft mc = event.getClient();
        if (mc == null || mc.level == null || mc.player == null) {
            trackedPlayers.clear();
            return;
        }

        var extractor = event.getGuiGraphicsExtractor();
        float tickDelta = event.getDeltaTracker() != null
                ? event.getDeltaTracker().getGameTimeDeltaPartialTick(false)
                : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);

        float guiScale = (float) mc.getWindow().getGuiScale();
        float unit = this.scaleSetting.getValue() / (guiScale > 0 ? guiScale : 1.0F);
        double maxDistSq = distance.getValue() * distance.getValue();

        List<RenderEntry> toRender = new ArrayList<>();

        for (Player player : mc.level.players()) {
            if (player == null || !player.isAlive()) continue;

            if (player == mc.player) {
                if (!showSelf.getValue() || mc.options.getCameraType().isFirstPerson()) {
                    continue;
                }
            }

            if (mc.player.distanceToSqr(player) > maxDistSq) continue;

            TrackedUse data = trackedPlayers.computeIfAbsent(player.getUUID(), k -> new TrackedUse());

            ItemUseInfo info = getUseInfo(player, tickDelta);

            if (info != null) {
                data.active = true;
                data.stack = info.stack;
                data.scaleAnim.setTarget(1.0F);
                data.progressAnim.setTarget(info.progress);
            } else {
                data.active = false;
                data.scaleAnim.setTarget(0.0F);
            }

            data.scaleAnim.update();
            data.progressAnim.update();

            float animScale = data.scaleAnim.getValue();
            if (animScale <= 0.01F || data.stack.isEmpty()) continue;

            Vec3 bodyPosition = Render3DUtil.interpolatedPosition(player, tickDelta)
                    .add(0.0D, player.getBbHeight() * 0.5D, 0.0D);

            Render3DUtil.ScreenPoint anchor = Render3DUtil.projectToScreen(mc, bodyPosition);
            if (anchor == null) continue;

            toRender.add(new RenderEntry(anchor.x(), anchor.y(), data.progressAnim.getValue(), animScale * unit, data.stack));
        }

        trackedPlayers.entrySet().removeIf(entry -> entry.getValue().scaleAnim.getValue() <= 0.01F && !entry.getValue().active);

        if (toRender.isEmpty()) return;

        for (RenderEntry e : toRender) {
            renderBadgeBackground(e.cx, e.cy, e.progress, e.scale);
        }

        Render2DUtil.flush();

        if (extractor != null) {
            Matrix3x2fStack pose = extractor.pose();
            float baseItemSize = 16.0F;

            for (RenderEntry e : toRender) {
                float itemDisplaySize = 16.0F * e.scale;
                float itemScale = itemDisplaySize / baseItemSize;
                float itemX = e.cx - (itemDisplaySize / 2.0F);
                float itemY = e.cy - (itemDisplaySize / 2.0F);

                pose.pushMatrix();
                pose.translate(itemX, itemY);
                pose.scale(itemScale, itemScale);
                extractor.item(e.stack, 0, 0);
                pose.popMatrix();
            }
        }
    }

    private void renderBadgeBackground(float cx, float cy, float progress, float scale) {
        float size = 28.0F * scale;
        float radius = size / 2.0F;
        float x = cx - radius;
        float y = cy - radius;

        int accent = Theme.getAccentColor();

        Render2D.drawShadow(x, y, size, size, 5.0F * scale, 8.0F * scale, ColorUtil.multiplyAlpha(SHADOW_COLOR, Math.min(1.0F, scale)));
        Render2D.drawBlur(x, y, size, size, radius, 1, ColorUtil.multiplyAlpha(BG_COLOR, Math.min(1.0F, scale)), Math.min(1.0F, scale));
        Render2D.drawRoundedRect(x, y, size, size, radius, ColorUtil.multiplyAlpha(BG_COLOR, Math.min(1.0F, scale)));
        float ringRadius = radius - (1.5F * scale);
        drawProgressRing(cx, cy, ringRadius, 2.0F * scale, progress, Math.min(1.0F, scale), accent);
    }

    private void drawProgressRing(float cx, float cy, float radius, float thickness, float progress, float alpha, int accent) {
        int trackColor = ColorUtil.rgba(255, 255, 255, (int) (32 * alpha));
        drawArcPoints(cx, cy, radius, thickness, 0.0F, 360.0F, trackColor);

        if (progress > 0.01F) {
            int fillCol = progress >= 0.98F
                    ? ColorUtil.rgba(90, 235, 130, (int) (255 * alpha))
                    : ColorUtil.withAlpha(accent, (int) (240 * alpha));
            drawArcPoints(cx, cy, radius, thickness, -90.0F, progress * 360.0F, fillCol);
        }
    }

    private void drawArcPoints(float cx, float cy, float radius, float thickness, float startAngle, float sweepAngle, int color) {
        int steps = (int) Math.max(16, Math.abs(sweepAngle) / 4.0F);
        float stepAngle = sweepAngle / (float) steps;

        for (int i = 0; i <= steps; i++) {
            float angle = (float) Math.toRadians(startAngle + (i * stepAngle));
            float px = cx + (float) Math.cos(angle) * radius;
            float py = cy + (float) Math.sin(angle) * radius;
            Render2D.drawCircle(px, py, thickness / 2.0F, color);
        }
    }

    private ItemUseInfo getUseInfo(Player player, float tickDelta) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();

        if (filter.isEnabled("Оружие")) {
            if (main.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(main)) {
                return new ItemUseInfo(main, 1.0F);
            }
            if (off.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(off)) {
                return new ItemUseInfo(off, 1.0F);
            }
        }

        if (player.isUsingItem()) {
            ItemStack stack = player.getUseItem();
            if (stack.isEmpty()) return null;

            float useTime = (float) player.getTicksUsingItem() + tickDelta;
            int maxDuration = stack.getUseDuration(player);
            ItemUseAnimation anim = stack.getUseAnimation();

            if (anim == ItemUseAnimation.DRINK && filter.isEnabled("Зелья")) {
                float prog = maxDuration > 0 ? useTime / (float) maxDuration : 0.0F;
                return new ItemUseInfo(stack, Mth.clamp(prog, 0.0F, 1.0F));
            }

            if (anim == ItemUseAnimation.EAT && filter.isEnabled("Еда")) {
                float prog = maxDuration > 0 ? useTime / (float) maxDuration : 0.0F;
                return new ItemUseInfo(stack, Mth.clamp(prog, 0.0F, 1.0F));
            }

            if (filter.isEnabled("Оружие")) {
                if (stack.getItem() instanceof BowItem || anim == ItemUseAnimation.BOW) {
                    return new ItemUseInfo(stack, Mth.clamp(useTime / 20.0F, 0.0F, 1.0F));
                }
                if (stack.getItem() instanceof TridentItem || anim == ItemUseAnimation.SPEAR) {
                    return new ItemUseInfo(stack, Mth.clamp(useTime / 10.0F, 0.0F, 1.0F));
                }
                if (stack.getItem() instanceof CrossbowItem || anim == ItemUseAnimation.CROSSBOW) {
                    int chargeTime = CrossbowItem.getChargeDuration(stack, player);
                    float prog = chargeTime > 0 ? useTime / (float) chargeTime : 0.0F;
                    return new ItemUseInfo(stack, Mth.clamp(prog, 0.0F, 1.0F));
                }
            }

            if (filter.isEnabled("Прочее")) {
                float prog = maxDuration > 0 ? useTime / (float) maxDuration : 0.0F;
                return new ItemUseInfo(stack, Mth.clamp(prog, 0.0F, 1.0F));
            }
        }

        return null;
    }

    private record ItemUseInfo(ItemStack stack, float progress) {}
}