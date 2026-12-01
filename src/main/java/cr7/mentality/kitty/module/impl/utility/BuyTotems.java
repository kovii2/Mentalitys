package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import cr7.mentality.auxiliary.client.persiki.AHUtils;
import cr7.mentality.auxiliary.player.InventoryUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LookEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.TextSetting;

import java.util.concurrent.ThreadLocalRandom;

public class BuyTotems extends Module {
    public static BuyTotems INSTANCE;

    public final TextSetting maxBuyPrice = text("Макс. цена покупки", "45000");
    public final CheckBox autoRefresh = checkbox("Авто-обновление", true);
    public final SliderSetting refreshDelay = slider("Задержка обновы ", 600, 100, 3000, 50).visible(autoRefresh::get);
    public final SliderSetting refreshRandom = slider("Рандомизация", 150, 0, 1000, 10).visible(autoRefresh::get);
    public final CheckBox autoSell = checkbox("Авто-продажа", true);
    public final SliderSetting undercutPrice = slider("Снижать цену на", 1, 0, 500, 1).visible(autoSell::get);
    public final SliderSetting sellDelay = slider("Задержка продажи", 800, 200, 5000, 50).visible(autoSell::get);
    public final CheckBox reopenAfterSell = checkbox("Переоткрывать аукцион", true);
    public final CheckBox bypassHv = checkbox("Тест Хв", true).visible(reopenAfterSell::get);
    public final SliderSetting bypassChance = slider("Шанс Тест", 20, 5, 100, 5).visible(() -> reopenAfterSell.get() && bypassHv.get());

    public enum Action {
        SEARCH_AND_BUY,
        CONFIRM_PURCHASE,
        WAIT_ITEM_IN_INV,
        PREPARE_SELL,
        SEEK_MIN_PRICE,
        VERIFY_SELL,
        CLEAR_LIMIT_OPEN,
        CLEAR_LIMIT_CLICK_CHEST,
        CLEAR_LIMIT_WITHDRAW_SLOTS,
        BYPASS_LOOK,
        REOPEN_AUCTION
    }

    private Action currentAction = Action.SEARCH_AND_BUY;
    private long actionStartTime = 0;
    private long actionTimeout = 0;
    private long lastRefreshTime = 0;
    private long currentRefreshDelay = 0;
    private long lastClickTime = 0;
    private long lastActionStepTime = 0;
    private long bypassEndTime = 0;
    private long lastLookShiftTime = 0;
    private double currentDeltaX = 0;
    private double currentDeltaY = 0;

    public BuyTotems() {
        super("BuyTotems", "Авто-покупка тотемов и перепродажа на аукционе", Category.UTILITY);
        sub("Misc");
        INSTANCE = this;
        recalculateRefreshDelay();
    }

    @Override
    public void onEnable() {
        super.onEnable();
        ChatUtil.info("напиши /ah search Тотем бессмертия а то да");
        setAction(Action.SEARCH_AND_BUY, 0);
        lastRefreshTime = System.currentTimeMillis();
        lastClickTime = 0;
        recalculateRefreshDelay();
    }

    private void setAction(Action newAction, long timeoutMs) {
        this.currentAction = newAction;
        this.actionStartTime = System.currentTimeMillis();
        this.actionTimeout = timeoutMs > 0 ? (this.actionStartTime + timeoutMs) : Long.MAX_VALUE;
        this.lastActionStepTime = this.actionStartTime;
    }

    @EventTarget
    public void onLook(LookEvent event) {
        if (currentAction == Action.BYPASS_LOOK && isGuiClosed()) {
            event.setCursorDeltaX(currentDeltaX);
            event.setCursorDeltaY(currentDeltaY);
        }
    }

    @EventTarget
    public void onPlayerTick(PlayerTickEvent event) {
        if (!event.isPre()) return;
        if (mc.player == null || mc.getConnection() == null) return;

        long now = System.currentTimeMillis();

        if (actionTimeout != Long.MAX_VALUE && now > actionTimeout) {
            handleActionTimeout(now);
            return;
        }

        switch (currentAction) {
            case SEARCH_AND_BUY:
                handleActionSearchAndBuy(now);
                break;
            case CONFIRM_PURCHASE:
                handleActionConfirmPurchase(now);
                break;
            case WAIT_ITEM_IN_INV:
                handleActionWaitItemInInv(now);
                break;
            case PREPARE_SELL:
                handleActionPrepareSell(now);
                break;
            case SEEK_MIN_PRICE:
                handleActionSeekMinPrice(now);
                break;
            case VERIFY_SELL:
                handleActionVerifySell(now);
                break;
            case CLEAR_LIMIT_OPEN:
                handleActionClearLimitOpen(now);
                break;
            case CLEAR_LIMIT_CLICK_CHEST:
                handleActionClearLimitClickChest(now);
                break;
            case CLEAR_LIMIT_WITHDRAW_SLOTS:
                handleActionClearLimitWithdrawSlots(now);
                break;
            case BYPASS_LOOK:
                handleActionBypassLook(now);
                break;
            case REOPEN_AUCTION:
                handleActionReopenAuction();
                break;
        }
    }

    private void handleActionSearchAndBuy(long now) {
        if (autoSell.get() && hasTotemInInventory()) {
            setAction(Action.PREPARE_SELL, 3000);
            return;
        }

        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu == null || menu.slots.size() < 54) return;

        long maxPrice = parseLongSafe(maxBuyPrice.get());
        if (maxPrice > 0) {
            int limit = Math.min(45, menu.slots.size());
            for (int i = 0; i < limit; i++) {
                Slot slot = menu.getSlot(i);
                ItemStack stack = slot.getItem();

                if (stack.is(Items.TOTEM_OF_UNDYING)) {
                    long price = extractPrice(stack);
                    if (price > 0 && price <= maxPrice) {
                        clickSlot(menu, slot.index);
                        lastClickTime = now;
                        setAction(Action.CONFIRM_PURCHASE, 2500);
                        return;
                    }
                }
            }
        }

        if (autoRefresh.get() && now - lastRefreshTime >= currentRefreshDelay) {
            int emeraldSlot = findRefreshEmeraldSlot(menu);
            if (emeraldSlot != -1) {
                clickSlot(menu, emeraldSlot);
                lastRefreshTime = now;
                recalculateRefreshDelay();
            }
        }
    }


    private void handleActionConfirmPurchase(long now) {
        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu == null) return;

        for (int i = 0; i < menu.slots.size(); i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.isEmpty()) continue;

            String name = AHHelper.stripFormatting(stack.getHoverName().getString()).toLowerCase().trim();
            if ((name.contains("купить") || name.contains("подтвердить")) && !name.contains("страниц")) {
                if (now - lastClickTime >= 200) {
                    clickSlot(menu, i);
                    lastClickTime = now;
                    setAction(Action.WAIT_ITEM_IN_INV, 1500);
                }
                return;
            }
        }
    }


    private void handleActionWaitItemInInv(long now) {
        if (hasTotemInInventory()) {
            if (autoSell.get()) {
                setAction(Action.PREPARE_SELL, 3500);
            } else {
                setAction(Action.SEARCH_AND_BUY, 0);
            }
        }
    }


    private void handleActionPrepareSell(long now) {
        if (now - lastActionStepTime < sellDelay.getValue().longValue()) return;

        if (prepareTotemInMainHand()) {
            forceCloseMenu();
            mc.getConnection().sendCommand("ah search Тотем бессмертия");
            setAction(Action.SEEK_MIN_PRICE, 4000);
        }
    }


    private void handleActionSeekMinPrice(long now) {
        if (now - actionStartTime < 350) return;

        AbstractContainerMenu menu = mc.player.containerMenu;
        Component title = getCurrentTitle();

        if (menu != null && AHUtils.isAuction(menu, title)) {
            double minUnitPrice = Double.MAX_VALUE;
            boolean found = false;

            for (int i = 0; i < 45 && i < menu.slots.size(); i++) {
                ItemStack stack = menu.getSlot(i).getItem();
                if (stack.isEmpty() || !stack.is(Items.TOTEM_OF_UNDYING)) continue;

                if (AHHelper.INSTANCE != null && AHHelper.INSTANCE.shouldIgnore(stack)) continue;

                long price = extractPrice(stack);
                if (price == Long.MAX_VALUE || price <= 0) continue;

                int count = Math.max(1, stack.getCount());
                double unitPrice = (double) price / count;

                if (unitPrice < minUnitPrice) {
                    minUnitPrice = unitPrice;
                    found = true;
                }
            }

            if (found) {
                long finalPrice = (long) Math.floor(minUnitPrice) - undercutPrice.getValue().longValue();
                if (finalPrice < 1) finalPrice = 1;

                forceCloseMenu();
                mc.getConnection().sendCommand("ah sell " + finalPrice);
                setAction(Action.VERIFY_SELL, 2500);
            }
        }
    }


    private void handleActionVerifySell(long now) {
        if (mc.player != null && !mc.player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) {
            finishSaleFlow(now);
        }
    }


    private void handleActionClearLimitOpen(long now) {
        forceCloseMenu();
        mc.getConnection().sendCommand("ah");
        setAction(Action.CLEAR_LIMIT_CLICK_CHEST, 4000);
    }

    private void handleActionClearLimitClickChest(long now) {
        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu != null && AHUtils.isAuction(menu, getCurrentTitle())) {
            int chestSlot = findEnderChestSlot(menu);
            if (chestSlot != -1) {
                clickSlot(menu, chestSlot);
                setAction(Action.CLEAR_LIMIT_WITHDRAW_SLOTS, 6000);
            }
        }
    }

    private void handleActionClearLimitWithdrawSlots(long now) {
        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu == null) return;
        if (now - lastClickTime < 220) return;

        boolean hasItems = false;
        for (int i = 0; i < 18 && i < menu.slots.size(); i++) {
            Slot slot = menu.getSlot(i);
            if (!slot.getItem().isEmpty()) {
                hasItems = true;
                clickSlot(menu, i);
                lastClickTime = now;
                return;
            }
        }

        if (!hasItems) {
            forceCloseMenu();
            setAction(Action.PREPARE_SELL, 3000);
        }
    }


    private void handleActionBypassLook(long now) {
        if (!isGuiClosed()) {
            forceCloseMenu();
            return;
        }

        if (now >= bypassEndTime) {
            currentDeltaX = 0;
            currentDeltaY = 0;
            if (reopenAfterSell.get()) {
                setAction(Action.REOPEN_AUCTION, 1000);
            } else {
                setAction(Action.SEARCH_AND_BUY, 0);
            }
        } else {
            if (now - lastLookShiftTime > ThreadLocalRandom.current().nextLong(600, 1400)) {
                currentDeltaX = ThreadLocalRandom.current().nextDouble(-4.5, 4.5);
                currentDeltaY = ThreadLocalRandom.current().nextDouble(-2.0, 2.0);
                lastLookShiftTime = now;
            }

            float currentYaw = mc.player.getYRot();
            float currentPitch = mc.player.getXRot();
            mc.player.setYRot(currentYaw + (float) currentDeltaX * 0.35f);
            float newPitch = Math.max(-75f, Math.min(75f, currentPitch + (float) currentDeltaY * 0.25f));
            mc.player.setXRot(newPitch);
        }
    }


    private void handleActionReopenAuction() {
       mc.getConnection().sendCommand("ah search Тотем бессмертия");
        setAction(Action.SEARCH_AND_BUY, 0);
    }


    private void handleActionTimeout(long now) {
        switch (currentAction) {
            case VERIFY_SELL:
                triggerLimitClear();
                break;
            case CONFIRM_PURCHASE:
            case WAIT_ITEM_IN_INV:
            case SEEK_MIN_PRICE:
            default:
                setAction(Action.SEARCH_AND_BUY, 0);
                break;
        }
    }

    private void finishSaleFlow(long now) {
        if (reopenAfterSell.get()) {
            boolean rollBypass = bypassHv.get() && (ThreadLocalRandom.current().nextInt(100) < bypassChance.getValue().intValue());
            if (rollBypass) {
                forceCloseMenu();
                bypassEndTime = now + ThreadLocalRandom.current().nextLong(5000, 15001);
                lastLookShiftTime = now;
                setAction(Action.BYPASS_LOOK, 16000);
            } else {
                setAction(Action.REOPEN_AUCTION, 1000);
            }
        } else {
            setAction(Action.SEARCH_AND_BUY, 0);
        }
    }

    public void triggerLimitClear() {
        forceCloseMenu();
        setAction(Action.CLEAR_LIMIT_OPEN, 4000);
    }

    public void handleChatMessage(String text) {
        if (!isEnabled() || text == null) return;
        String lower = text.toLowerCase();
        if (lower.contains("не можете больше выставлять") || lower.contains("лимит")) {
            triggerLimitClear();
        } else if (lower.contains("успешно выставили на продажу") && currentAction == Action.VERIFY_SELL) {
            finishSaleFlow(System.currentTimeMillis());
        }
    }
    public static long extractPrice(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Long.MAX_VALUE;

        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || lore.lines().isEmpty()) return Long.MAX_VALUE;

        for (var line : lore.lines()) {
            String text = AHHelper.stripFormatting(line.getString());
            if (text.isEmpty()) continue;

            text = text.replace('\u00A0', ' ')
                    .replace('\u202F', ' ')
                    .replace('\u2007', ' ')
                    .replace('\u2009', ' ')
                    .trim();

            String lower = text.toLowerCase();
            if (lower.contains("цена") || lower.contains("стоимость") || lower.contains("price")) {
                int colonIdx = text.indexOf(':');
                String after = colonIdx != -1 ? text.substring(colonIdx + 1) : text;
                String clean = after.replaceAll("[^0-9]", "");
                if (!clean.isEmpty()) {
                    try {
                        return Long.parseLong(clean);
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return Long.MAX_VALUE;
    }

    private int findEnderChestSlot(AbstractContainerMenu menu) {
        for (int i = 45; i < menu.slots.size(); i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.is(Items.ENDER_CHEST)) return i;
        }
        for (int i = 0; i < menu.slots.size(); i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.is(Items.ENDER_CHEST)) {
                String name = AHHelper.stripFormatting(stack.getHoverName().getString()).toLowerCase();
                if (name.contains("продаже") || name.contains("товары")) return i;
            }
        }
        return -1;
    }

    private int findRefreshEmeraldSlot(AbstractContainerMenu menu) {
        for (int i = 45; i < menu.slots.size(); i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.is(Items.EMERALD)) {
                String name = AHHelper.stripFormatting(stack.getHoverName().getString()).toLowerCase();
                if (name.contains("обновить") || name.contains("аукцион")) return i;
            }
        }
        return -1;
    }

    private boolean prepareTotemInMainHand() {
        if (mc.player == null) return false;
        if (mc.player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) return true;

        int hotbarSlot = InventoryUtil.findHotbarSlot(mc.player, stack -> stack.is(Items.TOTEM_OF_UNDYING));
        if (hotbarSlot != -1) {
            int current = mc.player.getInventory().getSelectedSlot();
            if (current != hotbarSlot) {
                mc.player.getInventory().setSelectedSlot(hotbarSlot);
                mc.getConnection().send(new ServerboundSetCarriedItemPacket(hotbarSlot));
            }
            return true;
        }

        int invSlot = InventoryUtil.findInventorySlot(mc.player, stack -> stack.is(Items.TOTEM_OF_UNDYING));
        if (invSlot != -1) {
            int current = mc.player.getInventory().getSelectedSlot();
            InventoryUtil.swapsinHotbars(invSlot, current);
            return true;
        }

        return false;
    }

    private boolean hasTotemInInventory() {
        if (mc.player == null) return false;
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) return true;
        }
        return false;
    }

    private void clickSlot(AbstractContainerMenu menu, int slotId) {
        if (mc.gameMode == null || mc.player == null) return;
        mc.gameMode.handleContainerInput(
                menu.containerId,
                slotId,
                0,
                ContainerInput.PICKUP,
                mc.player
        );
    }

    private void forceCloseMenu() {
        if (mc.gui.screen() != null) mc.gui.setScreen(null);
        if (screen() != null) mc.gui.setScreen(null);
        if (mc.player != null) mc.player.closeContainer();
    }

    private boolean isGuiClosed() {
        return screen()== null && mc.gui.screen() == null;
    }

    private Component getCurrentTitle() {
        if (screen() != null) return screen().getTitle();
        if (screen() != null) return mc.gui.screen().getTitle();
        try {
            if (mc.gui.screen() != null) return mc.gui.screen().getTitle();
        } catch (Throwable ignored) {}
        return null;
    }

    private void recalculateRefreshDelay() {
        long base = refreshDelay.getValue().longValue();
        long rand = refreshRandom.getValue().longValue();
        if (rand > 0) {
            long offset = ThreadLocalRandom.current().nextLong(-rand, rand + 1);
            currentRefreshDelay = Math.max(50, base + offset);
        } else {
            currentRefreshDelay = base;
        }
    }

    private long parseLongSafe(String str) {
        if (str == null) return 0;
        try {
            String clean = str.replaceAll("[^0-9]", "");
            return clean.isEmpty() ? 0 : Long.parseLong(clean);
        } catch (Exception ignored) {
            return 0;
        }
    }
}