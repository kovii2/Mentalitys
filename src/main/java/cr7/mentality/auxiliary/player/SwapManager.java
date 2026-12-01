package cr7.mentality.auxiliary.player;

import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.ClickEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.enjoy.event.list.SprintEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.inventory.ContainerInput;

import static cr7.mentality.IMinecraft.mc;

public final class SwapManager {

    public static final SwapManager INSTANCE = new SwapManager();
    private String currentMode = "Grim";

    public boolean waitSwapping = false;
    public int sprintingTicks = 0;
    public boolean skipCarriedPacket = false;
    public int selectSlot = -1;

    static {
        EventManager.register(INSTANCE);
    }

    private SwapManager() {}

    public void setMode(String mode) {
        this.currentMode = mode;
    }

    public String getMode() {
        return this.currentMode;
    }

    public boolean isGroundMode() {
        return "Ground".equalsIgnoreCase(this.currentMode);
    }

    public void reset() {
        this.waitSwapping = false;
        this.sprintingTicks = 0;
        this.skipCarriedPacket = false;
        this.selectSlot = -1;
        MoveBlockUtility.unblock(this);
    }

    public void executeSafe(Runnable clickAction) {
        if (isGroundMode()) {
            executeGroundSafe(clickAction);
        } else {
            executeGrimSafe(clickAction);
        }
    }


    public void executeGroundSafe(Runnable clickAction) {
        LocalPlayer player = mc.player;
        if (player == null) return;

        boolean isMoving = isPlayerMoving(player);
        boolean isSprinting = player.isSprinting();

        this.waitSwapping = true;

        if (isSprinting || isMoving) {
            MoveBlockUtility.freeze(this, 3);
            MoveBlockUtility.blockSprint(this, 4);
            this.sprintingTicks = 3;

            TaskUtil.addTask(2, () -> {
                try {
                    ClickEvent.skip = true;
                    clickAction.run();
                } finally {
                    ClickEvent.skip = false;
                    MoveBlockUtility.unblock(this);
                    this.waitSwapping = false;
                }
            });
        } else {
            try {
                ClickEvent.skip = true;
                clickAction.run();
            } finally {
                ClickEvent.skip = false;
                this.waitSwapping = false;
            }
        }
    }


    public void swap(int containerId, int slot, int button, ContainerInput input) {
        swap(containerId, slot, button, input, false, null);
    }

    public void swap(int containerId, int slot, int button, ContainerInput input, Runnable callback) {
        swap(containerId, slot, button, input, false, callback);
    }

    public void swap(int containerId, int slot, int button, ContainerInput input, boolean ignoreClose, Runnable callback) {
        if (isGroundMode()) {
            groundSwap(containerId, slot, button, input, ignoreClose, callback);
        } else {
            grimSwap(containerId, slot, button, input, callback);
        }
    }

    public void executeGrimSafe(Runnable clickAction) {
        LocalPlayer player = mc.player;
        if (player == null) return;

        boolean isMoving = isPlayerMoving(player);
        boolean isSprinting = player.isSprinting();

        this.waitSwapping = true;

        if (isSprinting || isMoving) {
        //    if (isSprinting && mc.getConnection() != null) {
         //       mc.getConnection().send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
          // }

            MoveBlockUtility.freeze(this, 3);
            MoveBlockUtility.blockSprint(this, 4);
            this.sprintingTicks = 3;

            TaskUtil.addTask(2, () -> {
                try {
                    ClickEvent.skip = true;
                    clickAction.run();
                } finally {
                    ClickEvent.skip = false;
                    MoveBlockUtility.unblock(this);
                    this.waitSwapping = false;
                }
            });
        } else {
            try {
                ClickEvent.skip = true;
                clickAction.run();
            } finally {
                ClickEvent.skip = false;
                this.waitSwapping = false;
            }
        }
    }

    public void grimSwap(int containerId, int slot, int button, ContainerInput input, Runnable callback) {
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null) return;

        if (!player.isSprinting() && !isPlayerMoving(player)) {
            ClickEvent.skip = true;
            mc.gameMode.handleContainerInput(containerId, slot, button, input, player);
            ClickEvent.skip = false;

            if (isCursorAndCraftEmpty()) {
                NetworkUtils.sendSilentPacket(new ServerboundContainerClosePacket(0));
            }
            if (callback != null) callback.run();
        } else {
           // if (player.isSprinting() && mc.getConnection() != null) {
       //         mc.getConnection().send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
           // }

            MoveBlockUtility.freeze(this, 3);
            MoveBlockUtility.blockSprint(this, 4);
            this.sprintingTicks = 3;

            TaskUtil.addTask(2, () -> {
                if (mc.player == null || mc.gameMode == null) return;
                try {
                    ClickEvent.skip = true;
                    mc.gameMode.handleContainerInput(containerId, slot, button, input, mc.player);
                    if (isCursorAndCraftEmpty()) {
                        NetworkUtils.sendSilentPacket(new ServerboundContainerClosePacket(0));
                    }
                } finally {
                    ClickEvent.skip = false;
                    MoveBlockUtility.unblock(this);
                }
                if (callback != null) callback.run();
            });
        }
    }

    public void groundSwap(int containerId, int slot, int button, ContainerInput input, boolean ignoreClose, Runnable callback) {
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null) return;

        if (!player.isSprinting() && !isPlayerMoving(player)) {
            ClickEvent.skip = true;
            mc.gameMode.handleContainerInput(containerId, slot, button, input, player);
            ClickEvent.skip = false;

            if (!ignoreClose && isCursorAndCraftEmpty()) {
                NetworkUtils.sendSilentPacket(new ServerboundContainerClosePacket(0));
            }
            if (callback != null) callback.run();
        } else {
            MoveBlockUtility.freeze(this, 2);
            MoveBlockUtility.blockSprint(this, 3);
            this.sprintingTicks = 2;

            TaskUtil.addTask(2, () -> {
                if (mc.player == null || mc.gameMode == null) return;
                try {
                    ClickEvent.skip = true;
                    mc.gameMode.handleContainerInput(containerId, slot, button, input, mc.player);
                    if (!ignoreClose && isCursorAndCraftEmpty()) {
                        NetworkUtils.sendSilentPacket(new ServerboundContainerClosePacket(0));
                    }
                } finally {
                    ClickEvent.skip = false;
                    MoveBlockUtility.unblock(this);
                }
                if (callback != null) callback.run();
            });
        }
    }

    public void silentBack(int slot) {
        if (mc.player == null) return;
        this.skipCarriedPacket = true;
        mc.player.getInventory().setSelectedSlot(slot);
        this.selectSlot = slot;
    }


    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE || mc.player == null) return;

        if (this.sprintingTicks > 0) {
            this.sprintingTicks--;
        }

        if (this.selectSlot != -1) {
            NetworkUtils.sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot()));
            this.selectSlot = -1;
        }
    }

    @EventTarget
    public void onSprint(SprintEvent event) {
        if (this.sprintingTicks > 0 || this.waitSwapping || MoveBlockUtility.isSprintBlocked()) {
            event.setSprinting(false);
        }
    }

    @EventTarget
    public void onPlayerInput(PlayerInputEvent event) {
        if (this.sprintingTicks > 0 || this.waitSwapping || MoveBlockUtility.isSprintBlocked()) {
            event.setSprint(false);
        }
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (event.getPacket() instanceof ServerboundSetCarriedItemPacket) {
            if (this.skipCarriedPacket) {
                event.cancel();
                this.skipCarriedPacket = false;
            }
        }
    }

    private boolean isPlayerMoving(LocalPlayer player) {
        return player.input != null && (
                player.input.keyPresses.forward() ||
                        player.input.keyPresses.backward() ||
                        player.input.keyPresses.left() ||
                        player.input.keyPresses.right()
        );
    }

    private boolean isCursorAndCraftEmpty() {
        LocalPlayer player = mc.player;
        if (player == null) return false;
        return player.inventoryMenu.getCarried().isEmpty()
                && player.containerMenu.getSlot(1).getItem().isEmpty()
                && player.containerMenu.getSlot(2).getItem().isEmpty()
                && player.containerMenu.getSlot(3).getItem().isEmpty()
                && player.containerMenu.getSlot(4).getItem().isEmpty();
    }
}