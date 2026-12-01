package cr7.mentality.auxiliary.render.world.module.hitmodels;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import cr7.mentality.IMinecraft;
import cr7.mentality.kitty.module.impl.render.HitEffect;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class HitGhostModelRenderer implements IMinecraft {
    private final PoseStack matrices = new PoseStack();
    private PlayerModel wideModel;
    private PlayerModel slimModel;

    private final List<PlayerGhost> activeGhosts = new ArrayList<>();

    public static class PlayerGhost {
        public final Identifier skin;
        public final boolean isSlim;
        public final Vec3 originPos;
        public final Vec3 knockDir;
        public final float yaw;
        public final long spawnTime;
        public final float durationMs;
        public final float maxHeight;
        public final float maxDistance;
        public final float sharpness;
        public final float maxAlpha;
        public final int color;
        public final int poseType;

        public PlayerGhost(AbstractClientPlayer player, Vec3 knockDir, float yaw, HitEffect module) {
            this.skin = player.getSkin().body().texturePath();
            this.isSlim = player.getSkin().model() == PlayerModelType.SLIM;
            this.originPos = player.position();
            this.knockDir = knockDir;
            this.yaw = yaw;
            this.spawnTime = System.currentTimeMillis();
            this.durationMs = module.ghostDuration.getValue().floatValue() * 1000.0F;
            this.maxHeight = module.ghostHeight.getValue().floatValue();
            this.maxDistance = module.ghostDistance.getValue().floatValue();
            this.sharpness = module.ghostSharpness.getValue().floatValue();
            this.maxAlpha = module.ghostAlpha.getValue().floatValue();
            this.color = module.getColor();
            this.poseType = ThreadLocalRandom.current().nextInt(2);
        }

        public float getProgress() {
            return Math.min(1.0F, (System.currentTimeMillis() - this.spawnTime) / this.durationMs);
        }

        public boolean isDead() {
            return getProgress() >= 1.0F;
        }

        public float getEase() {
            return 1.0F - (float) Math.pow(1.0F - getProgress(), this.sharpness);
        }

        public float getAlpha() {
            float p = getProgress();
            float fade = (float) Math.cos(p * Math.PI * 0.5);
            return Math.max(0.0F, this.maxAlpha * fade);
        }
    }

    public synchronized void addGhost(AbstractClientPlayer target, Vec3 knockDir, float yaw, HitEffect module) {
        if (this.activeGhosts.size() >= 8) {
            this.activeGhosts.removeFirst();
        }
        this.activeGhosts.add(new PlayerGhost(target, knockDir, yaw, module));
    }

    public synchronized void clear() {
        this.activeGhosts.clear();
    }

    public synchronized boolean hasGhosts() {
        this.activeGhosts.removeIf(PlayerGhost::isDead);
        return !this.activeGhosts.isEmpty();
    }

    public synchronized void render() {
        this.activeGhosts.removeIf(PlayerGhost::isDead);
        if (this.activeGhosts.isEmpty() || mc.level == null) return;

        Vec3 camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.pos;

        for (PlayerGhost ghost : this.activeGhosts) {
            float alpha = ghost.getAlpha();
            if (alpha <= 0.01F) continue;

            float ease = ghost.getEase();
            double flyDist = ease * ghost.maxDistance;
            double posX = ghost.originPos.x + ghost.knockDir.x * flyDist;
            double posY = ghost.originPos.y + (ease * ghost.maxHeight);
            double posZ = ghost.originPos.z + ghost.knockDir.z * flyDist;

            PlayerModel model = getModel(ghost.isSlim);

            applyCustomPose(model, ghost.poseType, ghost.getProgress());

            this.matrices.pushPose();
            this.matrices.translate(posX - camera.x, posY - camera.y, posZ - camera.z);
            this.matrices.mulPose(Axis.YP.rotationDegrees(180.0F - ghost.yaw));

            if (ghost.poseType == 0) {
                this.matrices.mulPose(Axis.XP.rotationDegrees(-15.0F * (1.0F - ease)));
            } else {
                float pronePitch = -68.0F - 8.0F * (1.0F - ease);
                this.matrices.mulPose(Axis.XP.rotationDegrees(pronePitch));
                this.matrices.translate(0.0F, -0.65F, 0.45F);
            }

            this.matrices.scale(-0.9375F, -0.9375F, 0.9375F);
            this.matrices.translate(0.0F, -1.501F, 0.0F);

            int alphaInt = (int) (alpha * 255.0F);
            int tint = (alphaInt << 24) | (ghost.color & 0x00FFFFFF);

            ModelRenderer.begin();
            renderPlayerParts(model, tint);
            ModelRenderer.sealGeometry();
            this.matrices.popPose();

            ModelRenderer.flush(ghost.skin, 0.45F * alpha, true);
        }
    }

    private void applyCustomPose(PlayerModel model, int poseType, float progress) {

        model.hat.visible = false;
        model.jacket.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        model.leftPants.visible = false;
        model.rightPants.visible = false;

        if (poseType == 0) {
            model.body.xRot = -0.2F;
            model.body.yRot = 0.0F;
            model.body.zRot = 0.0F;

            model.head.xRot = -0.4F;
            model.head.yRot = 0.0F;
            model.head.zRot = 0.0F;

            float armSpread = 1.15F + 0.2F * (float) Math.sin(progress * Math.PI);
            model.rightArm.zRot = armSpread;
            model.leftArm.zRot = -armSpread;
            model.rightArm.xRot = -0.2F;
            model.leftArm.xRot = -0.2F;
            model.rightArm.yRot = 0.0F;
            model.leftArm.yRot = 0.0F;

            model.rightLeg.xRot = 0.25F;
            model.leftLeg.xRot = 0.15F;
            model.rightLeg.zRot = 0.08F;
            model.leftLeg.zRot = -0.08F;
        } else {
            model.body.xRot = 0.1F;
            model.body.yRot = 0.0F;
            model.body.zRot = 0.0F;

            model.head.xRot = -0.85F;
            model.head.yRot = 0.0F;
            model.head.zRot = 0.0F;

            float grasp = 0.15F * (float) Math.sin(progress * Math.PI * 2.5);
            model.rightArm.xRot = -2.45F - grasp;
            model.leftArm.xRot = -2.25F + grasp;

            model.rightArm.yRot = -0.12F;
            model.leftArm.yRot = 0.12F;
            model.rightArm.zRot = -0.15F;
            model.leftArm.zRot = 0.15F;

            model.rightLeg.xRot = 0.15F;
            model.leftLeg.xRot = -0.05F;
            model.rightLeg.yRot = 0.0F;
            model.leftLeg.yRot = 0.0F;
            model.rightLeg.zRot = 0.06F;
            model.leftLeg.zRot = -0.06F;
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
                this.slimModel = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot(), true);
            }
            return this.slimModel;
        } else {
            if (this.wideModel == null) {
                this.wideModel = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            }
            return this.wideModel;
        }
    }
}