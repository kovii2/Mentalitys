package cr7.mentality.enjoy.mixin.client;

import cr7.mentality.kitty.module.impl.render.cosmetic.CapeCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.SkinCosmetic;
import cr7.mentality.kitty.module.impl.utility.Removals;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    @Unique
    private static final Identifier mentality$FBG_CAPE_ID = Identifier.fromNamespaceAndPath("mentality", "images/cape/fbgroup.png");

    @Unique
    private static final Identifier mentality$BK_CAPE_ID = Identifier.fromNamespaceAndPath("mentality", "images/cape/bkgroup.png");

    @Unique
    private static final ClientAsset.ResourceTexture mentality$FBG_CAPE_TEXTURE = new ClientAsset.ResourceTexture(mentality$FBG_CAPE_ID, mentality$FBG_CAPE_ID);

    @Unique
    private static final ClientAsset.ResourceTexture mentality$BK_CAPE_TEXTURE = new ClientAsset.ResourceTexture(mentality$BK_CAPE_ID, mentality$BK_CAPE_ID);

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void onGetSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;

        if (!player.isLocalPlayer()) {
            return;
        }

        PlayerSkin skin = cir.getReturnValue();
        if (skin == null) {
            return;
        }

        ClientAsset.Texture body = skin.body();
        SkinCosmetic skinCosmetic = SkinCosmetic.INSTANCE;
        if (skinCosmetic != null) {
            Identifier custom = skinCosmetic.texture();
            if (custom != null) {
                body = new ClientAsset.ResourceTexture(custom, custom);
            }
        }

        ClientAsset.ResourceTexture cape = null;
        CapeCosmetic capeCosmetic = CapeCosmetic.INSTANCE;
        if (capeCosmetic != null) {
            CapeCosmetic.CapeMode capeMode = capeCosmetic.mode();
            if (capeMode == CapeCosmetic.CapeMode.FBG) {
                cape = mentality$FBG_CAPE_TEXTURE;
            } else if (capeMode == CapeCosmetic.CapeMode.BK) {
                cape = mentality$BK_CAPE_TEXTURE;
            } else if (capeMode == CapeCosmetic.CapeMode.CUSTOM) {
                Identifier customCape = capeCosmetic.texture();
                if (customCape != null) {
                    cape = new ClientAsset.ResourceTexture(customCape, customCape);
                }
            }
        }

        if (cape == null && body == skin.body()) {
            return;
        }

        ClientAsset.Texture finalCape = cape != null ? cape : skin.cape();
        PlayerSkin customSkin = new PlayerSkin(
                body,
                finalCape,
                skin.elytra() != null ? skin.elytra() : finalCape,
                skin.model(),
                skin.secure()
        );
        cir.setReturnValue(customSkin);
    }

    @Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
    private void onGetFieldOfViewModifier(boolean firstPerson, float effectScale, CallbackInfoReturnable<Float> cir) {
        if (Removals.INSTANCE != null && Removals.INSTANCE.isBadEffectsDisabled()) {
            AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
            if (player.hasEffect(MobEffects.SLOWNESS)) {
                if (cir.getReturnValueF() < 1.0F) {
                    cir.setReturnValue(1.0F);
                }
            }
        }
    }
}
