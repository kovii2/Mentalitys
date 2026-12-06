package cr7.mentality.kitty.module.impl.utility;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.auxiliary.player.InventoryUtil;
import cr7.mentality.auxiliary.player.SwapManager;
import cr7.mentality.auxiliary.player.TaskUtil;
import cr7.mentality.auxiliary.render.impl.module.hitmodels.ModelRenderer;
import cr7.mentality.cc.utils.RayTraceUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.KeyboardInputEvent;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import cr7.mentality.enjoy.event.list.MouseInputEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.render.ViewModel;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.sosiski.friend.FriendManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

public final class ClickAction extends Module {

    public final BindSetting key = bind("Pearl", GLFW.GLFW_KEY_UNKNOWN);
    private final BindSetting keyf = bind("Friend Add", KeyUtil.UNBOUND);
    private final CheckBox modelOnPos = checkbox("Model On Pos", true);

    private static final float MODEL_ALPHA = 0.55F;
    private static final double MODEL_MAX_DISTANCE_SQ = 36864.0D;
    private static final long MODEL_FADE_NANOS = 350000000L;

    private final PoseStack modelMatrices = new PoseStack();
    private PlayerModel wideModel;
    private PlayerModel slimModel;
    private Vec3 modelLanding;
    private float modelYaw;
    private long modelLastSeenNanos;

    private boolean throwQueued = false;

    public ClickAction() {
        super("ClickAction", "Кидает по бинду чё-то", Category.UTILITY);
        sub("Equip");
    }

    @Override
    protected void onDisable() {
        reset();
    }

    private void reset() {
        throwQueued = false;
        modelLanding = null;
        modelLastSeenNanos = 0L;
        SwapManager.INSTANCE.reset();
        InventoryUtil.desyncCounter = 0.0F;
    }

    private boolean isMenuOpen() {
        if (PanelRefractions.isOpen() || PanelRefractions.isTyping()) return true;
        if (ViewModel.INSTANCE != null && ViewModel.INSTANCE.isEditorOpen()) return true;
        try { if (screen() != null) return true; } catch (Throwable ignored) {}
        try { if (mc.gui != null && mc.gui.screen() != null) return true; } catch (Throwable ignored) {}
        return false;
    }

    @EventTarget
    public void onKeyboardInput(KeyboardInputEvent event) {
        if (isMenuOpen()) return;
        if (event.getAction() == GLFW.GLFW_PRESS && keyf.matches(event.getKey())) {
            handleAction();
        }
        if (event.getAction() == GLFW.GLFW_PRESS && key.matches(event.getKey())) {
            queueThrow();
        }
    }

    @EventTarget
    public void onMouseInput(MouseInputEvent event) {
        if (isMenuOpen()) return;
        if (event.getAction() == GLFW.GLFW_PRESS && keyf.matchesMouse(event.getButton())) {
            if (handleAction()) {
                event.cancel();
            }
        }
        if (event.getAction() == GLFW.GLFW_PRESS && key.matchesMouse(event.getButton()) && queueThrow()) {
            event.cancel();
        }
    }

    private boolean queueThrow() {
        if (isMenuOpen() || mc.player == null) return false;
        if (SwapManager.INSTANCE.waitSwapping || TaskUtil.hasTasks()) return false;

        throwQueued = true;
        return true;
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;

        if (!inGame() || player() == null || mc.gameMode == null || isMenuOpen()) {
            throwQueued = false;
            return;
        }

        if (InventoryUtil.desyncCounter > 0.0F) {
            InventoryUtil.desyncCounter -= 1.0F;
        }

        if (throwQueued) {
            throwQueued = false;

            LocalPlayer player = player();
            if (SwapManager.INSTANCE.waitSwapping || TaskUtil.hasTasks()) return;
            if (player.getCooldowns().isOnCooldown(new ItemStack(Items.ENDER_PEARL))) return;

            InventoryUtil.legitThrow(Items.ENDER_PEARL);
        }
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (player() == null) return;

        if (event.getPacket() instanceof ClientboundContainerSetContentPacket packet && !InventoryUtil.savedItems.isEmpty()) {
            if (InventoryUtil.desyncCounter >= 2.0F) {
                InventoryUtil.savedItems = NonNullList.withSize(36, ItemStack.EMPTY);
                return;
            }

            int matches = 0;
            for (int i = 0; i < 36; i++) {
                int value = i + 9;
                if (value < packet.items().size()) {
                    ItemStack serverItem = packet.items().get(value);
                    int targetIndex = value >= 36 ? value - 36 : value;
                    if (targetIndex < InventoryUtil.savedItems.size() && serverItem.getItem().equals(InventoryUtil.savedItems.get(targetIndex).getItem())) {
                        matches++;
                    }
                }
            }

            ItemStack lastItem = packet.items().isEmpty() ? ItemStack.EMPTY : packet.items().getLast();
            if (matches >= 36 || (matches >= 34 && (lastItem.is(Items.ENDER_PEARL) || InventoryUtil.desyncCounter == 0.0F))) {
                if (matches >= 36 || (matches >= 34 && InventoryUtil.desyncCounter == 0.0F && !lastItem.is(Items.ENDER_PEARL))) {
                    InventoryUtil.desyncCounter++;
                }
                event.cancel();
            }
        }

        if (event.getPacket() instanceof ClientboundContainerSetSlotPacket packet && InventoryUtil.desyncCounter == 0.0F && packet.getItem().is(Items.ENDER_PEARL)) {
            event.cancel();
        }
       // }
    }

    private record Landing(Vec3 pos) {}

    private ThrownEnderpearl findOwnPearl() {
        if (mc.level == null || mc.player == null) return null;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof ThrownEnderpearl pearl
                    && !pearl.isRemoved()
                    && pearl.isAlive()
                    && pearl.getOwner() == mc.player) {
                return pearl;
            }
        }

        return null;
    }

    private Landing simulateLanding(ThrownEnderpearl pearl) {
        if (mc.level == null) return null;

        Vec3 motion = pearl.getDeltaMovement();
        if (motion.lengthSqr() < 0.0001D) return null;

        double posX = pearl.getX();
        double posY = pearl.getY();
        double posZ = pearl.getZ();
        double velX = motion.x;
        double velY = motion.y;
        double velZ = motion.z;

        for (int tick = 0; tick < 300; tick++) {
            Vec3 from = new Vec3(posX, posY, posZ);
            Vec3 to = new Vec3(posX + velX, posY + velY, posZ + velZ);

            Vec3 entityHit = traceEntity(pearl, from, to);
            if (entityHit != null) return new Landing(entityHit);

            HitResult blockHit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pearl));
            if (blockHit.getType() != HitResult.Type.MISS) return new Landing(blockHit.getLocation());

            posX += velX;
            posY += velY;
            posZ += velZ;

            velX *= 0.99D;
            velY *= 0.99D;
            velZ *= 0.99D;
            velY -= 0.03D;

            if (posY < mc.level.getMinY() - 20) break;
        }

        return new Landing(new Vec3(posX, posY, posZ));
    }

    private Vec3 traceEntity(ThrownEnderpearl pearl, Vec3 start, Vec3 end) {
        if (mc.level == null) return null;

        AABB box = new AABB(start, end).inflate(0.5D);
        double minDistance = Double.MAX_VALUE;
        Vec3 hitPos = null;

        for (Entity entity : mc.level.getEntities(pearl, box, e -> !e.isSpectator() && e.isPickable() && e.isAlive())) {
            if (entity == pearl || entity == mc.player || entity == pearl.getOwner()) continue;

            Optional<Vec3> clip = entity.getBoundingBox().inflate(0.3D).clip(start, end);
            if (clip.isPresent()) {
                double distance = start.distanceToSqr(clip.get());
                if (distance < minDistance) {
                    minDistance = distance;
                    hitPos = clip.get();
                }
            }
        }

        return hitPos;
    }

    @EventTarget
    public void onWorldRenderPost(LevelRenderPostEvent event) {
        if (!modelOnPos.getValue() || mc.player == null || mc.level == null || isMenuOpen()) {
            this.modelLanding = null;
            return;
        }

        long now = System.nanoTime();
        float visibility = 1.0F;
        ThrownEnderpearl pearl = findOwnPearl();

        if (pearl != null) {
            Landing landing = simulateLanding(pearl);
            if (landing == null) return;

            this.modelLanding = landing.pos();
            double dx = mc.player.getX() - landing.pos().x;
            double dz = mc.player.getZ() - landing.pos().z;
            this.modelYaw = (float) Math.toDegrees(Math.atan2(dx, dz));
            this.modelLastSeenNanos = now;
        } else {
            if (this.modelLanding == null) return;

            float fade = (float) (now - this.modelLastSeenNanos) / (float) MODEL_FADE_NANOS;
            if (fade >= 1.0F) {
                this.modelLanding = null;
                return;
            }

            visibility = Mth.clamp(1.0F - fade, 0.0F, 1.0F);
        }

        if (this.modelLanding == null) return;

        Vec3 camera = event.getCameraPos();
        if (this.modelLanding.distanceToSqr(camera) > MODEL_MAX_DISTANCE_SQ) return;

        LocalPlayer self = mc.player;
        PlayerModel model = model(self.getSkin().model() == PlayerModelType.SLIM);

        this.modelMatrices.pushPose();
        this.modelMatrices.translate(this.modelLanding.x - camera.x, this.modelLanding.y - camera.y, this.modelLanding.z - camera.z);
        this.modelMatrices.mulPose(Axis.YP.rotationDegrees(180.0F - this.modelYaw));
        this.modelMatrices.scale(-0.9375F, -0.9375F, 0.9375F);
        this.modelMatrices.translate(0.0F, -1.501F, 0.0F);

        int tint = (int) (MODEL_ALPHA * visibility * 255.0F) << 24 | 0xFFFFFF;

        ModelRenderer.begin();
        renderParts(model, tint);
        ModelRenderer.sealGeometry();
        this.modelMatrices.popPose();

        ModelRenderer.flush(self.getSkin().body().texturePath(), 0.0F, true);
    }

    private void renderParts(PlayerModel model, int tint) {
        model.head.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.body.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightArm.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftArm.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightLeg.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftLeg.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.hat.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.jacket.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightSleeve.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftSleeve.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.rightPants.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
        model.leftPants.render(this.modelMatrices, ModelRenderer.CONSUMER, 15728880, 0, tint);
    }

    private PlayerModel model(boolean slim) {
        if (slim) {
            if (this.slimModel == null) {
                this.slimModel = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot(), true);
            }

            return this.slimModel;
        }

        if (this.wideModel == null) {
            this.wideModel = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        }

        return this.wideModel;
    }

    private boolean handleAction() {
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) return false;

        Entity target = RayTraceUtils.getTargetEntity(6.0);
        if (target instanceof Player player && player != mc.player) {
            String name = player.getGameProfile().name();
            boolean added = FriendManager.getInstance().toggle(name);
            if (added) {
                ChatUtil.success("Игрок §a" + name + "§r добавлен в список друзей!");
            } else {
                ChatUtil.error("Игрок §c" + name + "§r удален из списка друзей!");
            }
            return true;
        }
        return false;
    }
}