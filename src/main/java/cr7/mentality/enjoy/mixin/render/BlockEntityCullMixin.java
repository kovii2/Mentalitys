package cr7.mentality.enjoy.mixin.render;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.kitty.module.impl.utility.Optimizer;


@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityCullMixin {

    @Shadow private Vec3 cameraPos;

    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity, S extends BlockEntityRenderState> void onTryExtractRenderState(
            E blockEntity, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breakProgress, boolean isGloballyRendered, CallbackInfoReturnable<S> cir
    ) {
        if (!Optimizer.isBlockEntityCullActive()) return;
        if (isGloballyRendered) return;
        if (this.cameraPos == null) return;

        BlockPos pos = blockEntity.getBlockPos();
        double dx = this.cameraPos.x - (pos.getX() + 0.5);
        double dy = this.cameraPos.y - (pos.getY() + 0.5);
        double dz = this.cameraPos.z - (pos.getZ() + 0.5);
        double distSq = dx * dx + dy * dy + dz * dz;

        double maxDist = Optimizer.INSTANCE.getBlockEntityDist().getValue();
        if (distSq > maxDist * maxDist) {
            cir.setReturnValue(null);
        }
    }
}