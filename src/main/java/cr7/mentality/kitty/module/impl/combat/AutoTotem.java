package cr7.mentality.kitty.module.impl.combat;

import cr7.mentality.auxiliary.client.KeyCheck;
import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.SkipEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

public final class AutoTotem extends Module {

    private static AutoTotem INSTANCE;

    public enum Protection {
        NONE,
        OFFHAND,
        BOTH_HANDS
    }

    public final CheckBox saveEnchanted = checkbox("Сохранять зачарованные", true);
    public final MultiModeSetting conditions = multiMode("Работать на", "Трезубцы", "Падение", "Динамит A", "Динамит B");
    public final SliderSetting health = slider("Здоровье", 4.5f, 1.0f, 20.0f, 0.5f);
    public final SliderSetting healthElytra = slider("Здоровье на элитрах", 4.5f, 1.0f, 20.0f, 0.5f);
    public final SliderSetting damageFromCrystal = slider("Урон от кристалла", 4.5f, 1.0f, 100.0f, 0.5f);
    public final SliderSetting damageFromAnchor = slider("Урон от якоря", 4.5f, 1.0f, 100.0f, 0.5f);
    public final SliderSetting damageFromCart = slider("Урон от вагонетки TNT", 4.5f, 1.0f, 100.0f, 0.5f);

    public final Map<Integer, Vec3> knownCrystals = new HashMap<>();
    public final List<BlockPos> knownAnchors = new ArrayList<>();
    public final Map<Integer, Vec3> knownDangerousDynamites = new HashMap<>();
    public final Queue<Packet<?>> pendingPackets = new ConcurrentLinkedQueue<>();
    public final Deque<Vec3> positionHistory = new ArrayDeque<>(3);

    public ClientLevel trackedLevel;
    public LocalPlayer trackedPlayer;

    public ItemStack swapBackStack = ItemStack.EMPTY;
    public int swapBackSlot = -1;
    public ItemStack mainHandSwapBackStack = ItemStack.EMPTY;
    public int mainHandSwapBackSlot = -1;
    public int mainHandHotbarSlot = -1;

    public int cooldownTicks = 0;
    public int safeTicks = 0;
    public boolean swappedByModule = false;
    public boolean mainHandSwappedByModule = false;
    public boolean offhandSwapPending = false;
    public boolean mainHandSwapPending = false;
    public boolean fallDangerActive = false;
    public long groundPopReadyAtNanos = 0L;
    public int groundPopCount = 0;

    public AutoTotem() {
        super("AutoTotem", "Автоматически берет тотем наверное", Category.COMBAT);sub("Basic");
        INSTANCE = this;
    }



    @Override
    protected void onDisable() {
        if (mc.player != null && mc.player == this.trackedPlayer && mc.level != null) {
            if (this.mainHandSwappedByModule) {
                this.swapMainHandBack();
            }
            if (this.swappedByModule) {
                this.swapBack();
            }
        }
        this.resetRuntimeState();
        this.trackedPlayer = null;
        this.trackedLevel = null;
        super.onDisable();
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        Packet<?> packet = event.getPacket();
        if (packet instanceof ClientboundEntityEventPacket || packet instanceof ClientboundExplodePacket) {
            this.pendingPackets.add(packet);
        }
    }

    @EventTarget
    public void onSkip(SkipEvent event) {
        if (mc.player != null && mc.level != null) {
            if (this.trackedLevel != mc.level || this.trackedPlayer != mc.player) {
                this.resetRuntimeState();
                this.trackedLevel = mc.level;
                this.trackedPlayer = mc.player;
            }

            this.processPendingPackets();
            this.refreshCrystalPositions();
            this.refreshAnchorPositions();
            this.refreshDangerousDynamitePositions();
            this.recordPlayerPosition();
            this.tickAutoTotem();
        } else {
            this.resetRuntimeState();
            this.trackedPlayer = null;
            this.trackedLevel = null;
        }
    }

    public void tickAutoTotem() {
        if (!this.canOperate()) {
            this.fallDangerActive = false;
            this.safeTicks = 0;
            this.tickCooldown();
            return;
        }

        Protection protection = this.evaluateProtectionMode();

        if (protection == Protection.BOTH_HANDS) {
            this.safeTicks = 0;
            this.swapTotemsToBothHands();
        } else if (protection == Protection.OFFHAND) {
            this.safeTicks = 0;
            this.swapTotem();
            if (this.mainHandSwappedByModule) {
                if (this.cooldownTicks > 0) {
                    this.tickCooldown();
                } else {
                    this.swapMainHandBack();
                }
            }
        } else {
            if (!this.swappedByModule && !this.mainHandSwappedByModule) {
                this.safeTicks = 0;
            } else {
                this.safeTicks++;
            }

            if (this.cooldownTicks > 0) {
                this.tickCooldown();
            } else if (this.safeTicks >= 10) {
                if (this.mainHandSwappedByModule) {
                    this.swapMainHandBack();
                } else if (this.swappedByModule) {
                    this.swapBack();
                }
            }
        }
    }

    public Protection evaluateProtectionMode() {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return Protection.NONE;

        BlockPos groundY = player.blockPosition();
        int minY = mc.level.getMinY();
        for (int i = player.blockPosition().getY(); i > minY; i--) {
            groundY = new BlockPos(groundY.getX(), i, groundY.getZ());
            if (mc.level.getBlockState(groundY).isSolid()) {
                break;
            }
        }

        boolean fallDanger = this.conditions.isEnabled("Падение") && (
                player.isFallFlying()
                        ? player.fallDistance > 10.0 && player.blockPosition().getY() - groundY.getY() < 8
                        : player.fallDistance > 10.0
        );

        if (mc.level.getBlockState(groundY.above()).getBlock() == Blocks.WATER) {
            fallDanger = false;
        }

        if (fallDanger && !this.fallDangerActive) {
            this.addCooldown(2);
        }
        this.fallDangerActive = fallDanger;

        if (!this.knownDangerousDynamites.isEmpty()) {
            return Protection.BOTH_HANDS;
        }

        float currentHealth = this.currentHealth();
        if (currentHealth <= this.health.getValue()) {
            return Protection.OFFHAND;
        }

        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.is(Items.ELYTRA) && currentHealth <= this.healthElytra.getValue()) {
            return Protection.OFFHAND;
        }

        float crystalDamageThreshold = this.damageFromCrystal.getValue();
        for (Vec3 crystalPos : this.knownCrystals.values()) {
            if (calculateExplosionDamage(crystalPos, player, 6.0f) > crystalDamageThreshold) {
                return Protection.OFFHAND;
            }
        }

        Vec3 pastPos = this.positionTwoTicksAgo();
        if (pastPos != null) {
            for (Vec3 crystalPos : this.knownCrystals.values()) {
                if (calculateExplosionDamageAt(crystalPos, player, pastPos, 6.0f) > crystalDamageThreshold) {
                    return Protection.OFFHAND;
                }
            }
        }

        float anchorDamageThreshold = this.damageFromAnchor.getValue();
        for (BlockPos anchorPos : this.knownAnchors) {
            Vec3 center = Vec3.atCenterOf(anchorPos);
            if (calculateExplosionDamage(center, player, 5.0f) > anchorDamageThreshold) {
                return Protection.OFFHAND;
            }
        }

        if (pastPos != null) {
            for (BlockPos anchorPos : this.knownAnchors) {
                Vec3 center = Vec3.atCenterOf(anchorPos);
                if (calculateExplosionDamageAt(center, player, pastPos, 5.0f) > anchorDamageThreshold) {
                    return Protection.OFFHAND;
                }
            }
        }

        float cartDamageThreshold = this.damageFromCart.getValue();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof MinecartTNT && calculateExplosionDamage(entity.position(), player, 4.0f) > cartDamageThreshold) {
                return Protection.OFFHAND;
            }
        }

        if (fallDanger) {
            return Protection.OFFHAND;
        } else if (this.conditions.isEnabled("Трезубцы")) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof ThrownTrident trident) {
                    if (trident.distanceTo(player) <= 4.0 && trident.getDeltaMovement().lengthSqr() > 0.1) {
                        return Protection.OFFHAND;
                    }
                }
            }
        }

        return Protection.NONE;
    }

    public void refreshDangerousDynamitePositions() {
        this.knownDangerousDynamites.clear();
        boolean watchA = this.conditions.isEnabled("Динамит A");
        boolean watchB = this.conditions.isEnabled("Динамит B");
        if (watchA || watchB) {
            String normalizedA = normalizeDynamiteLabel("Динамит A");
            String normalizedB = normalizeDynamiteLabel("Динамит B");

            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof PrimedTnt dynamite) {
                    int fuse = dynamite.getFuse();
                    if (fuse > 0 && fuse <= 40) {
                        String label = dynamite.getCustomName() != null ? dynamite.getCustomName().getString() : dynamite.getName().getString();
                        String normalized = normalizeDynamiteLabel(label);
                        if ((watchA && normalized.equals(normalizedA)) || (watchB && normalized.equals(normalizedB))) {
                            this.knownDangerousDynamites.put(dynamite.getId(), dynamite.position());
                        }
                    }
                }
            }
        }
    }

    public static String normalizeDynamiteLabel(String label) {
        return label.trim().replace(' ', ' ').replaceAll("\\s+", " ").toUpperCase(Locale.ROOT).replace('А', 'A').replace('В', 'B');
    }

    public float currentHealth() {
        return mc.player.getHealth() + (
                mc.player.hasEffect(MobEffects.ABSORPTION) && mc.player.getEffect(MobEffects.ABSORPTION).getDuration() > 40
                        ? mc.player.getAbsorptionAmount()
                        : 0.0F
        );
    }

    public boolean swapTotem() {
        ItemStack offhand = mc.player.getOffhandItem();
        boolean offhandTotem = offhand.is(Items.TOTEM_OF_UNDYING);
        boolean preserveEnchanted = this.saveEnchanted.getValue();
        if (!offhandTotem || (preserveEnchanted && this.isEnchanted(offhand) && !this.swappedByModule)) {
            if (this.offhandSwapPending) {
                return true;
            }

            int slot = this.findTotemSlot(
                    preserveEnchanted,
                    this.mainHandSwappedByModule ? this.mainHandHotbarSlot : -1,
                    this.mainHandSwappedByModule ? this.mainHandSwapBackSlot : -1
            );
            if (slot == -1) {
                return offhandTotem;
            }

            if (this.equipOffhandTotem(slot)) {
                this.addCooldown(2);
            }

            return true;
        } else {
            return true;
        }
    }

    public void swapTotemsToBothHands() {
        if (this.mainHandSwappedByModule && this.mainHandHotbarSlot >= 0 && mc.player.getInventory().getSelectedSlot() != this.mainHandHotbarSlot) {
            mc.player.getInventory().setSelectedSlot(this.mainHandHotbarSlot);
        }

        boolean preserveEnchanted = this.saveEnchanted.getValue();
        ItemStack offhand = mc.player.getOffhandItem();
        ItemStack mainHand = mc.player.getMainHandItem();
        boolean offhandReady = offhand.is(Items.TOTEM_OF_UNDYING);
        boolean mainHandReady = mainHand.is(Items.TOTEM_OF_UNDYING);
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        int offhandSource = -1;
        if (!offhandReady && !this.offhandSwapPending) {
            offhandSource = this.findTotemSlot(
                    preserveEnchanted, mainHand.is(Items.TOTEM_OF_UNDYING) ? selectedSlot : -1, this.mainHandSwappedByModule ? this.mainHandSwapBackSlot : -1
            );
        }

        int mainHandSource = -1;
        if (!mainHandReady && !this.mainHandSwapPending) {
            mainHandSource = this.findTotemSlot(
                    preserveEnchanted, offhandSource, selectedSlot, this.protectedTotemSlot(), this.mainHandSwappedByModule ? this.mainHandSwapBackSlot : -1
            );
        }

        boolean changed = false;
        if (offhandSource != -1) {
            changed |= this.equipOffhandTotem(offhandSource);
        }

        if (mainHandSource != -1) {
            changed |= this.equipMainHandTotem(mainHandSource);
        }

        if (changed) {
            this.addCooldown(2);
        }
    }

    public boolean equipOffhandTotem(int slot) {
        if (this.offhandSwapPending) {
            return false;
        }

        if (slot > 8 && System.nanoTime() < this.groundPopReadyAtNanos) {
            return false;
        }

        if (!this.swappedByModule) {
            this.swapBackStack = mc.player.getOffhandItem().copy();
            this.swapBackSlot = slot;
            this.swappedByModule = true;
        }

        return this.queueOffhandSwap(slot, null);
    }

    public boolean equipMainHandTotem(int slot) {
        if (this.mainHandSwapPending) {
            return false;
        }

        int selectedSlot = this.mainHandSwappedByModule ? this.mainHandHotbarSlot : mc.player.getInventory().getSelectedSlot();
        if (!this.mainHandSwappedByModule) {
            this.mainHandSwapBackStack = mc.player.getMainHandItem().copy();
            this.mainHandSwapBackSlot = slot;
            this.mainHandHotbarSlot = selectedSlot;
            this.mainHandSwappedByModule = true;
        }

        if (mc.player.getInventory().getSelectedSlot() != selectedSlot) {
            mc.player.getInventory().setSelectedSlot(selectedSlot);
        }

        return this.queueMainHandSwap(slot, selectedSlot, null);
    }

    public int findTotemSlot(boolean preserveEnchanted, int... excludedSlots) {
        int plain = this.findTotemSlot(false, excludedSlots, false);
        return plain != -1 ? plain : this.findTotemSlot(true, excludedSlots, preserveEnchanted);
    }

    public int findTotemSlot(boolean enchanted, int[] excludedSlots, boolean excludeProtectedTotem) {
        int protectedSlot = excludeProtectedTotem ? this.protectedTotemSlot() : -1;

        for (int slot = 0; slot < 36; slot++) {
            if (slot != protectedSlot && !isExcluded(slot, excludedSlots)) {
                ItemStack stack = mc.player.getInventory().getItem(slot);
                if (stack.is(Items.TOTEM_OF_UNDYING) && this.isEnchanted(stack) == enchanted) {
                    return slot;
                }
            }
        }

        return -1;
    }

    public static boolean isExcluded(int slot, int[] excludedSlots) {
        for (int excluded : excludedSlots) {
            if (slot == excluded) {
                return true;
            }
        }
        return false;
    }

    public void swapBack() {
        if (this.swappedByModule && mc.player != null && !this.offhandSwapPending) {
            ItemStack offhand = mc.player.getOffhandItem();
            if (this.swapBackStack.isEmpty()) {
                this.clearSwapState();
            } else if (this.matchesSwapBackStack(offhand)) {
                this.clearSwapState();
            } else {
                int oldItemSlot = this.isSwapBackStackAt(this.swapBackSlot) ? this.swapBackSlot : this.findSlot(this::matchesSwapBackStack);
                if (oldItemSlot != -1) {
                    this.queueOffhandSwap(oldItemSlot, this::clearSwapState);
                }
            }
        }
    }

    public void swapMainHandBack() {
        if (this.mainHandSwappedByModule && mc.player != null && !this.mainHandSwapPending) {
            if (this.mainHandHotbarSlot >= 0 && this.mainHandHotbarSlot <= 8) {
                ItemStack protectedSlotStack = mc.player.getInventory().getItem(this.mainHandHotbarSlot);
                if (this.mainHandSwapBackStack.isEmpty()) {
                    this.clearMainHandSwapState();
                } else if (this.matchesMainHandSwapBackStack(protectedSlotStack)) {
                    this.clearMainHandSwapState();
                } else {
                    int oldItemSlot = this.isMainHandSwapBackStackAt(this.mainHandSwapBackSlot)
                            ? this.mainHandSwapBackSlot
                            : this.findSlot(this::matchesMainHandSwapBackStack);
                    if (oldItemSlot != -1) {
                        this.queueMainHandSwap(oldItemSlot, this.mainHandHotbarSlot, this::clearMainHandSwapState);
                    }
                }
            } else {
                this.clearMainHandSwapState();
            }
        }
    }

    public boolean queueOffhandSwap(int inventorySlot, Runnable completion) {
        if (this.offhandSwapPending) {
            return false;
        }

        this.offhandSwapPending = true;
        Runnable finished = () -> {
            this.offhandSwapPending = false;
            if (completion != null) {
                completion.run();
            }
        };

        if (inventorySlot <= 8) {
            executeSwapAction(45, inventorySlot, finished);
        } else {
            executeSwapAction(inventorySlot, 40, finished);
        }

        return true;
    }

    public boolean queueMainHandSwap(int inventorySlot, int hotbarSlot, Runnable completion) {
        if (this.mainHandSwapPending) {
            return false;
        }

        if (inventorySlot < 0 || inventorySlot >= 36 || hotbarSlot < 0 || hotbarSlot > 8) {
            return false;
        }

        if (inventorySlot == hotbarSlot) {
            return false;
        }

        this.mainHandSwapPending = true;
        int containerSlot = inventorySlot <= 8 ? 36 + inventorySlot : inventorySlot;
        Runnable finished = () -> {
            this.mainHandSwapPending = false;
            if (completion != null) {
                completion.run();
            }
        };

        executeSwapAction(containerSlot, hotbarSlot, finished);
        return true;
    }

    private void executeSwapAction(int containerSlot, int button, Runnable onFinish) {
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null) return;

        boolean wasSprinting = player.isSprinting();
        NetworkUtils.sendInputPacket(false, false, false, false, false, false, false);
        if (wasSprinting && mc.getConnection() != null) {
               mc.getConnection().send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
        }

        mc.gameMode.handleContainerInput(player.inventoryMenu.containerId, containerSlot, button, ContainerInput.SWAP, player);

        NetworkUtils.sendSilentPacket(new ServerboundContainerClosePacket(0));
        if (wasSprinting && mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
        }

        if (onFinish != null) onFinish.run();
    }

    public boolean isEnchanted(ItemStack stack) {
        return EnchantmentHelper.hasAnyEnchantments(stack);
    }

    public boolean matchesSwapBackStack(ItemStack stack) {
        return matchesItemNameAndAttributes(stack, this.swapBackStack) && this.isEnchanted(stack) == this.isEnchanted(this.swapBackStack);
    }

    public boolean matchesMainHandSwapBackStack(ItemStack stack) {
        return matchesItemNameAndAttributes(stack, this.mainHandSwapBackStack) && this.isEnchanted(stack) == this.isEnchanted(this.mainHandSwapBackStack);
    }

    public boolean isMainHandSwapBackStackAt(int slot) {
        return slot >= 0 && slot < 36 && slot != this.mainHandHotbarSlot && this.matchesMainHandSwapBackStack(mc.player.getInventory().getItem(slot));
    }

    public int protectedTotemSlot() {
        if (!this.swappedByModule || !this.swapBackStack.is(Items.TOTEM_OF_UNDYING) || !this.isEnchanted(this.swapBackStack)) {
            return -1;
        } else {
            return this.isSwapBackStackAt(this.swapBackSlot) ? this.swapBackSlot : this.findSlot(this::matchesSwapBackStack);
        }
    }

    public boolean isSwapBackStackAt(int slot) {
        return slot >= 0 && slot < 36 && this.matchesSwapBackStack(mc.player.getInventory().getItem(slot));
    }

    private int findSlot(java.util.function.Predicate<ItemStack> predicate) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty() && predicate.test(stack)) return i;
        }
        return -1;
    }

    public static boolean matchesItemNameAndAttributes(ItemStack first, ItemStack second) {
        if (first == null || second == null || first.isEmpty() || second.isEmpty()) return false;
        if (!ItemStack.isSameItem(first, second)) return false;
        if (!first.getHoverName().equals(second.getHoverName())) return false;

        ItemAttributeModifiers firstAttributes = (ItemAttributeModifiers) first.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        ItemAttributeModifiers secondAttributes = (ItemAttributeModifiers) second.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return Objects.equals(firstAttributes, secondAttributes);
    }

    public void processPendingPackets() {
        Packet<?> packet;
        while ((packet = this.pendingPackets.poll()) != null) {
            if (packet instanceof ClientboundEntityEventPacket entityEvent && entityEvent.getEventId() == 35 && entityEvent.getEntity(mc.level) == mc.player) {
                this.addCooldown(5);
                long delayMs = (++this.groundPopCount & 1) == 0 ? 275L : 125L;
                this.groundPopReadyAtNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(delayMs);
            } else if (packet instanceof ClientboundExplodePacket explosion) {
                if (this.isDynamiteExplosion(explosion.center())) {
                    this.addCooldown(5);
                } else if (this.isAnchorExplosion(explosion.center()) && this.isNearPlayer(explosion.center(), 10.0, 10.0)) {
                    this.addCooldown(5);
                } else if (this.isCrystalExplosion(explosion.center()) && this.isNearPlayer(explosion.center(), 8.0, 4.0)) {
                    this.addCooldown(5);
                }
            }
        }
    }

    public boolean isDynamiteExplosion(Vec3 center) {
        for (Vec3 position : this.knownDangerousDynamites.values()) {
            if (position.distanceToSqr(center) <= 4.0) {
                return true;
            }
        }
        return false;
    }

    public void refreshCrystalPositions() {
        this.knownCrystals.clear();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof EndCrystal) {
                this.knownCrystals.put(entity.getId(), entity.position());
            }
        }
    }

    public void refreshAnchorPositions() {
        this.knownAnchors.clear();
        if (mc.level.dimension() == Level.NETHER) return;

        BlockPos center = mc.player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-12, -12, -12), center.offset(12, 12, 12))) {
            BlockState state = mc.level.getBlockState(pos);
            if (state.is(Blocks.RESPAWN_ANCHOR) && state.getValue(RespawnAnchorBlock.CHARGE) > 0) {
                this.knownAnchors.add(pos.immutable());
            }
        }
    }

    public void recordPlayerPosition() {
        this.positionHistory.addLast(mc.player.position());
        while (this.positionHistory.size() > 3) {
            this.positionHistory.removeFirst();
        }
    }

    public Vec3 positionTwoTicksAgo() {
        return this.positionHistory.size() < 3 ? null : this.positionHistory.peekFirst();
    }

    public boolean isCrystalExplosion(Vec3 center) {
        for (Vec3 crystalPos : this.knownCrystals.values()) {
            if (crystalPos.distanceToSqr(center) <= 4.0) {
                return true;
            }
        }
        return false;
    }

    public boolean isAnchorExplosion(Vec3 center) {
        for (BlockPos anchorPos : this.knownAnchors) {
            if (Vec3.atCenterOf(anchorPos).distanceToSqr(center) <= 1.0) {
                return true;
            }
        }
        return false;
    }

    public boolean isNearPlayer(Vec3 position, double horizontal, double vertical) {
        double x = position.x - mc.player.getX();
        double z = position.z - mc.player.getZ();
        return Math.hypot(x, z) <= horizontal && Math.abs(position.y - mc.player.getY()) <= vertical;
    }

    public boolean canOperate() {
        return mc.player != null && mc.level != null && mc.gameMode != null && mc.player.isAlive() && !mc.player.isCreative() && !mc.player.isSpectator();
    }

    public void addCooldown(int ticks) {
        if (ticks > 0) {
            this.cooldownTicks = Math.min(this.cooldownTicks + ticks, 20);
        }
    }

    public void tickCooldown() {
        if (this.cooldownTicks > 0) {
            this.cooldownTicks--;
        }
    }

    public void clearSwapState() {
        this.swappedByModule = false;
        this.swapBackStack = ItemStack.EMPTY;
        this.swapBackSlot = -1;
    }

    public void clearMainHandSwapState() {
        this.mainHandSwappedByModule = false;
        this.mainHandSwapBackStack = ItemStack.EMPTY;
        this.mainHandSwapBackSlot = -1;
        this.mainHandHotbarSlot = -1;
    }

    public void resetRuntimeState() {
        this.knownCrystals.clear();
        this.knownAnchors.clear();
        this.knownDangerousDynamites.clear();
        this.pendingPackets.clear();
        this.positionHistory.clear();
        this.clearSwapState();
        this.clearMainHandSwapState();
        this.cooldownTicks = 0;
        this.safeTicks = 0;
        this.offhandSwapPending = false;
        this.mainHandSwapPending = false;
        this.fallDangerActive = false;
        this.groundPopReadyAtNanos = 0L;
        this.groundPopCount = 0;
    }

    public static float calculateExplosionDamage(Vec3 explosionPos, LocalPlayer player, float power) {
        return calculateExplosionDamageAt(explosionPos, player, player.position(), power);
    }

    public static float calculateExplosionDamageAt(Vec3 explosionPos, LocalPlayer player, Vec3 playerPos, float power) {
        if (mc.level == null) return 0.0f;
        double radius = power * 2.0;
        double dist = playerPos.distanceTo(explosionPos);
        if (dist > radius) return 0.0f;

        double factor = (1.0 - (dist / radius));
        AABB box = player.getBoundingBox().move(playerPos.subtract(player.position()));
        double blockDensity = getExposure(explosionPos, box);
        double impact = factor * blockDensity;

        float rawDamage = (float) ((impact * impact + impact) / 2.0 * 7.0 * radius + 1.0);
        if (mc.level.getDifficulty() == Difficulty.EASY) rawDamage = rawDamage / 2.0f + 1.0f;
        else if (mc.level.getDifficulty() == Difficulty.HARD) rawDamage = rawDamage * 3.0f / 2.0f;

        return rawDamage;
    }

    private static double getExposure(Vec3 source, AABB box) {
        double d0 = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
        double d1 = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
        double d2 = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
        double d3 = (1.0 - Math.floor(1.0 / d0) * d0) / 2.0;
        double d4 = (1.0 - Math.floor(1.0 / d2) * d2) / 2.0;

        if (d0 >= 0.0 && d1 >= 0.0 && d2 >= 0.0) {
            int i = 0;
            int j = 0;

            for (double d5 = 0.0; d5 <= 1.0; d5 += d0) {
                for (double d6 = 0.0; d6 <= 1.0; d6 += d1) {
                    for (double d7 = 0.0; d7 <= 1.0; d7 += d2) {
                        double d8 = Mth.lerp(d5, box.minX, box.maxX);
                        double d9 = Mth.lerp(d6, box.minY, box.maxY);
                        double d10 = Mth.lerp(d7, box.minZ, box.maxZ);
                        Vec3 target = new Vec3(d8 + d3, d9, d10 + d4);

                        if (mc.level.clip(new ClipContext(target, source, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS) {
                            i++;
                        }
                        j++;
                    }
                }
            }
            return (double) i / (double) j;
        }
        return 0.0;
    }
}