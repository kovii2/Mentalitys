package cr7.mentality.enjoy.mixin.render;

import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import cr7.mentality.auxiliary.render.world.module.IItemPhysicsState;


@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements IItemPhysicsState {
    @Unique private boolean mentality$onGround;
    @Unique private int mentality$entityId;

    @Override public boolean mentality$isOnGround() { return this.mentality$onGround; }
    @Override public void mentality$setOnGround(boolean onGround) { this.mentality$onGround = onGround; }
    @Override public int mentality$getEntityId() { return this.mentality$entityId; }
    @Override public void mentality$setEntityId(int id) { this.mentality$entityId = id; }
}