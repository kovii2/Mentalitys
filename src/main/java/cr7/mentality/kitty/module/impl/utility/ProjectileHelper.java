package cr7.mentality.kitty.module.impl.utility;

import com.mojang.blaze3d.platform.NativeImage;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.auxiliary.render.Render3D;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.MsdfFont;
import cr7.mentality.cc.Angle;
import cr7.mentality.cc.RotationHandler;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.enjoy.event.list.Render3DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.HeaderSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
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

import static cr7.mentality.auxiliary.client.clients.Theme.BG_COLOR;
import static cr7.mentality.auxiliary.client.clients.Theme.DIVIDER_COLOR;

public final class ProjectileHelper extends Module {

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

    private final HeaderSetting aimbotHeader = header("AimBot");
    public final CheckBox aimbot = checkbox("Aim Bot", true);
    public final MultiModeSetting aimWeapons = multiMode("Weapon", "Bow", "Trident", "CrossBow").visible(aimbot::getValue);
    public final SliderSetting fov = slider("Fov", 90.0f, 10.0f, 360.0f, 5.0f).visible(aimbot::getValue);
    public final SliderSetting range = slider("Distance search", 40.0f, 10.0f, 80.0f, 1.0f).visible(aimbot::getValue);
    public final CheckBox targetPredict = checkbox("Predicts", true).visible(aimbot::getValue);
    public final ModeSetting targetType = mode("Targets", "Players", "Players", "All", "Mobs").visible(aimbot::getValue);

    private final HeaderSetting renderHeader = header("Отображение");
    public final MultiModeSetting display = multiMode(
            "Визуал",
            List.of("Неймтаг", "Линия траектории"),
            "Неймтаг", "Линия траектории"
    );
    public final MultiModeSetting items = multiMode(
            "Предметы",
            List.of("Лук", "Арбалет", "Трезубец", "Эндер-перл", "Зелья", "Прочее"),
            "Лук", "Арбалет", "Трезубец", "Эндер-перл"
    );
    public final CheckBox onlyOnUse = checkbox("Только при зажатии", false);
    public final CheckBox throughWalls = checkbox("Сквозь стены", false).visible(() -> display.isEnabled("Линия траектории"));
    public final SliderSetting lineWidth = slider("Толщина линии", 1.0f, 0.5f, 3.0f, 0.1f).visible(() -> display.isEnabled("Линия траектории"));
    public final CheckBox drawArrow = checkbox("Стрелочка", true).visible(() -> display.isEnabled("Неймтаг"));

    private final List<Vec3> currentPoints = new ArrayList<>();
    private Vec3 currentLandingPos = null;
    private Vec3 currentLandingNormal = null;
    private boolean currentLandingOnEntity = false;
    private int currentTicksToLand = 0;
    private boolean wasAiming = false;

    public ProjectileHelper() {
        super("ProjectileHelper", "Помощник в кидании", Category.UTILITY);
        sub("Misc");
    }

    @Override
    protected void onDisable() {
        currentPoints.clear();
        currentLandingPos = null;
        currentLandingNormal = null;
        currentLandingOnEntity = false;
        currentTicksToLand = 0;
        if (wasAiming || RotationHandler.isActive()) {
            RotationHandler.disengage("Instant");
        }
        wasAiming = false;
    }

    public record ProjectileProps(double gravity, double drag, double velocity, float pitchOffset) {}

    private ProjectileProps getHeldItemProps(Player player, ItemStack stack) {
        if (stack.isEmpty()) return null;

        if (stack.getItem() instanceof BowItem) {
            float pull = 1.0F;
            if (player.isUsingItem() && player.getUseItem() == stack) {
                int useTicks = player.getTicksUsingItem();
                pull = BowItem.getPowerForTime(useTicks);
            }
            return new ProjectileProps(0.05D, 0.99D, pull * 3.0D, 0.0F);
        }
        if (stack.getItem() instanceof CrossbowItem) {
            if (CrossbowItem.isCharged(stack)) {
                return new ProjectileProps(0.05D, 0.99D, 3.15D, 0.0F);
            }
            return null;
        }
        if (stack.getItem() instanceof TridentItem) {
            float pull = 1.0F;
            if (player.isUsingItem() && player.getUseItem() == stack) {
                int useTicks = player.getTicksUsingItem();
                pull = Math.min(useTicks / 10.0F, 1.0F);
            }
            return new ProjectileProps(0.05D, 0.99D, pull * 2.5D, 0.0F);
        }
        if (stack.is(Items.ENDER_PEARL) || stack.is(Items.SNOWBALL) || stack.is(Items.EGG)) {
            return new ProjectileProps(0.03D, 0.99D, 1.5D, 0.0F);
        }
        if (stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION) || stack.is(Items.EXPERIENCE_BOTTLE)) {
            return new ProjectileProps(0.05D, 0.99D, 0.5D, -20.0F);
        }
        if (stack.is(Items.WIND_CHARGE)) {
            return new ProjectileProps(0.00D, 1.0D, 1.5D, 0.0F);
        }

        return null;
    }

    private boolean isItemAllowed(ItemStack stack) {
        if (stack.isEmpty()) return false;

        if (onlyOnUse.getValue() && mc.player != null) {
            if (stack.getItem() instanceof BowItem || stack.getItem() instanceof TridentItem) {
                if (!mc.player.isUsingItem()) return false;
            } else if (stack.getItem() instanceof CrossbowItem) {
                if (!CrossbowItem.isCharged(stack)) return false;
            }
        }

        if (stack.getItem() instanceof BowItem) return items.isEnabled("Лук");
        if (stack.getItem() instanceof CrossbowItem) return items.isEnabled("Арбалет");
        if (stack.getItem() instanceof TridentItem) return items.isEnabled("Трезубец");
        if (stack.is(Items.ENDER_PEARL)) return items.isEnabled("Эндер-перл");
        if (stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION) || stack.is(Items.EXPERIENCE_BOTTLE)) {
            return items.isEnabled("Зелья");
        }
        if (stack.is(Items.SNOWBALL) || stack.is(Items.EGG) || stack.is(Items.WIND_CHARGE)) {
            return items.isEnabled("Прочее");
        }
        return false;
    }

    private ItemStack getValidHeldItem(Player player) {
        ItemStack main = player.getMainHandItem();
        if (getHeldItemProps(player, main) != null) return main;
        ItemStack off = player.getOffhandItem();
        if (getHeldItemProps(player, off) != null) return off;
        return ItemStack.EMPTY;
    }

    private boolean isWeaponCharging(Player player, ItemStack stack) {
        if (stack.getItem() instanceof BowItem && aimWeapons.isEnabled("Bow")) {
            return player.isUsingItem();
        }
        if (stack.getItem() instanceof TridentItem && aimWeapons.isEnabled("Trident")) {
            return player.isUsingItem();
        }
        if (stack.getItem() instanceof CrossbowItem && aimWeapons.isEnabled("CrossBow")) {
            return CrossbowItem.isCharged(stack) && mc.options.keyUse.isDown();
        }
        return false;
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE || !inGame() || player() == null) return;

        LocalPlayer player = player();
        ItemStack held = getValidHeldItem(player);

        boolean isCharging = !held.isEmpty() && isWeaponCharging(player, held);

        if (isCharging && aimbot.getValue()) {
            ProjectileProps props = getHeldItemProps(player, held);
            LivingEntity target = findAimbotTarget();

            if (props != null && target != null) {
                Vec3 startEye = player.getEyePosition();
                Vec3 targetPos = target.position().add(0, target.getBbHeight() * 0.55, 0);

                if (targetPredict.getValue()) {
                    double distance = startEye.distanceTo(targetPos);
                    double travelTicks = distance / Math.max(props.velocity, 0.1);
                    Vec3 motion = target.getDeltaMovement();
                    targetPos = targetPos.add(motion.scale(travelTicks));
                }

                float[] angles = calculateTrajectoryAngles(startEye, targetPos, props);
                if (angles != null) {
                    float fovDiff = getFovDifference(angles[0], angles[1]);
                    if (fovDiff <= this.fov.getValue() / 2.0F) {
                        RotationHandler.setRotation(new Angle(angles[0], angles[1]));
                        wasAiming = true;
                        return;
                    }
                }
            }
        }

        if (wasAiming) {
            wasAiming = false;
            RotationHandler.disengage("Smooth");
        }
    }

    private LivingEntity findAimbotTarget() {
        if (mc.level == null || mc.player == null) return null;

        LivingEntity best = null;
        float minFov = Float.MAX_VALUE;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity living) || e == mc.player || !living.isAlive()) continue;

            if (targetType.is("Players") && !(living instanceof Player)) continue;
            if (targetType.is("Mobs") && !(living instanceof Monster)) continue;

            double dist = mc.player.distanceTo(living);
            if (dist > range.getValue()) continue;

            Vec3 diff = living.position().subtract(mc.player.position());
            float yaw = (float) Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0F;
            float pitch = (float) -Math.toDegrees(Math.atan2(diff.y, Math.hypot(diff.x, diff.z)));

            float fovDiff = getFovDifference(yaw, pitch);
            if (fovDiff <= this.fov.getValue() / 2.0F && fovDiff < minFov) {
                minFov = fovDiff;
                best = living;
            }
        }
        return best;
    }

    private float getFovDifference(float targetYaw, float targetPitch) {
        float curYaw = RotationHandler.isActive() ? RotationHandler.getServerYaw() : player().getYRot();
        float curPitch = RotationHandler.isActive() ? RotationHandler.getServerPitch() : player().getXRot();
        float deltaYaw = Math.abs(Mth.wrapDegrees(targetYaw - curYaw));
        float deltaPitch = Math.abs(targetPitch - curPitch);
        return (float) Math.hypot(deltaYaw, deltaPitch);
    }

    private float[] calculateTrajectoryAngles(Vec3 from, Vec3 to, ProjectileProps props) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double distHoriz = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;

        double v = props.velocity;
        double g = props.gravity;

        if (g <= 0.0001) {
            float pitch = (float) -Math.toDegrees(Math.atan2(dy, distHoriz));
            return new float[]{yaw, pitch};
        }

        double v2 = v * v;
        double v4 = v2 * v2;
        double root = v4 - g * (g * distHoriz * distHoriz + 2.0 * dy * v2);

        if (root < 0) return null;

        double pitchRad = Math.atan((v2 - Math.sqrt(root)) / (g * distHoriz));
        float pitch = (float) -Math.toDegrees(pitchRad) + props.pitchOffset;

        return new float[]{yaw, pitch};
    }

    @EventTarget
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.level == null) return;

        ItemStack held = getValidHeldItem(mc.player);
        if (held.isEmpty() || !isItemAllowed(held)) {
            currentPoints.clear();
            currentLandingPos = null;
            currentLandingNormal = null;
            currentLandingOnEntity = false;
            return;
        }

        ProjectileProps props = getHeldItemProps(mc.player, held);
        if (props == null) return;

        float tickDelta = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        simulateHandPhysics(mc.player, props, tickDelta);

        if (this.display.isEnabled("Линия траектории") && currentPoints.size() > 1) {
            float width = 1.05F * this.lineWidth.getValue();
            boolean passThrough = this.throughWalls.getValue();
            Render3D.drawTrajectory(currentPoints, ColorUtil.WHITE, width, passThrough, 0.0F);
        }

        if (this.display.isEnabled("Линия траектории") && currentLandingPos != null) {
            boolean onEntity = this.currentLandingOnEntity;
            Render3D.drawDiamond(
                    currentLandingPos,
                    this.currentLandingNormal,
                    0.42F,
                    onEntity ? Render3D.argb(0.32F, 0.85F, 0.20F, 0.20F) : Render3D.argb(0.28F, 0.50F, 0.66F, 0.92F),
                    onEntity ? Render3D.argb(0.95F, 1.00F, 0.35F, 0.35F) : Render3D.argb(0.95F, 0.90F, 0.95F, 1.0F),
                    this.throughWalls.getValue()
            );
        }
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        if (mc == null || mc.player == null || mc.level == null) return;
        if (!this.display.isEnabled("Неймтаг")) return;

        ItemStack held = getValidHeldItem(mc.player);
        if (held.isEmpty() || !isItemAllowed(held)) return;

        ProjectileProps props = getHeldItemProps(mc.player, held);
        if (props == null) return;

        if (currentLandingPos == null) {
            float tickDelta = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            simulateHandPhysics(mc.player, props, tickDelta);
        }

        if (currentLandingPos == null) return;

        float guiScale = (float) mc.getWindow().getGuiScale();
        float unit = 1.0F / (guiScale > 0 ? guiScale : 1.0F);

        if (this.drawArrow.getValue()) {
            drawArrowIndicator(event, mc, currentLandingPos, unit);
        }

        drawLandingTag(event, mc, currentLandingPos, getDisplayStack(held), getItemLabel(held), unit);
    }

    private static void initArrowTexture() {
        if (arrowInitialized) return;
        CLEAN_ARROW = convertBlackToAlphaFlipped(RAW_ARROW, "clean_landing_arrow_helper");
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

    private void drawArrowIndicator(Render2DEvent event, Minecraft mc, Vec3 landingPos, float unit) {
        if (!arrowInitialized) {
            initArrowTexture();
        }

        Identifier arrowTex = CLEAN_ARROW != null ? CLEAN_ARROW : RAW_ARROW;

        double bob = Math.sin((System.currentTimeMillis() % 100000L) / 220.0) * 0.12;
        Vec3 arrowWorldPos = landingPos.add(0.0D, 1.8D + bob, 0.0D);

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

    private void drawLandingTag(Render2DEvent event, Minecraft mc, Vec3 landingPos, ItemStack iconStack, String nameText, float unit) {
        Vec3 hitPos = landingPos.add(0.0D, 0.1D, 0.0D);
        Render3DUtil.ScreenPoint anchor = Render3DUtil.projectToScreen(mc, hitPos);
        if (anchor == null) return;

        MsdfFont font = Fonts.SF_MEDIUM;
        float textSize = TEXT_SIZE * unit;
        float itemSize = ITEM_SIZE * unit;
        float gap = GAP * unit;
        float dividerWidth = Math.max(1.0F, 1.0F * unit);
        float padding = PADDING * unit;

        boolean showIcon = iconStack != null && !iconStack.isEmpty();
        boolean showName = nameText != null && !nameText.isEmpty();

        float contentWidth = 0.0F;
        int elementCount = 0;

        if (showIcon) {
            contentWidth += itemSize;
            elementCount++;
        }
        if (showName) {
            if (elementCount > 0) contentWidth += gap + dividerWidth + gap;
            contentWidth += font.getWidth(nameText, textSize);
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
                extractor.item(iconStack, 0, 0);
                pose.popMatrix();
            }
            cursor += itemSize;
            hasPrev = true;
        }

        if (showName) {
            if (hasPrev) cursor = drawDivider(cursor, centerY, dividerWidth, gap, unit);
            Fonts.drawString(font, nameText, cursor, textY, textSize, ColorUtil.WHITE);
        }
    }

    private float drawDivider(float cursor, float centerY, float dividerWidth, float gap, float unit) {
        cursor += gap;
        float divH = DIVIDER_HEIGHT * unit;
        Render2D.drawRoundedRect(cursor, centerY - divH / 2.0F, dividerWidth, divH, 0.5F * unit, DIVIDER_COLOR);
        return cursor + dividerWidth + gap;
    }

    private ItemStack getDisplayStack(ItemStack held) {
        if (held.getItem() instanceof BowItem || held.getItem() instanceof CrossbowItem) {
            return new ItemStack(Items.ARROW);
        }
        return held;
    }

    private String getItemLabel(ItemStack stack) {
        if (stack.is(Items.ENDER_PEARL)) return "Перл";
        if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) return "Стрела";
        if (stack.getItem() instanceof TridentItem) return "Трезубец";
        if (stack.is(Items.SPLASH_POTION)) return "Зелье";
        if (stack.is(Items.LINGERING_POTION)) return "Оседающее зелье";
        if (stack.is(Items.EXPERIENCE_BOTTLE)) return "Опыт";
        if (stack.is(Items.SNOWBALL)) return "Снежок";
        if (stack.is(Items.EGG)) return "Яйцо";
        if (stack.is(Items.WIND_CHARGE)) return "Заряд ветра";
        return stack.getHoverName().getString();
    }

    private void simulateHandPhysics(Player player, ProjectileProps props, float tickDelta) {
        currentPoints.clear();
        currentLandingPos = null;
        currentLandingNormal = null;
        currentLandingOnEntity = false;
        currentTicksToLand = 0;

        Vec3 look;
        if (RotationHandler.isActive()) {
            float yaw = RotationHandler.getServerYaw();
            float pitch = RotationHandler.getServerPitch() + props.pitchOffset;
            float f = pitch * ((float) Math.PI / 180F);
            float f1 = -yaw * ((float) Math.PI / 180F);
            float f2 = Mth.cos(f1);
            float f3 = Mth.sin(f1);
            float f4 = Mth.cos(f);
            float f5 = Mth.sin(f);
            look = new Vec3(f3 * f4, -f5, f2 * f4);
        } else {
            look = player.getViewVector(tickDelta);
        }

        Vec3 eyePos = player.getEyePosition(tickDelta);
        Vec3 startPos = new Vec3(eyePos.x, eyePos.y - 0.1D, eyePos.z);

        Vec3 motion = look.scale(props.velocity);

        Vec3 playerMotion = player.getDeltaMovement();
        motion = motion.add(playerMotion.x, player.onGround() ? 0.0D : playerMotion.y, playerMotion.z);

        double posX = startPos.x;
        double posY = startPos.y;
        double posZ = startPos.z;

        double velX = motion.x;
        double velY = motion.y;
        double velZ = motion.z;

        currentPoints.add(startPos);

        for (int i = 0; i < 300; i++) {
            currentTicksToLand++;
            Vec3 from = new Vec3(posX, posY, posZ);
            Vec3 to = new Vec3(posX + velX, posY + velY, posZ + velZ);

            ClipContext clipContext = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
            BlockHitResult blockHit = mc.level.clip(clipContext);
            EntityHitResult entityHit = traceEntity(mc, player, from, to);

            if (entityHit != null) {
                currentLandingPos = entityHit.getLocation();
                currentLandingNormal = surfaceNormal(entityHit.getEntity(), currentLandingPos);
                currentLandingOnEntity = true;
                currentPoints.add(currentLandingPos);
                break;
            }

            if (blockHit.getType() != HitResult.Type.MISS) {
                currentLandingPos = blockHit.getLocation();
                currentLandingNormal = new Vec3(blockHit.getDirection().getStepX(), blockHit.getDirection().getStepY(), blockHit.getDirection().getStepZ());
                currentLandingOnEntity = false;
                currentPoints.add(currentLandingPos);
                break;
            }

            posX += velX;
            posY += velY;
            posZ += velZ;

            currentPoints.add(new Vec3(posX, posY, posZ));

            velX *= props.drag;
            velY *= props.drag;
            velZ *= props.drag;
            velY -= props.gravity;

            if (posY < mc.level.getMinY() - 20) {
                break;
            }
        }
    }

    private Vec3 surfaceNormal(Entity entity, Vec3 hit) {
        AABB box = entity.getBoundingBox().inflate(0.3D);
        double toMinX = Math.abs(hit.x - box.minX);
        double toMaxX = Math.abs(hit.x - box.maxX);
        double toMinY = Math.abs(hit.y - box.minY);
        double toMaxY = Math.abs(hit.y - box.maxY);
        double toMinZ = Math.abs(hit.z - box.minZ);
        double toMaxZ = Math.abs(hit.z - box.maxZ);

        double best = Math.min(Math.min(toMinX, toMaxX), Math.min(toMinY, toMaxY));
        best = Math.min(best, Math.min(toMinZ, toMaxZ));

        if (best == toMinX) return new Vec3(-1.0D, 0.0D, 0.0D);
        if (best == toMaxX) return new Vec3(1.0D, 0.0D, 0.0D);
        if (best == toMinY) return new Vec3(0.0D, -1.0D, 0.0D);
        if (best == toMaxY) return new Vec3(0.0D, 1.0D, 0.0D);
        if (best == toMinZ) return new Vec3(0.0D, 0.0D, -1.0D);
        return new Vec3(0.0D, 0.0D, 1.0D);
    }

    private EntityHitResult traceEntity(Minecraft mc, Entity shooter, Vec3 start, Vec3 end) {
        AABB box = new AABB(start, end).inflate(0.5D);
        double minDistance = Double.MAX_VALUE;
        Entity target = null;
        Vec3 hitPos = null;

        for (Entity entity : mc.level.getEntities(shooter, box, e -> !e.isSpectator() && e.isPickable() && e.isAlive())) {
            if (entity == shooter || entity == mc.player) continue;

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