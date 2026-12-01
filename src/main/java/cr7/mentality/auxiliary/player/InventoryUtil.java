package cr7.mentality.auxiliary.player;

import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.client.persiki.Notify;
import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.InventoryProvider;
import cr7.mentality.kitty.display.hud.impl.NotificationHud;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.List;
import java.util.function.Predicate;

public final class InventoryUtil implements InventoryProvider {

    public static final int CHESTPLATE_CONTAINER_SLOT = 6;
    public static final int OFFHAND_CONTAINER_SLOT = 45;
    public static final int BUFFER_HOTBAR_SLOT = 8;
    public static final int HOTBAR_SIZE = 9;
    private static final int INVENTORY_SLOTS_START = 9;

    public static NonNullList<ItemStack> savedItems = NonNullList.withSize(36, ItemStack.EMPTY);
    public static float desyncCounter = 0.0F;

    private static final InventoryUtil CONTEXT = new InventoryUtil();

    private InventoryUtil() {}

    public static void legitThrow(Item item) {
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null || SwapManager.INSTANCE.waitSwapping) return;

        int invSlot = find(item, 9, 36);
        int hotbarSlot = find(item, 0, 9);

        if (player.getMainHandItem().getItem() == item) {
            useDirect(InteractionHand.MAIN_HAND);
            return;
        }
        if (player.getOffhandItem().getItem() == item) {
            useDirect(InteractionHand.OFF_HAND);
            return;
        }

        if (hotbarSlot == -1 && invSlot == -1) return;

        SwapManager.INSTANCE.executeSafe(() -> {
            if (hotbarSlot != -1) {
                mc.gameMode.handleContainerInput(0, OFFHAND_CONTAINER_SLOT, hotbarSlot, ContainerInput.SWAP, player);

                saveInventorySnapshot(player);
                applyMicroRotation(player);

                useDirect(InteractionHand.OFF_HAND);

                mc.gameMode.handleContainerInput(0, OFFHAND_CONTAINER_SLOT, hotbarSlot, ContainerInput.SWAP, player);
                NetworkUtils.sendSilentPacket(new ServerboundContainerClosePacket(0));
            } else {
                mc.gameMode.handleContainerInput(0, invSlot, BUFFER_HOTBAR_SLOT, ContainerInput.SWAP, player);
                mc.gameMode.handleContainerInput(0, OFFHAND_CONTAINER_SLOT, BUFFER_HOTBAR_SLOT, ContainerInput.SWAP, player);

                saveInventorySnapshot(player);
                applyMicroRotation(player);

                useDirect(InteractionHand.OFF_HAND);

                mc.gameMode.handleContainerInput(0, OFFHAND_CONTAINER_SLOT, BUFFER_HOTBAR_SLOT, ContainerInput.SWAP, player);
                mc.gameMode.handleContainerInput(0, invSlot, BUFFER_HOTBAR_SLOT, ContainerInput.SWAP, player);
                NetworkUtils.sendSilentPacket(new ServerboundContainerClosePacket(0));
            }
        });
    }



    public static void basicThrow(Item item) {
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null) return;

        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).getItem() == item) {
                mc.gameMode.useItem(player, hand);
                return;
            }
        }

        int hbSlot = find(item, 0, 9);
        int invSlot = find(item, 9, 36);

        if (hbSlot != -1) {
            int prevSlot = player.getInventory().getSelectedSlot();
            NetworkUtils.sendSilentPacket(new ServerboundSetCarriedItemPacket(hbSlot));
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            NetworkUtils.sendSilentPacket(new ServerboundSetCarriedItemPacket(prevSlot));
        } else if (invSlot != -1) {
            int prevSlot = player.getInventory().getSelectedSlot();
            int swappedTo = prevSlot == 8 ? prevSlot - 1 : prevSlot + 1;

            NetworkUtils.sendSilentPacket(new ServerboundSetCarriedItemPacket(swappedTo));
            SwapManager.INSTANCE.grimSwap(0, invSlot, swappedTo, ContainerInput.SWAP, null);
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            NetworkUtils.sendSilentPacket(new ServerboundSetCarriedItemPacket(prevSlot));

            TaskUtil.addTask(1, () -> SwapManager.INSTANCE.grimSwap(0, invSlot, swappedTo, ContainerInput.SWAP, null));
        }
    }

    public static boolean swapArmor(boolean toElytra) {
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null || SwapManager.INSTANCE.waitSwapping) return false;

        int slot = toElytra ? findBestElytraSlot(player) : findBestChestplateSlot(player);
        ItemStack stack = player.getItemBySlot(EquipmentSlot.CHEST);
        Item equipped = stack.getItem();

        if (slot == -1) return false;
        if (!toElytra && isChestplate(equipped)) return false;
        if (toElytra && equipped == Items.ELYTRA) return false;

        boolean isHotbar = slot >= 36 && slot <= 44;

        SwapManager.INSTANCE.executeSafe(() -> {
            if (isHotbar) {
                mc.gameMode.handleContainerInput(0, CHESTPLATE_CONTAINER_SLOT, slot - 36, ContainerInput.SWAP, player);
            } else {
                mc.gameMode.handleContainerInput(0, slot, BUFFER_HOTBAR_SLOT, ContainerInput.SWAP, player);
                mc.gameMode.handleContainerInput(0, CHESTPLATE_CONTAINER_SLOT, BUFFER_HOTBAR_SLOT, ContainerInput.SWAP, player);
                mc.gameMode.handleContainerInput(0, slot, BUFFER_HOTBAR_SLOT, ContainerInput.SWAP, player);
            }
            NetworkUtils.sendSilentPacket(new ServerboundContainerClosePacket(0));

            if (NotificationHud.isNotifyElytraSwapEnabled()) {
                Notify.info("ElytraSwap", toElytra ? "Свапнул на Элитру" : "Свапнул на Нагрудник");
            }
        });

        return true;
    }

    public static void saveInventorySnapshot(LocalPlayer player) {
        savedItems = NonNullList.withSize(36, ItemStack.EMPTY);
        for (int i = 0; i < 36; i++) {
            savedItems.set(i, player.getInventory().getItem(i).copy());
        }

        SlotAccess slotIn = player.getInventory().getSlot(40);
        if (slotIn != null && slotIn.get().is(Items.FIREWORK_ROCKET)) {
            slotIn.get().setCount(slotIn.get().getCount() - 1);
        }
        desyncCounter = 0.0F;
    }

    private static void applyMicroRotation(LocalPlayer player) {
        player.setYRot(player.getYRot() + 1.0E-4F);
    }

    public static void useItemSwing(InteractionHand hand) {
        LocalPlayer player = mc.player;
        if (player != null && mc.gameMode != null && mc.gameMode.useItem(player, hand) instanceof InteractionResult.Success success) {
            if (success.swingSource() == InteractionResult.SwingSource.CLIENT) {
                player.swing(hand);
            }
            mc.gameRenderer.itemInHandRenderer.itemUsed(hand);
        }
    }

    public static boolean hasItems(LocalPlayer player,ItemStack items) {
        if (player.getMainHandItem().is(items.getItem()) || player.getOffhandItem().is(items.getItem())) {
            return true;
        }
        return find(items.getItem()) != -1;
    }
    public static int find(Item item) {
        return find(item, 0, 36);
    }

    public static int find(Item item, int start, int end) {
        LocalPlayer player = mc.player;
        if (player == null) return -1;
        for (int i = start; i < end; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.getItem().equals(item)) {
                return i;
            }
        }
        return -1;
    }

    public static int find(List<Item> items, int start, int end) {
        LocalPlayer player = mc.player;
        if (player == null) return -1;
        for (int i = start; i < end; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && items.contains(stack.getItem())) {
                return i;
            }
        }
        return -1;
    }

    public static int find(Predicate<ItemStack> predicate, int start, int end) {
        LocalPlayer player = mc.player;
        if (player == null) return -1;
        for (int i = start; i < end; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && predicate.test(stack)) {
                return i;
            }
        }
        return -1;
    }

    public static int findPlayerMenuSlot(LocalPlayer player, Predicate<ItemStack> predicate) {
        for (int slot = InventoryMenu.USE_ROW_SLOT_START; slot < InventoryMenu.USE_ROW_SLOT_END; slot++) {
            if (predicate.test(player.inventoryMenu.getSlot(slot).getItem())) return slot;
        }
        for (int slot = INVENTORY_SLOTS_START; slot < InventoryMenu.USE_ROW_SLOT_START; slot++) {
            if (predicate.test(player.inventoryMenu.getSlot(slot).getItem())) return slot;
        }
        return -1;
    }

    public static int findInventorySlot(LocalPlayer player, Predicate<ItemStack> predicate) {
        for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.USE_ROW_SLOT_START; slot++) {
            if (predicate.test(player.inventoryMenu.getSlot(slot).getItem())) return slot;
        }
        return -1;
    }

    public static int findHotbarSlot(LocalPlayer player, Predicate<ItemStack> predicate) {
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && predicate.test(stack)) {
                return i;
            }
        }
        return -1;
    }

    public static void useDirect(LocalPlayer player) {
        if (mc.gameMode != null) {
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        }
    }

    public static void useDirect(LocalPlayer player, InteractionHand hand) {
        if (mc.gameMode != null) {
            mc.gameMode.useItem(player, hand);
        }
    }

    public static void useDirect(InteractionHand hand) {
        LocalPlayer player = mc.player;
        if (player != null && mc.gameMode != null && mc.gameMode.useItem(player, hand) instanceof InteractionResult.Success success) {
            if (success.swingSource() == InteractionResult.SwingSource.CLIENT) {
                // player.swing(hand);
            }
            mc.gameRenderer.itemInHandRenderer.itemUsed(hand);
        }
    }

    public static boolean swapsinHotbars(int slotId, int hotbarSlot) {
        if (hotbarSlot < 0 || hotbarSlot > 8) return false;
        return clicksToSlot(slotId, hotbarSlot, ContainerInput.SWAP);
    }

    public static AbstractContainerMenu getTagetMenu() {
        return CONTEXT.menu();
    }

    public static boolean clicksToSlot(int slotId, int button, ContainerInput input) {
        AbstractContainerMenu menu = getTagetMenu();
        return menu != null && clickMenu(menu, slotId, button, input);
    }

    private static boolean clickMenu(AbstractContainerMenu menu, int slotId, int button, ContainerInput input) {
        MultiPlayerGameMode gameMode = CONTEXT.gameMode();
        LocalPlayer player = CONTEXT.player();
        if (gameMode == null || player == null) return false;
        gameMode.handleContainerInput(menu.containerId, slotId, button, input, player);
        return true;
    }

    public static void switchToHotbarAndUse(LocalPlayer player, int hotbarSlot) {
        int previousSlot = player.getInventory().getSelectedSlot();
        if (previousSlot != hotbarSlot && mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(hotbarSlot));
        }
        player.getInventory().setSelectedSlot(hotbarSlot);

        applyMicroRotation(player);
        useDirect(player);

        if (previousSlot != hotbarSlot && mc.getConnection() != null) {
            player.getInventory().setSelectedSlot(previousSlot);
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(previousSlot));
        }
    }

    public static int findBestElytraSlot(LocalPlayer player) {
        int bestSlot = -1;
        double bestScore = -1.0;
        try {
            Registry<Enchantment> registry = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            Holder<Enchantment> unbreaking = registry.getOrThrow(Enchantments.UNBREAKING);
            Holder<Enchantment> mending = registry.getOrThrow(Enchantments.MENDING);

            for (int slot = 9; slot < 45; slot++) {
                ItemStack stack = player.inventoryMenu.getSlot(slot).getItem();
                if (stack.is(Items.ELYTRA)) {
                    int unb = EnchantmentHelper.getItemEnchantmentLevel(unbreaking, stack);
                    int mend = EnchantmentHelper.getItemEnchantmentLevel(mending, stack);
                    int maxDur = stack.getMaxDamage();
                    int remaining = maxDur - stack.getDamageValue();
                    double effectiveDurability = remaining * (1.0 + unb);
                    double score = (effectiveDurability + (mend > 0 ? 500.0 : 0.0)) * 10000.0;
                    if (score > bestScore) {
                        bestScore = score;
                        bestSlot = slot;
                    }
                }
            }
        } catch (Exception e) {
            for (int slot = 9; slot < 45; slot++) {
                if (player.inventoryMenu.getSlot(slot).getItem().is(Items.ELYTRA)) return slot;
            }
        }
        return bestSlot;
    }

    public static int findBestChestplateSlot(LocalPlayer player) {
        int bestSlot = -1;
        double bestScore = -1.0;
        try {
            Registry<Enchantment> registry = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            Holder<Enchantment> protection = registry.getOrThrow(Enchantments.PROTECTION);
            Holder<Enchantment> unbreaking = registry.getOrThrow(Enchantments.UNBREAKING);
            Holder<Enchantment> mending = registry.getOrThrow(Enchantments.MENDING);

            for (int slot = 9; slot < 45; slot++) {
                ItemStack stack = player.inventoryMenu.getSlot(slot).getItem();
                if (isChestplate(stack.getItem())) {
                    int prot = EnchantmentHelper.getItemEnchantmentLevel(protection, stack);
                    int unb = EnchantmentHelper.getItemEnchantmentLevel(unbreaking, stack);
                    int mend = EnchantmentHelper.getItemEnchantmentLevel(mending, stack);
                    int priority = getChestplatePriority(stack.getItem());

                    int maxDur = stack.getMaxDamage();
                    int remaining = maxDur - stack.getDamageValue();
                    double effectiveDurability = remaining * (1.0 + unb);

                    double score = priority * 1.0E8 + (effectiveDurability + (mend > 0 ? 500.0 : 0.0)) * 10000.0 + prot * 100000.0;
                    if (score > bestScore) {
                        bestScore = score;
                        bestSlot = slot;
                    }
                }
            }
        } catch (Exception e) {
            for (int slot = 9; slot < 45; slot++) {
                if (isChestplate(player.inventoryMenu.getSlot(slot).getItem().getItem())) return slot;
            }
        }
        return bestSlot;
    }

    public static boolean isChestplate(Item item) {
        return item == Items.NETHERITE_CHESTPLATE
                || item == Items.DIAMOND_CHESTPLATE
                || item == Items.IRON_CHESTPLATE
                || item == Items.GOLDEN_CHESTPLATE
                || item == Items.CHAINMAIL_CHESTPLATE
                || item == Items.LEATHER_CHESTPLATE;
    }

    public static int getChestplatePriority(Item item) {
        if (item == Items.NETHERITE_CHESTPLATE) return 6;
        if (item == Items.DIAMOND_CHESTPLATE) return 5;
        if (item == Items.IRON_CHESTPLATE) return 4;
        if (item == Items.CHAINMAIL_CHESTPLATE) return 3;
        if (item == Items.GOLDEN_CHESTPLATE) return 2;
        if (item == Items.LEATHER_CHESTPLATE) return 1;
        return 0;
    }
}