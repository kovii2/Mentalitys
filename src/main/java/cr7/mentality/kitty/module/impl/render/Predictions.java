package cr7.mentality.kitty.module.impl.render;

import com.mojang.blaze3d.platform.NativeImage;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.Render3D;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.MsdfFont;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.enjoy.event.list.Render3DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static cr7.mentality.auxiliary.client.clients.Theme.*;

public final class Predictions extends Module {

    private static final float PILL_HEIGHT = 22;
    private static final float RADIUS = 7;
    private static final float PADDING = 6;
    private static final float GAP = 5;
    private static final float ITEM_SIZE = 13;
    private static final float DIVIDER_HEIGHT = 10;
    private static final float TEXT_SIZE = 11f;

    private static final Identifier RAW_ARROW = Identifier.fromNamespaceAndPath("mentality", "images/world/tpdirarrowoverlay.png");
    private static Identifier CLEAN_ARROW = null;
    private static boolean arrowInitialized = false;

    public final MultiModeSetting projectiles = multiMode(
            "Снаряды",
            List.of("Эндер-перл", "Стрелы", "Трезубец"),
            "Эндер-перл", "Стрелы", "Трезубец"
    );

    public final MultiModeSetting info = multiMode(
            "Инфо",
            List.of("Иконка", "Название", "Время"),
            "Иконка", "Название", "Время"
    );

    public final CheckBox inFlight = checkbox("Летящие", true);
    public final CheckBox drawTrail = checkbox("Линия траектории", true);
    public final CheckBox throughWalls = checkbox("Сквозь стены", false).visible(drawTrail::getValue);
    public final CheckBox drawLanding = checkbox("Точка падения", true);
    public final CheckBox drawArrow = checkbox("Стрелочка", true);

    private final List<TrajectoryData> activeTrajectories = new ArrayList<>();

    public Predictions() {
        super("Predictions", "Куда летит слон", Category.RENDER);
        sub("Esp");
    }

    private record TrajectoryData(List<Vec3> points, Vec3 landingPos, ItemStack iconStack, String label, int ticksToLand, int color) {}

    @Override
    protected void onDisable() {
        activeTrajectories.clear();
    }

    private static void initArrowTexture() {
        if (arrowInitialized) return;
        CLEAN_ARROW = convertBlackToAlphaFlipped(RAW_ARROW, "clean_landing_arrow");
        arrowInitialized = true;
    }

    private static Identifier convertBlackToAlphaFlipped(Identifier rawId, String generatedName) {
        try {
            Optional<Resource> resource = mc.getResourceManager().getResource(rawId);
            if (resource.isEmpty()) return rawId;

            NativeImage original;
            try (InputStream in = resource.get().open()) {
                original = NativeImage.read(in);
            }

            int width = original.getWidth();
            int height = original.getHeight();
            NativeImage cleanImage = new NativeImage(width, height, true);

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int pixel = original.getPixel(x, y);
                    int r = pixel & 0xFF;
                    int g = (pixel >> 8) & 0xFF;
                    int b = (pixel >> 16) & 0xFF;
                    int a = (pixel >> 24) & 0xFF;
                    int luma = Math.max(r, Math.max(g, b));
                    int finalAlpha = (luma * a) / 255;
                    int newPixel = (finalAlpha << 24) | 0x00FFFFFF;

                    cleanImage.setPixel(x, height - 1 - y, newPixel);
                }
            }

            Identifier cleanId = Identifier.fromNamespaceAndPath("mentality", "textures/generated/" + generatedName + ".png");
            DynamicTexture dynTexture = new DynamicTexture(() -> generatedName, cleanImage);
            mc.getTextureManager().register(cleanId, dynTexture);

            return cleanId;
        } catch (Exception e) {
            e.printStackTrace();
            return rawId;
        }
    }

    @EventTarget
    public void onRender3D(Render3DEvent event) {
        if (mc.level == null || mc.player == null) return;

        updateTrajectories(mc);

        if (this.drawTrail.getValue() && !activeTrajectories.isEmpty()) {
            boolean passThrough = this.throughWalls.getValue();
            float width = 0.007F;
            for (TrajectoryData traj : activeTrajectories) {
                if (traj.points != null && traj.points.size() > 1) {
                    Render3D.drawTrajectory(traj.points, ColorUtil.WHITE, width, passThrough);
                }
            }
        }
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        if (!this.drawLanding.getValue() && !this.drawArrow.getValue()) return;
        if (mc == null || mc.player == null || mc.level == null) {
            activeTrajectories.clear();
            return;
        }

        if (activeTrajectories.isEmpty()) {
            updateTrajectories(mc);
        }

        if (activeTrajectories.isEmpty()) return;

        float guiScale = (float) mc.getWindow().getGuiScale();
        float unit = 1.0F / (guiScale > 0 ? guiScale : 1.0F);

        for (TrajectoryData traj : activeTrajectories) {
            if (traj.landingPos == null) continue;

            if (this.drawArrow.getValue()) {
                drawArrowIndicator(event, mc, traj, unit);
            }

            if (this.drawLanding.getValue()) {
                drawLandingTag(event, mc, traj, unit);
            }
        }
    }

    private void drawArrowIndicator(Render2DEvent event, Minecraft mc, TrajectoryData traj, float unit) {
        if (!arrowInitialized) {
            initArrowTexture();
        }

        Identifier arrowTex = CLEAN_ARROW != null ? CLEAN_ARROW : RAW_ARROW;

        double bob = Math.sin((System.currentTimeMillis() % 100000L) / 220.0) * 0.12;
        Vec3 arrowWorldPos = traj.landingPos.add(0.0D, 1.8D + bob, 0.0D);

        Render3DUtil.ScreenPoint arrowAnchor = Render3DUtil.projectToScreen(mc, arrowWorldPos);
        if (arrowAnchor == null) return;

        float arrowSize = 28.0F * unit;
        float half = arrowSize / 2.0F;

        var extractor = event.getGuiGraphicsExtractor();
        if (extractor != null) {
            Matrix3x2fStack pose = extractor.pose();
            pose.pushMatrix();
            pose.translate(arrowAnchor.x(), arrowAnchor.y());

            Render2D.drawTexture(arrowTex, -half, -half, arrowSize, arrowSize, 0.0F, ColorUtil.WHITE);

            pose.popMatrix();
        } else {
            Render2D.drawTexture(arrowTex, arrowAnchor.x() - half, arrowAnchor.y() - half, arrowSize, arrowSize, 0.0F, ColorUtil.WHITE);
        }
    }

    private void updateTrajectories(Minecraft mc) {
        activeTrajectories.clear();
        if (this.inFlight.getValue()) {
            simulateWorldEntities(mc);
        }
    }

    private void drawLandingTag(Render2DEvent event, Minecraft mc, TrajectoryData traj, float unit) {
        Vec3 hitPos = traj.landingPos.add(0.0D, 0.1D, 0.0D);
        Render3DUtil.ScreenPoint anchor = Render3DUtil.projectToScreen(mc, hitPos);
        if (anchor == null) return;

        MsdfFont font = Fonts.SF_MEDIUM;
        float textSize = TEXT_SIZE * unit;
        float itemSize = ITEM_SIZE * unit;
        float gap = GAP * unit;
        float dividerWidth = Math.max(1.0F, 1.0F * unit);
        float padding = PADDING * unit;

        boolean showIcon = this.info.isEnabled("Иконка") && !traj.iconStack.isEmpty();
        boolean showName = this.info.isEnabled("Название");
        boolean showTime = this.info.isEnabled("Время");

        String nameText = showName ? traj.label : null;
        float timeSeconds = traj.ticksToLand / 20.0F;
        String timeText = showTime ? String.format("%.1fs", timeSeconds) : null;

        float contentWidth = 0.0F;
        int elementCount = 0;

        if (showIcon) {
            contentWidth += itemSize;
            elementCount++;
        }
        if (nameText != null) {
            if (elementCount > 0) contentWidth += gap + dividerWidth + gap;
            contentWidth += font.getWidth(nameText, textSize);
            elementCount++;
        }
        if (timeText != null) {
            if (elementCount > 0) contentWidth += gap + dividerWidth + gap;
            contentWidth += font.getWidth(timeText, textSize);
            elementCount++;
        }

        if (elementCount == 0) return;

        float width = padding + contentWidth + padding;
        float pillHeight = PILL_HEIGHT * unit;

        float pillX = anchor.x() - width / 2.0F;
        float pillY = anchor.y() - pillHeight / 2.0F;
        float centerY = pillY + pillHeight / 2.0F;
        float textY = font.centeredTextY(centerY, textSize);

        Render2D.drawBlur(pillX, pillY, width, pillHeight, RADIUS * unit, 1, BG_COLOR, 1.0F);

        float cursor = pillX + padding;
        boolean hasPrev = false;

        if (showIcon) {
            Render2DUtil.flush();
            var extractor = event.getGuiGraphicsExtractor();
            if (extractor != null) {
                Matrix3x2fStack pose = extractor.pose();
                float itemScale = itemSize / 16.0F;
                float itemY = centerY - itemSize / 2.0F;

                pose.pushMatrix();
                pose.translate(cursor, itemY);
                pose.scale(itemScale, itemScale);
                extractor.item(traj.iconStack, 0, 0);
                pose.popMatrix();
            }
            cursor += itemSize;
            hasPrev = true;
        }

        if (nameText != null) {
            if (hasPrev) cursor = drawDivider(cursor, centerY, dividerWidth, gap, unit);
            Fonts.drawString(font, nameText, cursor, textY, textSize, ColorUtil.WHITE);
            cursor += font.getWidth(nameText, textSize);
            hasPrev = true;
        }

        if (timeText != null) {
            if (hasPrev) cursor = drawDivider(cursor, centerY, dividerWidth, gap, unit);
            Fonts.drawString(font, timeText, cursor, textY, textSize, ColorUtil.rgba(200, 200, 200, 255));
        }
    }

    private float drawDivider(float cursor, float centerY, float dividerWidth, float gap, float unit) {
        cursor += gap;
        float divH = DIVIDER_HEIGHT * unit;
        Render2D.drawRoundedRect(cursor, centerY - divH / 2.0F, dividerWidth, divH, 0.5F * unit, DIVIDER_COLOR);
        return cursor + dividerWidth + gap;
    }

    private void simulateWorldEntities(Minecraft mc) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity.isRemoved() || !entity.isAlive()) continue;

            Identifier id = EntityType.getKey(entity.getType());
            if (id == null) continue;
            String path = id.getPath();

            Vec3 pos = entity.position();
            Vec3 motion = entity.getDeltaMovement();
            if (motion.lengthSqr() < 0.0001D) continue;

            if (path.equals("ender_pearl") && this.projectiles.isEnabled("Эндер-перл")) {
                simulatePhysics(pos, motion, 0.03D, 0.99D, entity, new ItemStack(Items.ENDER_PEARL), "Перл", ColorUtil.rgba(180, 80, 255, 255));
            } else if ((path.equals("arrow") || path.equals("spectral_arrow")) && this.projectiles.isEnabled("Стрелы")) {
                simulatePhysics(pos, motion, 0.05D, 0.99D, entity, new ItemStack(Items.ARROW), "Стрела", ColorUtil.rgba(255, 200, 50, 255));
            } else if (path.equals("trident") && this.projectiles.isEnabled("Трезубец")) {
                simulatePhysics(pos, motion, 0.05D, 0.99D, entity, new ItemStack(Items.TRIDENT), "Трезубец", ColorUtil.rgba(60, 220, 220, 255));
            }
        }
    }

    private void simulatePhysics(Vec3 startPos, Vec3 initialMotion, double gravity, double drag, Entity source, ItemStack icon, String label, int color) {
        if (mc.level == null) return;

        double posX = startPos.x;
        double posY = startPos.y;
        double posZ = startPos.z;

        double velX = initialMotion.x;
        double velY = initialMotion.y;
        double velZ = initialMotion.z;

        List<Vec3> points = new ArrayList<>();
        points.add(new Vec3(posX, posY, posZ));
        Vec3 landingPos = null;
        int ticks = 0;

        for (int i = 0; i < 300; i++) {
            ticks++;
            Vec3 from = new Vec3(posX, posY, posZ);
            Vec3 to = new Vec3(posX + velX, posY + velY, posZ + velZ);

            ClipContext clipContext = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source);
            BlockHitResult blockHit = mc.level.clip(clipContext);
            EntityHitResult entityHit = traceEntity(mc, source, from, to);

            if (entityHit != null) {
                landingPos = entityHit.getLocation();
                points.add(landingPos);
                break;
            }

            if (blockHit.getType() != HitResult.Type.MISS) {
                landingPos = blockHit.getLocation();
                points.add(landingPos);
                break;
            }

            posX += velX;
            posY += velY;
            posZ += velZ;
            points.add(new Vec3(posX, posY, posZ));

            velX *= drag;
            velY *= drag;
            velZ *= drag;
            velY -= gravity;

            if (posY < mc.level.getMinY() - 20) {
                break;
            }
        }

        if (landingPos != null) {
            activeTrajectories.add(new TrajectoryData(points, landingPos, icon, label, ticks, color));
        }
    }

    private EntityHitResult traceEntity(Minecraft mc, Entity shooter, Vec3 start, Vec3 end) {
        AABB box = new AABB(start, end).inflate(0.5D);
        double minDistance = Double.MAX_VALUE;
        Entity target = null;
        Vec3 hitPos = null;

        Entity owner = (shooter instanceof Projectile proj) ? proj.getOwner() : shooter;

        for (Entity entity : mc.level.getEntities(shooter, box, e -> !e.isSpectator() && e.isPickable() && e.isAlive())) {
            if (entity == shooter || entity == owner) continue;
            if (entity == mc.player && (shooter == mc.player || owner == mc.player)) continue;

            AABB entityBox = entity.getBoundingBox().inflate(0.3D);
            Optional<Vec3> clip = entityBox.clip(start, end);
            if (clip.isPresent()) {
                double dist = start.distanceToSqr(clip.get());
                if (dist < minDistance) {
                    minDistance = dist;
                    target = entity;
                    hitPos = clip.get();
                }
            }
        }
        return target != null ? new EntityHitResult(target, hitPos) : null;
    }
}