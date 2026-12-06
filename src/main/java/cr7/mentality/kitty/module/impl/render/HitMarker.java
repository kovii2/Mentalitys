package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.auxiliary.render.impl.GlowUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public final class HitMarker extends Module {

    private static final Identifier CROSS_TEXTURE = Identifier.fromNamespaceAndPath("mentality", "images/world/pt/cross.png");

    public final SliderSetting count = slider("Количество", 2.0F, 1.0F, 8.0F, 1.0F);
    public final SliderSetting lifetime = slider("Время жизни", 0.8F, 0.2F, 3.0F, 0.1F);
    public final SliderSetting size = slider("Размер", 24.0F, 5.0F, 60.0F, 1.0F);
    public final ModeSetting glowMode = mode("Свечение", "Оба", "Оба", "Bloom", "Sample", "Выкл");
    public final CheckBox themecolor = checkbox("Цвет от темы", true);
    public final ColorSetting customColor = color("Цвет", ColorUtil.rgba(255, 255, 255, 255)).visible(() -> !themecolor.getValue());

    private final List<MarkerInstance> markers = new ArrayList<>();

    public HitMarker() {
        super("HitMarker", "Отображает хитмаркеры", Category.RENDER);
        sub("World");
    }

    @Override
    protected void onDisable() {
        markers.clear();
    }

    private int getMarkerColor() {
        return this.themecolor.getValue() ? Theme.getAccentColor() : this.customColor.getValue();
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (!isEnabled() || event.getTarget() == null || mc.player == null) return;

        Entity target = event.getTarget();
        Vec3 playerEye = mc.player.getEyePosition();
        Vec3 lookDir = mc.player.getViewVector(1.0F);
        AABB bb = target.getBoundingBox();

        Optional<Vec3> rayHit = bb.clip(playerEye, playerEye.add(lookDir.scale(8.0)));
        Vec3 baseHitPos;

        if (rayHit.isPresent()) {
            baseHitPos = rayHit.get();
        } else {
            double distToTarget = playerEye.distanceTo(bb.getCenter());
            Vec3 projectedPos = playerEye.add(lookDir.scale(distToTarget));
            double hitX = Mth.clamp(projectedPos.x, bb.minX, bb.maxX);
            double hitY = Mth.clamp(projectedPos.y, bb.minY, bb.maxY);
            double hitZ = Mth.clamp(projectedPos.z, bb.minZ, bb.maxZ);
            baseHitPos = new Vec3(hitX, hitY, hitZ);
        }

        Vec3 viewDir = baseHitPos.subtract(playerEye).normalize();
        Vec3 right = viewDir.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 0.001) {
            right = new Vec3(1, 0, 0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(viewDir).normalize();

        int spawnCount = this.count.getValue().intValue();
        float life = this.lifetime.getValue();
        float baseSize = this.size.getValue();

        for (int i = 0; i < spawnCount; i++) {
            Vec3 markerPos;
            if (i == 0) {
                markerPos = baseHitPos;
            } else {
                double spreadRight = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.7;
                double spreadUp = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.6;
                markerPos = baseHitPos.add(right.scale(spreadRight)).add(up.scale(spreadUp));
            }

            markers.add(new MarkerInstance(markerPos, life, baseSize, getMarkerColor()));
        }
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        Minecraft mc = event.getClient();
        if (mc == null || mc.level == null || mc.player == null || markers.isEmpty()) return;

        var extractor = event.getGuiGraphicsExtractor();
        if (extractor == null) return;

        float dt = event.getDeltaTracker() != null ? event.getDeltaTracker().getGameTimeDeltaTicks() : 1.0F;
        float actualDt = Math.max(0.001F, Math.min(0.05F, dt * 0.05F));

        GlowUtil.GlowMode glow = GlowUtil.GlowMode.fromString(this.glowMode.getValue());
        Matrix3x2fStack pose = extractor.pose();

        Iterator<MarkerInstance> it = markers.iterator();
        while (it.hasNext()) {
            MarkerInstance m = it.next();

            if (m.update(actualDt)) {
                it.remove();
                continue;
            }

            Render3DUtil.ScreenPoint screenPos = Render3DUtil.projectToScreen(mc, m.pos);
            if (screenPos == null) continue;

            double dist = mc.player.getEyePosition().distanceTo(m.pos);
            if (dist <= 0.2) continue;

            float distanceFactor = (float) Math.max(0.3, Math.min(2.0, 5.0 / dist));
            float renderSize = m.size * distanceFactor;
            float halfSize = renderSize / 2.0F;

            float progress = m.life / m.maxLife;
            float alpha = (float) Math.sin((1.0F - progress) * Math.PI * 0.5);
            if (alpha <= 0.01F) continue;

            pose.pushMatrix();
            pose.translate(screenPos.x(), screenPos.y());

            GlowUtil.renderGlow(pose, renderSize, m.color, alpha, glow, false);

            int color = ColorUtil.multiplyAlpha(m.color, alpha);
            Render2D.drawTexture(CROSS_TEXTURE, -halfSize, -halfSize, renderSize, renderSize, 0.0F, color);

            pose.popMatrix();
        }
    }

    private static class MarkerInstance {
        public final Vec3 pos;
        public final float maxLife;
        public final float size;
        public final int color;
        public float life;

        public MarkerInstance(Vec3 pos, float maxLife, float size, int color) {
            this.pos = pos;
            this.life = 0.0F;
            this.maxLife = maxLife;
            this.size = size;
            this.color = color;
        }

        public boolean update(float dt) {
            this.life += dt;
            return this.life >= this.maxLife;
        }
    }
}