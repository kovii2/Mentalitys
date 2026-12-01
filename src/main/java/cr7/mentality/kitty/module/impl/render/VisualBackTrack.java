package cr7.mentality.kitty.module.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.world.module.hitmodels.ModelRenderer;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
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

public final class VisualBackTrack extends Module {

    public final SliderSetting delayMs = slider("Задержка (мс)", 400.0F, 50.0F, 2000.0F, 10.0F);
    public final CheckBox themeColor = checkbox("Цвет из темы", true);
    public final ColorSetting color = color("Цвет", ColorUtil.rgba(0, 200, 255, 255))
            .visible(() -> !themeColor.getValue());

    public final SliderSetting alpha = slider("Прозрачность", 0.70F, 0.1F, 1.0F, 0.05F);
    public final CheckBox fullbright = checkbox("Fullbright", true);
    public final CheckBox hideWhenStill = checkbox("Скрывать на месте", true);
    public final CheckBox onlyThirdPerson = checkbox("Только от 3-го лица", false);

    private final List<HistorySnapshot> history = new ArrayList<>();
    private final PoseStack matrices = new PoseStack();

    private PlayerModel wideModel;
    private PlayerModel slimModel;

    public VisualBackTrack() {
        super("VisualBackTrack", "Тест", Category.RENDER);
        sub("World");
    }

    public int getColor() {
        return this.themeColor.getValue() ? Theme.getAccentColor() : this.color.getValue();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        synchronized (this.history) {
            this.history.clear();
        }
    }

    @EventTarget
    public void onWorldRenderPost(LevelRenderPostEvent event) {
        if (!isEnabled() || mc.player == null || mc.level == null) return;

        if (this.onlyThirdPerson.getValue() && mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        long now = System.currentTimeMillis();

        synchronized (this.history) {
            this.history.add(new HistorySnapshot(
                    now,
                    mc.player.position(),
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

            long maxKeepTime = (long) (this.delayMs.getValue() + 800.0F);
            this.history.removeIf(snap -> (now - snap.time) > maxKeepTime);
        }

        renderBackTrack(event.getCameraPos());
    }

    private void renderBackTrack(Vec3 camera) {
        long now = System.currentTimeMillis();
        long targetTime = now - this.delayMs.getValue().longValue();

        HistorySnapshot before = null;
        HistorySnapshot after = null;

        synchronized (this.history) {
            if (this.history.size() < 2) return;

            for (int i = 0; i < this.history.size() - 1; i++) {
                HistorySnapshot s1 = this.history.get(i);
                HistorySnapshot s2 = this.history.get(i + 1);
                if (s1.time <= targetTime && s2.time >= targetTime) {
                    before = s1;
                    after = s2;
                    break;
                }
            }

            if (before == null) {
                before = this.history.getFirst();
                after = before;
            }
        }

        float t = 0.0F;
        if (after.time > before.time) {
            t = (float) (targetTime - before.time) / (float) (after.time - before.time);
            t = Mth.clamp(t, 0.0F, 1.0F);
        }

        Vec3 interpolatedPos = new Vec3(
                Mth.lerp(t, before.pos.x, after.pos.x),
                Mth.lerp(t, before.pos.y, after.pos.y),
                Mth.lerp(t, before.pos.z, after.pos.z)
        );

        if (this.hideWhenStill.getValue() && interpolatedPos.distanceToSqr(mc.player.position()) < 0.04) {
            return;
        }

        float bodyYaw = Mth.rotLerp(t, before.bodyYaw, after.bodyYaw);
        float headYaw = Mth.rotLerp(t, before.headYaw, after.headYaw);
        float pitch = Mth.lerp(t, before.pitch, after.pitch);
        float walkPos = Mth.lerp(t, before.walkPos, after.walkPos);
        float walkSpeed = Mth.lerp(t, before.walkSpeed, after.walkSpeed);

        PlayerModel model = getModel(after.isSlim);
        applyPose(model, bodyYaw, headYaw, pitch, walkPos, walkSpeed, after.crouching, after.fallFlying);

        this.matrices.pushPose();
        this.matrices.translate(interpolatedPos.x - camera.x,
                interpolatedPos.y - camera.y,
                interpolatedPos.z - camera.z);
        this.matrices.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));

        if (after.fallFlying) {
            this.matrices.mulPose(Axis.XP.rotationDegrees(-90.0F - pitch));
            this.matrices.translate(0.0F, -1.0F, 0.3F);
        }

        this.matrices.scale(-0.9375F, -0.9375F, 0.9375F);
        this.matrices.translate(0.0F, -1.501F, 0.0F);

        float a = this.alpha.getValue();
        int alphaByte = Math.min(255, Math.max(0, (int) (a * 255.0F)));
        int finalColor = (alphaByte << 24) | (getColor() & 0x00FFFFFF);

        ModelRenderer.begin();
        renderPlayerParts(model, finalColor);
        ModelRenderer.sealGeometry();
        this.matrices.popPose();

        float glow = this.fullbright.getValue() ? 0.45F * a : 0.0F;
        ModelRenderer.flush(after.skin, glow, true);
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

    private static class HistorySnapshot {
        final long time;
        final Vec3 pos;
        final Identifier skin;
        final boolean isSlim;
        final float bodyYaw;
        final float headYaw;
        final float pitch;
        final float walkPos;
        final float walkSpeed;
        final boolean crouching;
        final boolean fallFlying;

        HistorySnapshot(long time, Vec3 pos, Identifier skin, boolean isSlim,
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
}