package cr7.mentality.enjoy.mixin.render;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.Client;
import cr7.mentality.kitty.module.impl.render.Chams;
import cr7.mentality.kitty.module.impl.render.NameTags;


@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {

    @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
    private void hideEntityNameTag(Entity entity, CallbackInfoReturnable<Component> cir) {
        NameTags module = Client.INSTANCE.moduleManager.getNameTags();
        if (module != null && module.isState() && entity instanceof Player) {
            cir.setReturnValue(null);
        }
    }
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void onShouldRender(T entity, Frustum frustum, double camX, double camY, double camZ, CallbackInfoReturnable<Boolean> cir) {
        Chams chams = Chams.INSTANCE;
        if (chams != null && chams.isEnabled() && chams.isValidTarget(entity)) {
            cir.setReturnValue(true);
        }
    }

}