package cr7.mentality.auxiliary.player;

import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.list.ClickEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.inventory.ContainerInput;

import static cr7.mentality.IMinecraft.mc;

public class InventorySwaps {
    private static final int CHESTPLATE_SLOT = 6;

    public static void grimSafeSwap(LocalPlayer player, Runnable action) {
        if (player == null || mc.gameMode == null || mc.getConnection() == null) return;

        boolean wasSprinting = player.isSprinting();
        NetworkUtils.sendInputPacket(false, false, false, false, false, false, false);

        if (wasSprinting) {
            mc.getConnection().send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
        }

        try {
            ClickEvent.skip = true;
            action.run();
        } finally {
            ClickEvent.skip = false;
        }

        NetworkUtils.sendSilentPacket(new ServerboundContainerClosePacket(0));
        if (player.input != null) {
            NetworkUtils.sendPacket(new ServerboundPlayerInputPacket(player.input.keyPresses));
        }

        if (wasSprinting) {
            mc.getConnection().send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
        }
    }

    public static void grimSwapsArmor(LocalPlayer player, int targetSlot) {
        grimSafeSwap(player, () -> executeContainerSwap(player, targetSlot, CHESTPLATE_SLOT));
    }

    public static void grimSwapsOffHand(LocalPlayer player, int slot) {
        int syncId = player.inventoryMenu.containerId;
        grimSafeSwap(player, () -> mc.gameMode.handleContainerInput(syncId, slot, 40, ContainerInput.SWAP, player));
    }

    public static void grimSwapToHotbar(LocalPlayer player, int invSlot, int hotbarSlot) {
        int containerId = player.inventoryMenu.containerId;
        grimSafeSwap(player, () -> mc.gameMode.handleContainerInput(containerId, invSlot, hotbarSlot, ContainerInput.SWAP, player));
    }

    public static void performHotbarFSwap(LocalPlayer player, int hotbarSlot) {
        if (mc.getConnection() == null) return;
        int prevSlot = player.getInventory().getSelectedSlot();
        if (prevSlot != hotbarSlot) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(hotbarSlot));
        }

        mc.getConnection().send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));

        if (prevSlot != hotbarSlot) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(prevSlot));
        }
    }

    public static void executeContainerSwap(LocalPlayer player, int fromSlot, int slots) {
        int containerId = player.inventoryMenu.containerId;
        mc.gameMode.handleContainerInput(containerId, fromSlot, 0, ContainerInput.SWAP, player);
        mc.gameMode.handleContainerInput(containerId, slots, 0, ContainerInput.SWAP, player);
        mc.gameMode.handleContainerInput(containerId, fromSlot, 0, ContainerInput.SWAP, player);
    }
}