package cr7.mentality.kitty.module.impl.render.trails;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import cr7.mentality.auxiliary.render.world.module.hitmodels.ModelRenderer;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import cr7.mentality.kitty.module.impl.render.Trails;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class Sandevistan extends Choice {

    public final SliderSetting ghostLifetime = slider("Время жизни", 0.75F, 0.2F, 2.5F, 0.05F);
    public final SliderSetting trailDelay = slider("Задержка следа", 120.0F, 40.0F, 400.0F, 10.0F);
    public final SliderSetting spawnDelay = slider("Раз в", 0.05F, 0.02F, 0.25F, 0.01F);
    public final SliderSetting minDistance = slider("Дистанция шага", 0.25F, 0.05F, 1.0F, 0.05F);
    public final SliderSetting ghostAlpha = slider("Прозрачность", 0.65F, 0.1F, 1.0F, 0.05F);
    public final CheckBox fade = checkbox("Затухание", true);
    public final CheckBox fullbright = checkbox("Fullbright", true);

    private static final long HISTORY_KEEP_MS = 2000L;
    private static final int MAX_GHOSTS = 48;

    private final List<PastSnapshot> playerHistory = new ArrayList<>();
    private final List<GhostInstance> ghosts = new ArrayList<>();
    private final PoseStack matrices = new PoseStack();

    private Vec3 lastSpawnPos = null;
    private long lastSpawnTime = 0L;

    private PlayerModel wideModel;
    private PlayerModel slimModel;

    public Sandevistan() {
        super("Sandevistan");
    }

    @Override
    public void onDisabled() {
        synchronized (this.ghosts) {
            this.ghosts.clear();
        }
        synchronized (this.playerHistory) {
            this.playerHistory.clear();
        }
        this.lastSpawnPos = null;
        this.lastSpawnTime = 0L;
    }

    @Override
    public void onEvent(Event event) {
        if (!(event instanceof LevelRenderPostEvent renderEvent)) return;
        if (mc.player == null || mc.level == null) return;

        long now = System.currentTimeMillis();
        Vec3 playerPos = mc.player.position();

        synchronized (this.playerHistory) {
            this.playerHistory.add(new PastSnapshot(
                    now,
                    playerPos,
                    mc.player.getSkin().body().texturePath(),
                    mc.player.getSkin().model() == PlayerModelType.SLIM,
                    mc.player.yBodyRot,
                    mc.player.getYHeadRot(),
                    mc.player.getXRot(),
                    mc.player.walkAnimation.position(),
                    mc.player.walkAnimation.speed(),
                    mc.player.isCrouching(),
                    mc.player.isFallFlying()
            ));
            this.playerHistory.removeIf(snap -> (now - snap.time) > HISTORY_KEEP_MS);
        }

        PastSnapshot past = getSnapshotAtTime(now - this.trailDelay.getValue().longValue());
        if (past != null) {
            trySpawnGhost(past, playerPos, now);
        }

        renderGhosts(renderEvent.getCameraPos());
    }

    private void trySpawnGhost(PastSnapshot past, Vec3 playerPos, long now) {
        double behindSq = past.pos.distanceToSqr(playerPos);

        if (behindSq < 0.015) return;
        if (behindSq > 64.0) return;

        double reqDist = this.minDistance.getValue();
        double distSq = (this.lastSpawnPos == null) ? Double.MAX_VALUE : past.pos.distanceToSqr(this.lastSpawnPos);
        long reqDelayMs = (long) (this.spawnDelay.getValue() * 1000.0F);

        if (distSq < (reqDist * reqDist)) return;
        if (now - this.lastSpawnTime < reqDelayMs) return;

        synchronized (this.ghosts) {
            if (this.ghosts.size() >= MAX_GHOSTS) {
                this.ghosts.removeFirst();
            }
            this.ghosts.add(new GhostInstance(
                    past,
                    now,
                    this.ghostLifetime.getValue(),
                    this.ghostAlpha.getValue(),
                    Trails.getColor(),
                    this.fullbright.getValue(),
                    this.fade.getValue()
            ));
        }

        this.lastSpawnPos = past.pos;
        this.lastSpawnTime = now;
    }

    private PastSnapshot getSnapshotAtTime(long targetTime) {
        synchronized (this.playerHistory) {
            if (this.playerHistory.size() < 2) return null;

            for (int i = 0; i < this.playerHistory.size() - 1; i++) {
                PastSnapshot s1 = this.playerHistory.get(i);
                PastSnapshot s2 = this.playerHistory.get(i + 1);
                if (s1.time <= targetTime && s2.time >= targetTime) {
                    float t = s2.time > s1.time
                            ? Mth.clamp((float) (targetTime - s1.time) / (float) (s2.time - s1.time), 0.0F, 1.0F)
                            : 0.0F;

                    return new PastSnapshot(
                            targetTime,
                            new Vec3(
                                    Mth.lerp(t, s1.pos.x, s2.pos.x),
                                    Mth.lerp(t, s1.pos.y, s2.pos.y),
                                    Mth.lerp(t, s1.pos.z, s2.pos.z)
                            ),
                            s2.skin,
                            s2.isSlim,
                            Mth.rotLerp(t, s1.bodyYaw, s2.bodyYaw),
                            Mth.rotLerp(t, s1.headYaw, s2.headYaw),
                            Mth.lerp(t, s1.pitch, s2.pitch),
                            Mth.lerp(t, s1.walkPos, s2.walkPos),
                            Mth.lerp(t, s1.walkSpeed, s2.walkSpeed),
                            s2.crouching,
                            s2.fallFlying
                    );
                }
            }
            return null;
        }
    }

    private void renderGhosts(Vec3 camera) {
        long now = System.currentTimeMillis();

        synchronized (this.ghosts) {
            this.ghosts.removeIf(g -> g.isDead(now));
            if (this.ghosts.isEmpty()) return;

            for (GhostInstance ghost : this.ghosts) {
                float alpha = ghost.getAlpha(now);
                if (alpha <= 0.005F) continue;

                PlayerModel model = getModel(ghost.isSlim);
                applyPose(model, ghost.bodyYaw, ghost.headYaw, ghost.pitch,
                        ghost.walkPos, ghost.walkSpeed, ghost.crouching, ghost.fallFlying);

                this.matrices.pushPose();
                this.matrices.translate(
                        ghost.pos.x - camera.x,
                        ghost.pos.y - camera.y,
                        ghost.pos.z - camera.z
                );
                this.matrices.mulPose(Axis.YP.rotationDegrees(180.0F - ghost.bodyYaw));

                if (ghost.fallFlying) {
                    this.matrices.mulPose(Axis.XP.rotationDegrees(-90.0F - ghost.pitch));
                    this.matrices.translate(0.0F, -1.0F, 0.3F);
                }

                this.matrices.scale(-0.9375F, -0.9375F, 0.9375F);
                this.matrices.translate(0.0F, -1.501F, 0.0F);

                int alphaByte = Mth.clamp((int) (alpha * 255.0F), 0, 255);
                int finalColor = (alphaByte << 24) | (ghost.color & 0x00FFFFFF);

                ModelRenderer.begin();
                renderPlayerParts(model, finalColor);
                ModelRenderer.sealGeometry();
                this.matrices.popPose();

                float glow = ghost.fullbright ? 0.45F * alpha : 0.0F;
                ModelRenderer.flush(ghost.skin, glow, true);
            }
        }
    }

    private void applyPose(PlayerModel model, float bodyYaw, float headYaw, float pitch,
                           float walkPos, float walkSpeed, boolean crouching, boolean fallFlying) {
        model.hat.visible = false;
        model.jacket.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        model.leftPants.visible = false;
        model.rightPants.visible = false;

        if (fallFlying) {
            model.body.xRot = 0.0F;
            model.body.yRot = 0.0F;
            model.body.zRot = 0.0F;
            model.head.xRot = -0.7F;
            model.head.yRot = Mth.wrapDegrees(headYaw - bodyYaw) * (float) (Math.PI / 180.0);
            model.head.zRot = 0.0F;
            model.rightArm.xRot = 0.3F;
            model.leftArm.xRot = 0.3F;
            model.rightArm.yRot = 0.0F;
            model.leftArm.yRot = 0.0F;
            model.rightArm.zRot = 0.08F;
            model.leftArm.zRot = -0.08F;
            model.rightLeg.xRot = 0.1F;
            model.leftLeg.xRot = 0.1F;
            model.rightLeg.yRot = 0.0F;
            model.leftLeg.yRot = 0.0F;
            model.rightLeg.zRot = -0.02F;
            model.leftLeg.zRot = 0.02F;
        } else {
            model.head.xRot = pitch * ((float) Math.PI / 180.0F);
            model.head.yRot = Mth.wrapDegrees(headYaw - bodyYaw) * ((float) Math.PI / 180.0F);
            model.head.zRot = 0.0F;

            model.body.xRot = 0.0F;
            model.body.yRot = 0.0F;
            model.body.zRot = 0.0F;

            model.rightArm.xRot = Mth.cos(walkPos * 0.6662F + (float) Math.PI) * 2.0F * walkSpeed * 0.5F;
            model.leftArm.xRot = Mth.cos(walkPos * 0.6662F) * 2.0F * walkSpeed * 0.5F;
            model.rightArm.yRot = 0.0F;
            model.leftArm.yRot = 0.0F;
            model.rightArm.zRot = 0.0F;
            model.leftArm.zRot = 0.0F;

            model.rightLeg.xRot = Mth.cos(walkPos * 0.6662F) * 1.4F * walkSpeed;
            model.leftLeg.xRot = Mth.cos(walkPos * 0.6662F + (float) Math.PI) * 1.4F * walkSpeed;
            model.rightLeg.yRot = 0.005F;
            model.leftLeg.yRot = -0.005F;
            model.rightLeg.zRot = 0.005F;
            model.leftLeg.zRot = -0.005F;

            if (crouching) {
                model.body.xRot = 0.5F;
                model.rightArm.xRot += 0.4F;
                model.leftArm.xRot += 0.4F;
                model.head.y = 4.2F;
                model.body.y = 3.2F;
                model.leftLeg.z = 4.0F;
                model.rightLeg.z = 4.0F;
                model.leftLeg.y = 12.2F;
                model.rightLeg.y = 12.2F;
            } else {
                model.head.y = 0.0F;
                model.body.y = 0.0F;
                model.leftLeg.z = 0.0F;
                model.rightLeg.z = 0.0F;
                model.leftLeg.y = 12.0F;
                model.rightLeg.y = 12.0F;
            }
        }
    }

    private void renderPlayerParts(PlayerModel model, int tint) {
        model.head.render(this.matrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.body.render(this.matrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightArm.render(this.matrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftArm.render(this.matrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightLeg.render(this.matrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftLeg.render(this.matrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
    }

    private PlayerModel getModel(boolean slim) {
        if (slim) {
            if (this.slimModel == null) {
                this.slimModel = new PlayerModel(LayerDefinition.create(
                        PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot(), true);
            }
            return this.slimModel;
        }
        if (this.wideModel == null) {
            this.wideModel = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        }
        return this.wideModel;
    }

    private static class PastSnapshot {
        final long time;
        final Vec3 pos;
        final Identifier skin;
        final boolean isSlim;
        final float bodyYaw, headYaw, pitch;
        final float walkPos, walkSpeed;
        final boolean crouching, fallFlying;

        PastSnapshot(long time, Vec3 pos, Identifier skin, boolean isSlim,
                     float bodyYaw, float headYaw, float pitch,
                     float walkPos, float walkSpeed,
                     boolean crouching, boolean fallFlying) {
            this.time = time;
            this.pos = pos;
            this.skin = skin;
            this.isSlim = isSlim;
            this.bodyYaw = bodyYaw;
            this.headYaw = headYaw;
            this.pitch = pitch;
            this.walkPos = walkPos;
            this.walkSpeed = walkSpeed;
            this.crouching = crouching;
            this.fallFlying = fallFlying;
        }
    }

    private static class GhostInstance {
        final Vec3 pos;
        final Identifier skin;
        final boolean isSlim;
        final float bodyYaw, headYaw, pitch;
        final float walkPos, walkSpeed;
        final boolean crouching, fallFlying;
        final long spawnTime;
        final float durationMs;
        final float maxAlpha;
        final int color;
        final boolean fullbright;
        final boolean fade;

        GhostInstance(PastSnapshot s, long spawnTime, float durationSec, float maxAlpha,
                      int color, boolean fullbright, boolean fade) {
            this.pos = s.pos;
            this.skin = s.skin;
            this.isSlim = s.isSlim;
            this.bodyYaw = s.bodyYaw;
            this.headYaw = s.headYaw;
            this.pitch = s.pitch;
            this.walkPos = s.walkPos;
            this.walkSpeed = s.walkSpeed;
            this.crouching = s.crouching;
            this.fallFlying = s.fallFlying;
            this.spawnTime = spawnTime;
            this.durationMs = durationSec * 1000.0F;
            this.maxAlpha = maxAlpha;
            this.color = color;
            this.fullbright = fullbright;
            this.fade = fade;
        }

        float getProgress(long now) {
            return Math.min(1.0F, (now - this.spawnTime) / this.durationMs);
        }

        boolean isDead(long now) {
            return getProgress(now) >= 1.0F;
        }

        float getAlpha(long now) {
            if (!this.fade) return this.maxAlpha;
            float p = getProgress(now);
            return Math.max(0.0F, this.maxAlpha * (float) Math.cos(p * Math.PI * 0.5));
        }
    }
}