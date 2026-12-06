package cr7.mentality.kitty.module.impl.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.auxiliary.render.impl.GlowUtil;
import cr7.mentality.auxiliary.render.impl.particles.ParticleWorldRenderer;
import cr7.mentality.cc.utils.PredictUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.enjoy.event.list.Render3DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.MultiSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public final class WorldParticles extends Module {

    private static final Identifier GLOW_TEXTURE = Identifier.fromNamespaceAndPath("mentality", "images/bloom/bloom.png");
    private static final Identifier SAKURA_FLOWER_TEXTURE = Identifier.fromNamespaceAndPath("mentality", "images/world/pt/flower.png");
    private static final Identifier SAKURA_LEAF_TEXTURE = Identifier.fromNamespaceAndPath("mentality", "images/world/pt/listoc.png");

    public final MultiSetting colors = multi("Цвет", true);
    public final CheckBox themecolor = colors.checkbox("Цвет от темы", true);
    public final CheckBox randomColor = colors.checkbox("Случайные цвета", false).visible(() -> !themecolor.getValue());
    public final ColorSetting customColor = colors.color("Цвет", ColorUtil.rgba(255, 120, 180, 255)).visible(() -> !themecolor.getValue() && !randomColor.getValue());

    public final MultiModeSetting modes = multiMode(
            "Режимы", List.of("Glow", "Сакура"),
            "Кубики", "Светлячки", "Glow", "Текстурные", "Сакура");

    public final MultiSetting fireflies = multi("Светлячки", true).visible(() -> modes.isEnabled("Светлячки"));
    public final SliderSetting fireflyCount = fireflies.slider("Количество светлячков", 25.0F, 5.0F, 80.0F, 1.0F).visible(() -> modes.isEnabled("Светлячки"));

    public final MultiSetting cubes = multi("Кубики", true).visible(() -> modes.isEnabled("Кубики"));
    public final SliderSetting count = cubes.slider("Count", 35.0F, 5.0F, 100.0F, 1.0F).visible(() -> modes.isEnabled("Кубики"));
    public final SliderSetting radius = cubes.slider("Radius", 8.0F, 3.0F, 20.0F, 1.0F).visible(() -> modes.isEnabled("Кубики"));
    public final SliderSetting size = cubes.slider("Size", 0.35f, 0.10f, 1.0f, 0.05f).visible(() -> modes.isEnabled("Кубики"));
    public final SliderSetting lifetime = cubes.slider("Lifetime", 5.0F, 2.0F, 15.0F, 0.5F).visible(() -> modes.isEnabled("Кубики"));
    public final CheckBox glow = cubes.checkbox("Glow Aura", true).visible(() -> modes.isEnabled("Кубики"));
    public final CheckBox innerGlow = cubes.checkbox("Inner Core Glow", true).visible(() -> modes.isEnabled("Кубики"));
    public final CheckBox diagonals = cubes.checkbox("Inner Diagonals", true).visible(() -> modes.isEnabled("Кубики"));
    public final CheckBox cornerEdges = cubes.checkbox("Corner Brackets", true).visible(() -> modes.isEnabled("Кубики"));

    public final MultiSetting glowGroup = multi("Glow", true).visible(() -> modes.isEnabled("Glow"));
    public final SliderSetting glowCount = glowGroup.slider("Количество Glow", 45.0F, 5.0F, 120.0F, 1.0F).visible(() -> modes.isEnabled("Glow"));
    public final SliderSetting glowRadius = glowGroup.slider("Радиус Glow", 12.0F, 3.0F, 25.0F, 1.0F).visible(() -> modes.isEnabled("Glow"));
    public final SliderSetting glowSize = glowGroup.slider("Размер Glow", 24.0F, 8.0F, 65.0F, 1.0F).visible(() -> modes.isEnabled("Glow"));
    public final SliderSetting glowLifetime = glowGroup.slider("Время жизни Glow", 3.2F, 1.0F, 10.0F, 0.5F).visible(() -> modes.isEnabled("Glow"));
    public final SliderSetting glowRiseHeight = glowGroup.slider("Высота подъема", 0.75F, 0.1F, 2.5F, 0.05F).visible(() -> modes.isEnabled("Glow"));
    public final SliderSetting glowBrightness = glowGroup.slider("Яркость цвета", 1.2F, 0.8F, 2.5F, 0.1F).visible(() -> modes.isEnabled("Glow"));

    public final MultiSetting textures = multi("Текстурные", true).visible(() -> modes.isEnabled("Текстурные"));
    public final MultiModeSetting textureTypes = textures.multiMode(
            "Текстуры", List.of("Star", "Sakura"),
            "Star", "Heart", "Genshin", "Crown", "Dollar", "Sakura", "Cross",
            "CubeBlast", "Lightning", "Line", "Rhombus", "Snowflake", "Triangle").visible(() -> modes.isEnabled("Текстурные"));
    public final ModeSetting flightMode = textures.mode("Полет частиц", "Вихрь", "Дождь", "Вихрь").visible(() -> modes.isEnabled("Текстурные"));
    public final SliderSetting flightSpeed = textures.slider("Скорость полета", 1.3F, 0.2F, 4.0F, 0.1F).visible(() -> modes.isEnabled("Текстурные"));
    public final SliderSetting texCount = textures.slider("Количество частиц", 110.0F, 20.0F, 250.0F, 5.0F).visible(() -> modes.isEnabled("Текстурные"));
    public final SliderSetting texRadius = textures.slider("Радиус текстур", 30.0F, 10.0F, 55.0F, 1.0F).visible(() -> modes.isEnabled("Текстурные"));
    public final SliderSetting texSize = textures.slider("Размер текстур", 20.0F, 8.0F, 50.0F, 1.0F).visible(() -> modes.isEnabled("Текстурные"));
    public final SliderSetting texLifetime = textures.slider("Время жизни текстур", 5.5F, 2.0F, 12.0F, 0.5F).visible(() -> modes.isEnabled("Текстурные"));
    public final ModeSetting texGlow = textures.mode("Свечение", "Оба", "Оба", "Bloom", "Sample", "Выкл").visible(() -> modes.isEnabled("Текстурные"));
    public final CheckBox texPhysics = textures.checkbox("Физика столкновений", true).visible(() -> modes.isEnabled("Текстурные"));

    public final MultiSetting sakura = multi("Сакура", true).visible(() -> modes.isEnabled("Сакура"));
    public final SliderSetting sakuraCount = sakura.slider("Количество лепестков", 85.0F, 15.0F, 250.0F, 5.0F).visible(() -> modes.isEnabled("Сакура"));
    public final SliderSetting sakuraRadius = sakura.slider("Радиус сакуры", 26.0F, 8.0F, 50.0F, 1.0F).visible(() -> modes.isEnabled("Сакура"));
    public final SliderSetting sakuraSize = sakura.slider("Размер сакуры", 18.0F, 8.0F, 42.0F, 1.0F).visible(() -> modes.isEnabled("Сакура"));
    public final SliderSetting sakuraSpeed = sakura.slider("Скорость падения", 1.1F, 0.3F, 3.0F, 0.1F).visible(() -> modes.isEnabled("Сакура"));
    public final SliderSetting sakuraWind = sakura.slider("Сила ветра", 1.4F, 0.0F, 4.0F, 0.1F).visible(() -> modes.isEnabled("Сакура"));
    public final CheckBox sakuraPhysics = sakura.checkbox("Физика Сакуры", true).visible(() -> modes.isEnabled("Сакура"));
    public final CheckBox sakuraNaturalColor = sakura.checkbox("Естественный цвет", true).visible(() -> modes.isEnabled("Сакура"));

    public final MultiSetting culling = multi("Отсечение", true);
    public final CheckBox checkBlocks = culling.checkbox("Скрывать за блоками", true);
    public final CheckBox checkEntities = culling.checkbox("Скрывать за сущностями", true);

    private final ParticleWorldRenderer particleWorldRenderer = new ParticleWorldRenderer();
    private int occlusionFrame;
    private final List<GlowParticle> glowParticles = new ArrayList<>();
    private final List<FlyTextureParticle> texParticles = new ArrayList<>();
    private final List<SakuraParticle> sakuraParticles = new ArrayList<>();

    public WorldParticles() {
        super("WorldParticles", "Партиклы", Category.RENDER);
        sub("World");
    }

    public boolean isState() {
        return isEnabled();
    }

    public int getParticleColor() {
        if (this.themecolor.getValue()) {
            return Theme.getAccentColor();
        }
        if (this.randomColor.getValue()) {
            float hue = ThreadLocalRandom.current().nextFloat();
            int rgb = Mth.hsvToRgb(hue, 0.85F, 1.0F);
            return ColorUtil.rgba((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255);
        }
        return this.customColor.getValue();
    }

    public int getColor() {
        return getParticleColor();
    }

    @Override
    protected void onEnable() {
        glowParticles.clear();
        texParticles.clear();
        sakuraParticles.clear();

        if (mc.player != null && mc.level != null) {
            if (modes.isEnabled("Текстурные")) {
                int total = texCount.getValue().intValue();
                for (int i = 0; i < total; i++) {
                    spawnTextureParticle(mc, true);
                }
            }
            if (modes.isEnabled("Сакура")) {
                int total = sakuraCount.getValue().intValue();
                for (int i = 0; i < total; i++) {
                    spawnSakuraParticle(mc, true);
                }
            }
        }
    }

    @Override
    protected void onDisable() {
        glowParticles.clear();
        texParticles.clear();
        sakuraParticles.clear();
        particleWorldRenderer.release();
    }

    @EventTarget
    public void onRender3D(Render3DEvent event) {
        if (!isEnabled()) return;
        float dt = event.getDeltaTracker() != null ? event.getDeltaTracker().getGameTimeDeltaTicks() : 1.0F;
        particleWorldRenderer.render(this, dt);
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        if (!isEnabled()) return;

        Minecraft mc = event.getClient();
        if (mc == null || mc.level == null || mc.player == null) return;

        var extractor = event.getGuiGraphicsExtractor();
        if (extractor == null) return;

        float dt = event.getDeltaTracker() != null ? event.getDeltaTracker().getGameTimeDeltaTicks() : 1.0F;
        float actualDt = Math.max(0.001F, Math.min(0.05F, dt * 0.05F));

        this.occlusionFrame++;

        Matrix3x2fStack pose = extractor.pose();
        Vec3 cameraEye = mc.gameRenderer.mainCamera().position();
        Vec3 playerPos = mc.player.position();
        Vec3 playerMotion = mc.player.getDeltaMovement();

        boolean blockOcc = this.checkBlocks.getValue();
        boolean entityOcc = this.checkEntities.getValue();

        if (modes.isEnabled("Glow")) {
            renderGlow(mc, pose, cameraEye, playerPos, playerMotion, actualDt, blockOcc, entityOcc);
        }

        if (modes.isEnabled("Текстурные")) {
            renderTextures(mc, pose, cameraEye, playerPos, actualDt, blockOcc, entityOcc);
        }

        if (modes.isEnabled("Сакура")) {
            renderSakura(mc, pose, cameraEye, playerPos, actualDt, blockOcc, entityOcc);
        }
    }


    private void renderSakura(Minecraft mc, Matrix3x2fStack pose, Vec3 cameraEye, Vec3 playerPos,
                              float actualDt, boolean blockOcc, boolean entityOcc) {
        int targetCount = sakuraCount.getValue().intValue();
        float currentRadius = sakuraRadius.getValue();
        float fallSpd = sakuraSpeed.getValue();
        float windPwr = sakuraWind.getValue();
        boolean physics = sakuraPhysics.getValue();
        boolean natural = sakuraNaturalColor.getValue();

        int deficit = targetCount - sakuraParticles.size();
        if (deficit > 0) {
            int toSpawn = Math.min(6, deficit);
            for (int i = 0; i < toSpawn; i++) {
                spawnSakuraParticle(mc, false);
            }
        }

        Iterator<SakuraParticle> it = sakuraParticles.iterator();
        while (it.hasNext()) {
            SakuraParticle p = it.next();

            double distToPlayer = playerPos.distanceTo(p.pos);
            if (distToPlayer > currentRadius * 1.45 || p.pos.y < playerPos.y - 10.0) {
                if (!resetSakuraParticle(p, mc)) {
                    it.remove();
                }
                continue;
            }

            p.life += actualDt;

            if (!p.onGround) {
                p.pitchPhase += actualDt * p.pitchSpeed;
                p.rollPhase += actualDt * p.rollSpeed;
                p.yaw += p.yawSpeed * actualDt;

                p.pitch = (float) Math.sin(p.pitchPhase) * p.pitchAmplitude;
                p.roll = (float) Math.cos(p.rollPhase) * 0.55F;
                double tiltFactor = 0.55 + 0.45 * Math.abs(Math.sin(p.pitchPhase));
                double currentFall = fallSpd * tiltFactor * actualDt * 2.1;
                double windWave = Math.sin(p.life * 1.8 + p.seed) * 0.45;
                double windMoveX = (Math.cos(p.windAngle) * windPwr + windWave) * actualDt * 1.5;
                double windMoveZ = (Math.sin(p.windAngle) * windPwr + Math.cos(p.life * 1.5 + p.seed) * 0.35) * actualDt * 1.5;

                Vec3 targetPos = p.pos.add(windMoveX, -currentFall, windMoveZ);

                if (physics) {
                    BlockHitResult hit = mc.level.clip(new ClipContext(
                            p.pos,
                            targetPos,
                            ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,
                            mc.player
                    ));

                    if (hit.getType() != HitResult.Type.MISS) {
                        p.pos = hit.getLocation().add(0, 0.02, 0);
                        p.onGround = true;
                    } else {
                        p.pos = targetPos;
                    }
                } else {
                    p.pos = targetPos;
                }
            } else {
                p.groundTime += actualDt;
                p.yawSpeed = Mth.lerp(actualDt * 4.0F, p.yawSpeed, 0.0F);
                p.pitch = Mth.lerp(actualDt * 5.0F, p.pitch, 0.0F);
                p.roll = Mth.lerp(actualDt * 5.0F, p.roll, 0.0F);

                if (p.groundTime >= p.maxGroundTime) {
                    if (!resetSakuraParticle(p, mc)) {
                        it.remove();
                    }
                    continue;
                }
            }

            if (!isPositionPassable(mc, p.pos)) {
                if (!resetSakuraParticle(p, mc)) {
                    it.remove();
                }
                continue;
            }

            if (this.occlusionFrame - p.occlusionFrame >= 3 || p.occlusionFrame == Integer.MIN_VALUE) {
                p.occlusionFrame = this.occlusionFrame;
                p.occluded = isOccluded(mc, cameraEye, p.pos, blockOcc, entityOcc);
            }
            if (p.occluded) continue;

            Render3DUtil.ScreenPoint screenPos = Render3DUtil.projectToScreen(mc, p.pos);
            if (screenPos == null) continue;

            double distToCam = cameraEye.distanceTo(p.pos);
            if (distToCam <= 0.2) continue;

            float distanceFactor = (float) Math.max(0.25, Math.min(2.0, 5.0 / distToCam));
            float renderSize = p.size * distanceFactor;

            float alpha;
            if (p.life < 0.6F) {
                alpha = p.life / 0.6F;
            } else if (p.onGround) {
                alpha = Math.max(0.0F, 1.0F - (p.groundTime / p.maxGroundTime));
            } else if (p.life >= p.maxLife - 1.2F) {
                alpha = Math.max(0.0F, (p.maxLife - p.life) / 1.2F);
                if (alpha <= 0.01F) {
                    if (!resetSakuraParticle(p, mc)) it.remove();
                    continue;
                }
            } else {
                alpha = 1.0F;
            }

            int baseColor = natural ? 0xFFFFFFFF : (this.themecolor.getValue() ? Theme.getAccentColor() : (this.randomColor.getValue() ? p.color : this.customColor.getValue()));

            float scaleX = (float) Math.cos(p.pitch);
            float scaleY = (float) Math.cos(p.roll);

            float shadowMod = 0.82F + 0.18F * Math.abs(scaleX * scaleY);
            int finalColor = ColorUtil.multiplyAlpha(baseColor, alpha * shadowMod);

            pose.pushMatrix();
            pose.translate(screenPos.x(), screenPos.y());
            pose.rotate((float) Math.toRadians(p.yaw));
            pose.scale(Math.max(0.12F, Math.abs(scaleX)), Math.max(0.12F, Math.abs(scaleY)));

            float half = renderSize * 0.5F;
            Render2D.drawTexture(p.texture, -half, -half, renderSize, renderSize, 0.0F, finalColor);

            pose.popMatrix();
        }
    }

    private void spawnSakuraParticle(Minecraft mc, boolean preWarm) {
        boolean isFlower = ThreadLocalRandom.current().nextFloat() < 0.25F;
        Identifier texture = isFlower ? SAKURA_FLOWER_TEXTURE : SAKURA_LEAF_TEXTURE;

        SakuraParticle p = new SakuraParticle(Vec3.ZERO, texture, isFlower);
        if (resetSakuraParticle(p, mc)) {
            if (preWarm) {
                p.life = ThreadLocalRandom.current().nextFloat() * (p.maxLife * 0.75F);
            }
            sakuraParticles.add(p);
        }
    }

    private boolean resetSakuraParticle(SakuraParticle p, Minecraft mc) {
        float rad = sakuraRadius.getValue();
        Vec3 playerEye = mc.player.getEyePosition();

        double ceilingY = mc.player.getY() + 18.0;
        BlockHitResult ceilHit = mc.level.clip(new ClipContext(
                playerEye,
                playerEye.add(0, 20.0, 0),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                mc.player
        ));

        if (ceilHit.getType() != HitResult.Type.MISS) {
            ceilingY = ceilHit.getLocation().y - 0.4;
        }

        double availableHeight = ceilingY - mc.player.getY();
        if (availableHeight < 1.5) {
            return false;
        }

        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            double dist = Math.sqrt(ThreadLocalRandom.current().nextDouble()) * rad;

            double x = mc.player.getX() + Math.cos(angle) * dist;
            double z = mc.player.getZ() + Math.sin(angle) * dist;

            double spawnMinY = mc.player.getY() + Math.max(1.0, availableHeight * 0.4);
            double spawnMaxY = ceilingY;
            double y = spawnMaxY <= spawnMinY ? spawnMinY : ThreadLocalRandom.current().nextDouble(spawnMinY, spawnMaxY);

            Vec3 candidatePos = new Vec3(x, y, z);

            if (isPositionPassable(mc, candidatePos)) {
                p.pos = candidatePos;
                p.life = 0.0F;
                p.groundTime = 0.0F;
                p.onGround = false;
                p.maxLife = 7.0F + ThreadLocalRandom.current().nextFloat() * 4.0F;
                p.maxGroundTime = 2.5F + ThreadLocalRandom.current().nextFloat() * 2.5F;

                float baseSz = sakuraSize.getValue();
                p.size = (p.isFlower ? baseSz * 1.25F : baseSz) * (0.85F + ThreadLocalRandom.current().nextFloat() * 0.3F);

                p.seed = ThreadLocalRandom.current().nextFloat() * 100.0F;
                p.windAngle = (float) ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);

                p.yaw = (float) ThreadLocalRandom.current().nextDouble(0, 360);
                p.yawSpeed = (float) ThreadLocalRandom.current().nextDouble(-45, 45);

                p.pitchAmplitude = (float) (p.isFlower ? Math.toRadians(25) : Math.toRadians(55));
                p.pitchSpeed = 2.0F + ThreadLocalRandom.current().nextFloat() * 2.5F;
                p.pitchPhase = ThreadLocalRandom.current().nextFloat() * 10.0F;

                p.rollSpeed = 1.5F + ThreadLocalRandom.current().nextFloat() * 2.0F;
                p.rollPhase = ThreadLocalRandom.current().nextFloat() * 10.0F;

                p.color = getParticleColor();
                return true;
            }
        }
        return false;
    }


    private void renderGlow(Minecraft mc, Matrix3x2fStack pose, Vec3 cameraEye, Vec3 playerPos, Vec3 playerMotion,
                            float actualDt, boolean blockOcc, boolean entityOcc) {
        int targetCount = glowCount.getValue().intValue();
        float currentRadius = glowRadius.getValue();
        float bBoost = glowBrightness.getValue();

        Vec3 predPos = PredictUtils.predict(mc.player);
        boolean isMoving = playerMotion.horizontalDistanceSqr() > 0.004;

        int needed = targetCount - glowParticles.size();
        if (needed > 0) {
            int spawnBurst = isMoving ? Math.min(6, needed) : Math.min(3, needed);
            for (int i = 0; i < spawnBurst; i++) {
                spawnGlowParticle(mc, predPos, isMoving);
            }
        }

        Iterator<GlowParticle> it = glowParticles.iterator();
        while (it.hasNext()) {
            GlowParticle p = it.next();

            double distToPlayer = playerPos.distanceTo(new Vec3(p.curX, p.curY, p.curZ));
            if (isMoving && distToPlayer > 4.2) {
                it.remove();
                continue;
            } else if (distToPlayer > currentRadius * 1.15) {
                it.remove();
                continue;
            }

            p.life += actualDt;
            if (p.life >= p.maxLife) {
                it.remove();
                continue;
            }

            p.rotation += p.rotSpeed * actualDt;

            float progress = p.life / p.maxLife;
            float riseProgress = (float) Math.sin(progress * (Math.PI * 0.5));
            p.curY = p.baseY + (p.riseHeight * riseProgress);

            double waveX = Math.sin(p.life * 1.2 + p.seed) * 0.06 * riseProgress;
            double waveZ = Math.cos(p.life * 1.2 + p.seed) * 0.06 * riseProgress;
            Vec3 worldPos = new Vec3(p.curX + waveX, p.curY, p.curZ + waveZ);

            if (!isPositionPassable(mc, worldPos)) {
                it.remove();
                continue;
            }

            if (this.occlusionFrame - p.occlusionFrame >= 3 || p.occlusionFrame == Integer.MIN_VALUE) {
                p.occlusionFrame = this.occlusionFrame;
                p.occluded = isOccluded(mc, cameraEye, worldPos, blockOcc, entityOcc);
            }
            if (p.occluded) continue;

            Render3DUtil.ScreenPoint screenPos = Render3DUtil.projectToScreen(mc, worldPos);
            if (screenPos == null) continue;

            double distToCam = cameraEye.distanceTo(worldPos);
            if (distToCam <= 0.2) continue;

            float distanceFactor = (float) Math.max(0.25, Math.min(2.0, 5.0 / distToCam));
            float renderSize = p.size * distanceFactor;

            float alphaCurve = (float) Math.sin(progress * Math.PI);
            alphaCurve = (float) Math.pow(alphaCurve, 1.15);

            int particleColor = this.themecolor.getValue() ? Theme.getAccentColor() : (this.randomColor.getValue() ? p.color : this.customColor.getValue());

            pose.pushMatrix();
            pose.translate(screenPos.x(), screenPos.y());
            pose.rotate((float) Math.toRadians(p.rotation));

            float auraSize = renderSize * 2.1F;
            Render2D.drawTexture(GLOW_TEXTURE, -auraSize * 0.5F, -auraSize * 0.5F, auraSize, auraSize, 0.0F,
                    ColorUtil.multiplyAlpha(particleColor, Math.min(1.0F, alphaCurve * 0.32F * bBoost)));

            float midSize = renderSize * 1.25F;
            Render2D.drawTexture(GLOW_TEXTURE, -midSize * 0.5F, -midSize * 0.5F, midSize, midSize, 0.0F,
                    ColorUtil.multiplyAlpha(particleColor, Math.min(1.0F, alphaCurve * 0.70F * bBoost)));

            float coreSize = renderSize * 0.45F;
            int coreColor = blendSoft(particleColor, 0.25F);
            Render2D.drawTexture(GLOW_TEXTURE, -coreSize * 0.5F, -coreSize * 0.5F, coreSize, coreSize, 0.0F,
                    ColorUtil.multiplyAlpha(coreColor, Math.min(1.0F, alphaCurve * 0.85F * bBoost)));

            pose.popMatrix();
        }
    }


    private void renderTextures(Minecraft mc, Matrix3x2fStack pose, Vec3 cameraEye, Vec3 playerPos,
                                float actualDt, boolean blockOcc, boolean entityOcc) {
        int targetCount = texCount.getValue().intValue();
        float currentRadius = texRadius.getValue();
        float speed = flightSpeed.getValue();
        boolean isVortex = flightMode.getValue().equals("Вихрь");
        boolean enablePhysics = texPhysics.getValue();

        GlowUtil.GlowMode glow = GlowUtil.GlowMode.fromString(this.texGlow.getValue());

        int deficit = targetCount - texParticles.size();
        if (deficit > 0) {
            int toSpawn = Math.min(6, deficit);
            for (int i = 0; i < toSpawn; i++) {
                spawnTextureParticle(mc, false);
            }
        }

        Iterator<FlyTextureParticle> it = texParticles.iterator();
        while (it.hasNext()) {
            FlyTextureParticle p = it.next();

            double distToPlayer = playerPos.distanceTo(p.pos);
            if (distToPlayer > currentRadius * 1.45 || p.pos.y < playerPos.y - 8.0) {
                if (!resetTextureParticle(p, mc)) {
                    it.remove();
                }
                continue;
            }

            p.life += actualDt;
            if (p.life >= p.maxLife) {
                if (!resetTextureParticle(p, mc)) {
                    it.remove();
                }
                continue;
            }

            if (!isPositionPassable(mc, p.pos)) {
                if (!resetTextureParticle(p, mc)) {
                    it.remove();
                }
                continue;
            }

            p.rotation += p.rotSpeed * actualDt;

            if (!p.onGround) {
                Vec3 movement;
                if (isVortex) {
                    double moveSpeed = speed * actualDt * 3.2;
                    double swirlAngle = p.life * (2.2 + speed * 0.35) + p.seed;
                    double swirlZ = Math.sin(swirlAngle) * 1.35 * actualDt * speed;
                    double swirlY = Math.cos(swirlAngle) * 0.45 * actualDt;
                    movement = new Vec3(-moveSpeed * 1.4, -moveSpeed * 0.85 + swirlY, swirlZ);
                } else {
                    double fallSpeed = speed * actualDt * 2.8;
                    double swayX = Math.sin(p.life * 1.6 + p.seed) * 0.4 * actualDt;
                    double swayZ = Math.cos(p.life * 1.6 + p.seed) * 0.4 * actualDt;
                    movement = new Vec3(swayX, -fallSpeed, swayZ);
                }

                Vec3 targetPos = p.pos.add(movement);

                if (enablePhysics) {
                    BlockHitResult hit = mc.level.clip(new ClipContext(
                            p.pos,
                            targetPos,
                            ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,
                            mc.player
                    ));

                    if (hit.getType() != HitResult.Type.MISS) {
                        p.pos = hit.getLocation().add(0, 0.04, 0);
                        p.onGround = true;
                        p.rotSpeed *= 0.1F;
                    } else {
                        p.pos = targetPos;
                    }
                } else {
                    p.pos = targetPos;
                }
            } else {
                p.life += actualDt * 1.8F;
            }

            if (this.occlusionFrame - p.occlusionFrame >= 3 || p.occlusionFrame == Integer.MIN_VALUE) {
                p.occlusionFrame = this.occlusionFrame;
                p.occluded = isOccluded(mc, cameraEye, p.pos, blockOcc, entityOcc);
            }
            if (p.occluded) continue;

            Render3DUtil.ScreenPoint screenPos = Render3DUtil.projectToScreen(mc, p.pos);
            if (screenPos == null) continue;

            double distToCam = cameraEye.distanceTo(p.pos);
            if (distToCam <= 0.2) continue;

            float distanceFactor = (float) Math.max(0.25, Math.min(2.0, 5.0 / distToCam));
            float renderSize = p.size * distanceFactor;

            float progress = p.life / p.maxLife;
            float alphaCurve = (float) Math.sin(progress * Math.PI);

            int particleColor = this.themecolor.getValue() ? Theme.getAccentColor() : (this.randomColor.getValue() ? p.color : this.customColor.getValue());

            pose.pushMatrix();
            pose.translate(screenPos.x(), screenPos.y());
            pose.rotate((float) Math.toRadians(p.rotation));

            float half = renderSize * 0.5F;

            GlowUtil.renderGlow(pose, renderSize, particleColor, alphaCurve, glow, false);

            if (p.texture != null) {
                int color = ColorUtil.multiplyAlpha(particleColor, alphaCurve * 0.95F);
                Render2D.drawTexture(p.texture, -half, -half, renderSize, renderSize, 0.0F, color);
            }

            pose.popMatrix();
        }
    }

    private void spawnGlowParticle(Minecraft mc, Vec3 predPos, boolean isMoving) {
        float maxRadius = isMoving ? Math.min(6.5F, glowRadius.getValue() * 0.6F) : glowRadius.getValue();
        float life = glowLifetime.getValue();
        float baseSize = glowSize.getValue();
        float rise = glowRiseHeight.getValue();

        Vec3 playerEye = mc.player.getEyePosition();

        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            double dist = Math.sqrt(ThreadLocalRandom.current().nextDouble()) * maxRadius;

            double x = predPos.x + Math.cos(angle) * dist;
            double z = predPos.z + Math.sin(angle) * dist;

            Vec3 targetAir = new Vec3(x, playerEye.y, z);
            BlockHitResult wallCheck = mc.level.clip(new ClipContext(
                    playerEye, targetAir, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player
            ));

            if (wallCheck.getType() != HitResult.Type.MISS) {
                targetAir = wallCheck.getLocation().add(playerEye.subtract(wallCheck.getLocation()).normalize().scale(0.2));
                x = targetAir.x;
                z = targetAir.z;
            }

            double startY = playerEye.y;
            double endY = predPos.y - 4.0;

            BlockHitResult hit = mc.level.clip(new ClipContext(
                    new Vec3(x, startY, z),
                    new Vec3(x, endY, z),
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    mc.player
            ));

            if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP) {
                double spawnY = hit.getLocation().y + 0.02;
                Vec3 spawnPos = new Vec3(x, spawnY, z);
                Vec3 topPos = new Vec3(x, spawnY + rise, z);

                if (isPositionPassable(mc, spawnPos) && isPositionPassable(mc, topPos)) {
                    float seed = ThreadLocalRandom.current().nextFloat() * 100.0F;
                    float rot = (float) ThreadLocalRandom.current().nextDouble(0, 360);
                    float rotSpd = (float) ThreadLocalRandom.current().nextDouble(-25, 25);

                    glowParticles.add(new GlowParticle(
                            x, spawnY, z,
                            life * (0.85F + ThreadLocalRandom.current().nextFloat() * 0.3F),
                            baseSize * (0.85F + ThreadLocalRandom.current().nextFloat() * 0.3F),
                            rise * (0.85F + ThreadLocalRandom.current().nextFloat() * 0.3F),
                            seed, rot, rotSpd,
                            getParticleColor()
                    ));
                    return;
                }
            }
        }
    }

    private void spawnTextureParticle(Minecraft mc, boolean preWarm) {
        Identifier texture = getRandomSelectedTexture();
        if (texture == null) return;

        FlyTextureParticle p = new FlyTextureParticle(Vec3.ZERO, 0, 0, 0, 0, 0, getParticleColor(), texture);
        if (resetTextureParticle(p, mc)) {
            if (preWarm) {
                p.life = ThreadLocalRandom.current().nextFloat() * p.maxLife;
            }
            texParticles.add(p);
        }
    }

    private boolean resetTextureParticle(FlyTextureParticle p, Minecraft mc) {
        float radius = texRadius.getValue();
        boolean isVortex = flightMode.getValue().equals("Вихрь");

        Vec3 playerEye = mc.player.getEyePosition();

        double ceilingY = mc.player.getY() + 20.0;
        BlockHitResult ceilHit = mc.level.clip(new ClipContext(
                playerEye,
                playerEye.add(0, 22.0, 0),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                mc.player
        ));

        if (ceilHit.getType() != HitResult.Type.MISS) {
            ceilingY = ceilHit.getLocation().y - 0.4;
        }

        double availableHeight = ceilingY - mc.player.getY();
        if (availableHeight < 1.8) {
            return false;
        }

        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            double dist = Math.sqrt(ThreadLocalRandom.current().nextDouble()) * radius;

            double x, y, z;
            if (isVortex) {
                x = mc.player.getX() + (radius * 0.3) + ThreadLocalRandom.current().nextDouble(0, radius * 0.5);
                z = mc.player.getZ() + (ThreadLocalRandom.current().nextDouble() - 0.5) * radius * 1.2;
            } else {
                x = mc.player.getX() + Math.cos(angle) * dist;
                z = mc.player.getZ() + Math.sin(angle) * dist;
            }

            double spawnMinY = mc.player.getY() + Math.max(1.0, availableHeight * 0.4);
            double spawnMaxY = ceilingY;
            if (spawnMaxY <= spawnMinY) {
                y = spawnMinY;
            } else {
                y = ThreadLocalRandom.current().nextDouble(spawnMinY, spawnMaxY);
            }

            Vec3 candidatePos = new Vec3(x, y, z);

            if (isPositionPassable(mc, candidatePos)) {
                BlockHitResult lineCheck = mc.level.clip(new ClipContext(
                        playerEye, candidatePos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player
                ));

                if (lineCheck.getType() == HitResult.Type.MISS || lineCheck.getLocation().distanceTo(candidatePos) < 1.0) {
                    p.pos = candidatePos;
                    p.life = 0.0F;
                    p.maxLife = texLifetime.getValue() * (0.85F + ThreadLocalRandom.current().nextFloat() * 0.3F);
                    p.size = texSize.getValue() * (0.85F + ThreadLocalRandom.current().nextFloat() * 0.3F);
                    p.seed = ThreadLocalRandom.current().nextFloat() * 100.0F;
                    p.rotation = (float) ThreadLocalRandom.current().nextDouble(0, 360);
                    p.rotSpeed = (float) ThreadLocalRandom.current().nextDouble(-70, 70);
                    p.color = getParticleColor();
                    p.onGround = false;
                    return true;
                }
            }
        }

        return false;
    }

    private boolean isPositionPassable(Minecraft mc, Vec3 pos) {
        BlockPos bp = BlockPos.containing(pos.x, pos.y, pos.z);
        return mc.level.getBlockState(bp).getCollisionShape(mc.level, bp).isEmpty();
    }

    private Identifier getRandomSelectedTexture() {
        List<String> pool = new ArrayList<>();
        String[] all = {"Star", "Heart", "Genshin", "Crown", "Dollar", "Sakura", "Cross",
                "CubeBlast", "Lightning", "Line", "Rhombus", "Snowflake", "Triangle"};

        for (String s : all) {
            if (textureTypes.isEnabled(s)) pool.add(s);
        }
        if (pool.isEmpty()) pool.add("Star");

        String chosen = pool.get(ThreadLocalRandom.current().nextInt(pool.size())).toLowerCase();
        if (chosen.equals("cubeblast")) chosen = "cubeblast1";

        return Identifier.fromNamespaceAndPath("mentality", "images/world/pt/" + chosen + ".png");
    }

    private boolean isOccluded(Minecraft mc, Vec3 from, Vec3 to, boolean checkBlocks, boolean checkEntities) {
        if (checkBlocks) {
            BlockHitResult hit = mc.level.clip(new ClipContext(
                    from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player
            ));
            if (hit.getType() != HitResult.Type.MISS) return true;
        }

        if (checkEntities) {
            AABB rayBox = new AABB(from, to).inflate(0.35);
            List<Entity> list = mc.level.getEntities(
                    mc.player,
                    rayBox,
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()
            );

            for (Entity entity : list) {
                AABB bb = entity.getBoundingBox().inflate(0.08);
                Optional<Vec3> clip = bb.clip(from, to);
                if (clip.isPresent()) return true;
            }
        }
        return false;
    }

    private static int blendSoft(int color, float blend) {
        int r = ColorUtil.red(color);
        int g = ColorUtil.green(color);
        int b = ColorUtil.blue(color);
        r = (int) (r + (255 - r) * blend);
        g = (int) (g + (255 - g) * blend);
        b = (int) (b + (255 - b) * blend);
        return ColorUtil.rgba(r, g, b, 255);
    }


    private static final class SakuraParticle {
        Vec3 pos;
        final Identifier texture;
        final boolean isFlower;

        float maxLife;
        float life = 0.0F;
        float groundTime = 0.0F;
        float maxGroundTime = 3.0F;
        boolean onGround = false;

        float size;
        float seed;
        float windAngle;

        float yaw;
        float yawSpeed;

        float pitch;
        float pitchPhase;
        float pitchSpeed;
        float pitchAmplitude;

        float roll;
        float rollPhase;
        float rollSpeed;

        int color;

        int occlusionFrame = Integer.MIN_VALUE;
        boolean occluded;

        public SakuraParticle(Vec3 pos, Identifier texture, boolean isFlower) {
            this.pos = pos;
            this.texture = texture;
            this.isFlower = isFlower;
        }
    }

    private static final class GlowParticle {
        final double baseY;
        final float maxLife;
        final float size;
        final float riseHeight;
        final float seed;
        final float rotSpeed;
        final int color;

        double curX, curY, curZ;
        float life = 0.0F;
        float rotation;

        int occlusionFrame = Integer.MIN_VALUE;
        boolean occluded;

        public GlowParticle(double x, double y, double z, float maxLife, float size, float riseHeight,
                            float seed, float rotation, float rotSpeed, int color) {
            this.curX = x;
            this.baseY = y;
            this.curY = y;
            this.curZ = z;
            this.maxLife = maxLife;
            this.size = size;
            this.riseHeight = riseHeight;
            this.seed = seed;
            this.rotation = rotation;
            this.rotSpeed = rotSpeed;
            this.color = color;
        }
    }

    private static final class FlyTextureParticle {
        Vec3 pos;
        float maxLife;
        float size;
        float seed;
        float rotSpeed;
        int color;
        final Identifier texture;

        float life = 0.0F;
        float rotation = 0.0F;
        boolean onGround = false;

        int occlusionFrame = Integer.MIN_VALUE;
        boolean occluded;

        public FlyTextureParticle(Vec3 pos, float maxLife, float size, float seed, float rotation, float rotSpeed, int color, Identifier texture) {
            this.pos = pos;
            this.maxLife = maxLife;
            this.size = size;
            this.seed = seed;
            this.rotation = rotation;
            this.rotSpeed = rotSpeed;
            this.color = color;
            this.texture = texture;
        }
    }
}