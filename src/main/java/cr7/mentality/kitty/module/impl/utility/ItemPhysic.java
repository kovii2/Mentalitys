package cr7.mentality.kitty.module.impl.utility;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.phys.AABB;
import cr7.mentality.auxiliary.render.world.module.IItemPhysicsState;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;


public final class ItemPhysic extends Module {

    public static ItemPhysic INSTANCE;

    public final SliderSetting height = slider("Высота над полом", 0.02F, -0.05F, 0.15F, 0.01F);
    public final CheckBox randomAngle = checkbox("Случайный разворот", true);
    public final CheckBox onlyOnGround = checkbox("Только на земле", true);
    public final SliderSetting tumbleSpeed = slider("Скорость в воздухе", 1.8F, 0.5F, 5.0F, 0.2F).visible(onlyOnGround::getValue);

    public ItemPhysic() {
        super("ItemPhysic", "dasd", Category.UTILITY);sub("Misc");
        INSTANCE = this;
    }

    public void applyTransform(ItemEntityRenderState state, PoseStack poseStack) {
        boolean onGround = true;
        int entityId = 0;

        if (state instanceof IItemPhysicsState physicsState) {
            onGround = physicsState.mentality$isOnGround();
            entityId = physicsState.mentality$getEntityId();
        }

        AABB bb = state.item.getModelBoundingBox();
        boolean is3DBlock = bb != null && bb.getZsize() > 0.0625D;

        if (this.onlyOnGround.getValue() && !onGround) {
            float airRot = (state.ageInTicks * this.tumbleSpeed.getValue() * 10.0F) % 360.0F;
            poseStack.translate(0.0F, 0.18F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(airRot));
            poseStack.mulPose(Axis.YP.rotationDegrees(airRot * 0.6F));
            return;
        }

        if (is3DBlock) {
            float blockHeight = bb != null ? (float) bb.getYsize() * 0.5F : 0.125F;
            poseStack.translate(0.0F, blockHeight + this.height.getValue(), 0.0F);

            if (this.randomAngle.getValue()) {
                float staticAngle = (float) ((entityId * 37) % 360);
                poseStack.mulPose(Axis.YP.rotationDegrees(staticAngle));
            }
        } else {
            poseStack.translate(0.0F, this.height.getValue() + 0.02F, 0.0F);

            poseStack.mulPose(Axis.XP.rotationDegrees(90));

            if (this.randomAngle.getValue()) {
                float staticAngle = (float) ((entityId * 37) % 360);
                poseStack.mulPose(Axis.ZP.rotationDegrees(staticAngle));
            }
        }
    }
}