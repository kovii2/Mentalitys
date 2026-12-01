package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.auxiliary.client.persiki.AHUtils;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.player.InventoryUtil;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LookEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.utility.autobuy.AutoBuyItem;
import cr7.mentality.kitty.module.impl.utility.autobuy.AutoBuyManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class AutoBuy extends Module {
    public static AutoBuy INSTANCE;

    public enum State {
        PARSING_SEND_SEARCH,
        PARSING_READ_PRICE,
        SEARCH_AND_BUY,
        CONFIRM_PURCHASE,
        WAIT_ITEM_IN_INV,
        PREPARE_SELL,
        SEEK_MIN_PRICE,
        VERIFY_SELL,
        CLEAR_LIMIT_OPEN,
        CLEAR_LIMIT_CLICK_CHEST,
        CLEAR_LIMIT_WITHDRAW,
        ANTI_AFK_CLOSE_WAIT,
        ANTI_AFK_ERRATIC_LOOK,
        ANTI_AFK_STAND_IDLE
    }

    private State state = State.SEARCH_AND_BUY;
    private long actionTimeout = 0;
    private long lastRefreshTime = 0;
    private long currentRefreshDelay = 600;
    private long lastClickTime = 0;
    private long lastStepTime = 0;
    private long nextAntiAfkTime = 0;
    private long afkLookEndTime = 0;
    private long nextSubMoveChangeTime = 0;
    private long afkStandEndTime = 0;
    private double currentDeltaX = 0.0;
    private double currentDeltaY = 0.0;
    private double targetSubDeltaX = 0.0;
    private double targetSubDeltaY = 0.0;

    private boolean needsInitialStart = false;
    private final List<AutoBuyItem> itemsToParse = new ArrayList<>();
    private int parseIndex = 0;
    private AutoBuyItem currentProcessingItem = null;

    public AutoBuy() {
        super("AutoBuy", "бр бр патапим", Category.UTILITY);
        sub("Misc");
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        AutoBuyManager.INSTANCE.autoBuyStarted = true;
        this.currentDeltaX = 0.0;
        this.currentDeltaY = 0.0;
        scheduleNextAntiAfk();

        if (mc.player != null && mc.getConnection() != null) {
            startRoutine();
        } else {
            needsInitialStart = true;
        }
    }

    private void startRoutine() {
        if (mc.player == null || mc.getConnection() == null) return;
        AutoBuyManager.INSTANCE.ensureInitialized();

        if (AutoBuyManager.INSTANCE.autoParserEnabled) {
            itemsToParse.clear();
            for (AutoBuyItem it : AutoBuyManager.INSTANCE.items) {
                if (it.isEnabled() && it.isUseParserDiscount()) {
                    itemsToParse.add(it);
                }
            }
            if (!itemsToParse.isEmpty()) {
                parseIndex = 0;
                ChatUtil.info("Запуск парсинга цен для " + itemsToParse.size() + " предметов...");
                setState(State.PARSING_SEND_SEARCH, 3000);
                return;
            }
        }

        forceCloseMenu();
        mc.getConnection().sendCommand("ah");
        setState(State.SEARCH_AND_BUY, 0);
        lastRefreshTime = System.currentTimeMillis();
        recalculateDelay();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        AutoBuyManager.INSTANCE.autoBuyStarted = false;
        needsInitialStart = false;
        itemsToParse.clear();
        currentProcessingItem = null;
        currentDeltaX = 0.0;
        currentDeltaY = 0.0;
    }

    private void setState(State newState, long timeoutMs) {
        this.state = newState;
        long now = System.currentTimeMillis();
        this.actionTimeout = timeoutMs > 0 ? (now + timeoutMs) : Long.MAX_VALUE;
        this.lastStepTime = now;
    }

    private void scheduleNextAntiAfk() {
        nextAntiAfkTime = System.currentTimeMillis() + ThreadLocalRandom.current().nextLong(300_000, 480_000);
    }

    public boolean isGuiClosed() {
        return (mc.gui == null || mc.gui.screen() == null) && (mc.player == null || mc.player.containerMenu == mc.player.inventoryMenu);
    }

    @EventTarget
    public void onLook(LookEvent event) {
        if (state == State.ANTI_AFK_ERRATIC_LOOK && isGuiClosed()) {
            currentDeltaX += (targetSubDeltaX - currentDeltaX) * 0.18;
            currentDeltaY += (targetSubDeltaY - currentDeltaY) * 0.18;
            double jitterX = ThreadLocalRandom.current().nextDouble(-0.4, 0.4);
            double jitterY = ThreadLocalRandom.current().nextDouble(-0.3, 0.3);

            event.setCursorDeltaX(currentDeltaX + jitterX);
            event.setCursorDeltaY(currentDeltaY + jitterY);
        }
    }

    @EventTarget
    public void onPlayerTick(PlayerTickEvent event) {
        if (!event.isPre() || mc.player == null || mc.getConnection() == null) return;

        AutoBuyManager.INSTANCE.ensureInitialized();
        if (!AutoBuyManager.INSTANCE.autoBuyStarted) return;

        if (needsInitialStart) {
            needsInitialStart = false;
            startRoutine();
            return;
        }

        long now = System.currentTimeMillis();

        if (state == State.SEARCH_AND_BUY && now >= nextAntiAfkTime) {
            scheduleNextAntiAfk();
            forceCloseMenu();
            setState(State.ANTI_AFK_CLOSE_WAIT, 3000);
            return;
        }

        if (actionTimeout != Long.MAX_VALUE && now > actionTimeout) {
            handleTimeout();
            return;
        }

        switch (state) {
            case PARSING_SEND_SEARCH -> handleParsingSendSearch();
            case PARSING_READ_PRICE -> handleParsingReadPrice(now);
            case SEARCH_AND_BUY -> handleSearchAndBuy(now);
            case CONFIRM_PURCHASE -> handleConfirm(now);
            case WAIT_ITEM_IN_INV -> handleWaitInventory();
            case PREPARE_SELL -> handlePrepareSell(now);
            case SEEK_MIN_PRICE -> handleSeekMinPrice(now);
            case VERIFY_SELL -> handleVerifySell(now);
            case CLEAR_LIMIT_OPEN -> handleClearLimitOpen();
            case CLEAR_LIMIT_CLICK_CHEST -> handleClearLimitChest();
            case CLEAR_LIMIT_WITHDRAW -> handleClearLimitWithdraw(now);
            case ANTI_AFK_CLOSE_WAIT -> handleAntiAfkCloseWait(now);
            case ANTI_AFK_ERRATIC_LOOK -> handleAntiAfkErraticLook(now);
            case ANTI_AFK_STAND_IDLE -> handleAntiAfkStandIdle(now);
        }
    }

    private void handleAntiAfkCloseWait(long now) {
        if (!isGuiClosed()) {
            forceCloseMenu();
            return;
        }

        if (now - lastStepTime >= 1000) {
            long totalLookTime = ThreadLocalRandom.current().nextLong(6500, 9000);
            this.afkLookEndTime = now + totalLookTime;
            this.nextSubMoveChangeTime = now;
            this.currentDeltaX = 0;
            this.currentDeltaY = 0;

            setState(State.ANTI_AFK_ERRATIC_LOOK, totalLookTime + 1000);
        }
    }

    private void handleAntiAfkErraticLook(long now) {
        if (!isGuiClosed()) {
            forceCloseMenu();
            return;
        }

        if (now >= afkLookEndTime) {
            currentDeltaX = 0;
            currentDeltaY = 0;
            targetSubDeltaX = 0;
            targetSubDeltaY = 0;
            long standTime = ThreadLocalRandom.current().nextLong(2000, 3200);
            this.afkStandEndTime = now + standTime;

            setState(State.ANTI_AFK_STAND_IDLE, standTime + 1000);
            return;
        }

        if (now >= nextSubMoveChangeTime) {
            nextSubMoveChangeTime = now + ThreadLocalRandom.current().nextLong(600, 1300);

            int pattern = ThreadLocalRandom.current().nextInt(5);
            switch (pattern) {
                case 0 -> {
                    targetSubDeltaX = ThreadLocalRandom.current().nextDouble(-22.0, -12.0);
                    targetSubDeltaY = ThreadLocalRandom.current().nextDouble(-4.0, 4.0);
                }
                case 1 -> {
                    targetSubDeltaX = ThreadLocalRandom.current().nextDouble(10.0, 20.0);
                    targetSubDeltaY = ThreadLocalRandom.current().nextDouble(-9.0, -3.0);
                }
                case 2 -> {
                    targetSubDeltaX = ThreadLocalRandom.current().nextDouble(-8.0, 8.0);
                    targetSubDeltaY = ThreadLocalRandom.current().nextDouble(5.0, 12.0);
                }
                case 3 -> {
                    targetSubDeltaX = ThreadLocalRandom.current().nextDouble(-1.5, 1.5);
                    targetSubDeltaY = ThreadLocalRandom.current().nextDouble(-1.0, 1.0);
                }
                case 4 -> {
                    targetSubDeltaX = ThreadLocalRandom.current().nextDouble(18.0, 28.0);
                    targetSubDeltaY = ThreadLocalRandom.current().nextDouble(-3.0, 3.0);
                }
            }
        }
    }

    private void handleAntiAfkStandIdle(long now) {
        if (now >= afkStandEndTime) {
            currentDeltaX = 0;
            currentDeltaY = 0;
            if (mc.getConnection() != null) {
                mc.getConnection().sendCommand("ah");
            }
            setState(State.SEARCH_AND_BUY, 0);
        }
    }

    private void handleParsingSendSearch() {
        if (parseIndex >= itemsToParse.size()) {
            ChatUtil.success("Парсинг окончен! Парсер автоматически выключен.");
            AutoBuyManager.INSTANCE.autoParserEnabled = false;

            forceCloseMenu();
            setState(State.ANTI_AFK_CLOSE_WAIT, 3000);
            return;
        }

        AutoBuyItem target = itemsToParse.get(parseIndex);
        forceCloseMenu();
        mc.getConnection().sendCommand("ah search " + target.getSearchQuery());
        setState(State.PARSING_READ_PRICE, 3500);
    }

    private void handleParsingReadPrice(long now) {
        if (now - lastStepTime < 500) return;
        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu == null || menu.slots.size() < 54) return;

        AutoBuyItem target = itemsToParse.get(parseIndex);
        long minPrice = Long.MAX_VALUE;

        for (int i = 0; i < 45 && i < menu.slots.size(); i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.isEmpty() || !target.matches(stack)) continue;

            String seller = extractSeller(stack);
            if (AutoBuyManager.INSTANCE.isBlacklisted(seller)) continue;

            long price = extractPrice(stack);
            if (price > 0 && price < minPrice) {
                int count = Math.max(1, stack.getCount());
                minPrice = price / count;
            }
        }

        if (minPrice != Long.MAX_VALUE) {
            float discount = AutoBuyManager.INSTANCE.parserDiscountPercent;
            long calculatedMax = (long) (minPrice * (1.0f - (discount / 100.0f)));
            target.setCustomMaxPrice(Math.max(1, calculatedMax));
            ChatUtil.info(target.getDisplayName() + " -> " + target.getCustomMaxPrice() + "$");
        }

        parseIndex++;
        setState(State.PARSING_SEND_SEARCH, 2500);
    }

    private void handleSearchAndBuy(long now) {
        AutoBuyItem invItem = findActiveItemInInventory();
        if (invItem != null) {
            currentProcessingItem = invItem;
            setState(State.PREPARE_SELL, 3000);
            return;
        }

        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu == null || menu.slots.size() < 54) return;

        int limit = Math.min(45, menu.slots.size());
        for (int i = 0; i < limit; i++) {
            Slot slot = menu.getSlot(i);
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) continue;

            AutoBuyItem targetConfig = findMatchingConfig(stack);
            if (targetConfig == null || !targetConfig.isEnabled()) continue;

            String seller = extractSeller(stack);
            if (AutoBuyManager.INSTANCE.isBlacklisted(seller)) continue;

            long price = extractPrice(stack);
            if (price < AutoBuyManager.INSTANCE.minBuyPriceGlobal) continue;

            if (price <= targetConfig.getCustomMaxPrice()) {
                clickSlot(menu, slot.index);
                lastClickTime = now;
                currentProcessingItem = targetConfig;
                AutoBuyManager.INSTANCE.addHistory(targetConfig.getDisplayName(), price, false);
                setState(State.CONFIRM_PURCHASE, 2500);
                return;
            }
        }

        if (now - lastRefreshTime >= currentRefreshDelay) {
            int refreshSlot = findRefreshEmeraldSlot(menu);
            if (refreshSlot != -1) {
                clickSlot(menu, refreshSlot);
                lastRefreshTime = now;
                recalculateDelay();
            }
        }
    }

    private void handleConfirm(long now) {
        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu == null) return;

        for (int i = 0; i < menu.slots.size(); i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.isEmpty()) continue;

            String name = AutoBuyItem.normalize(stack.getHoverName().getString());
            if ((name.contains("купить") || name.contains("подтвердить")) && !name.contains("страниц")) {
                if (now - lastClickTime >= 180) {
                    clickSlot(menu, i);
                    lastClickTime = now;
                    setState(State.WAIT_ITEM_IN_INV, 1600);
                }
                return;
            }
        }
    }

    private void handleWaitInventory() {
        if (currentProcessingItem != null && hasItemInInventory(currentProcessingItem)) {
            setState(State.PREPARE_SELL, 3500);
        }
    }

    private void handlePrepareSell(long now) {
        if (now - lastStepTime < AutoBuyManager.INSTANCE.sellDelay) return;
        if (currentProcessingItem == null) {
            setState(State.SEARCH_AND_BUY, 0);
            return;
        }

        if (prepareItemInMainHand(currentProcessingItem)) {
            forceCloseMenu();
            mc.getConnection().sendCommand("ah search " + currentProcessingItem.getSearchQuery());
            setState(State.SEEK_MIN_PRICE, 4000);
        }
    }

    private void handleSeekMinPrice(long now) {
        if (now - lastStepTime < 350) return;
        AbstractContainerMenu menu = mc.player.containerMenu;

        if (menu != null && AHUtils.isAuction(menu, mc.gui.screen() != null ? mc.gui.screen().getTitle() : null) && currentProcessingItem != null) {
            double minUnitPrice = Double.MAX_VALUE;
            boolean found = false;

            for (int i = 0; i < 45 && i < menu.slots.size(); i++) {
                ItemStack stack = menu.getSlot(i).getItem();
                if (stack.isEmpty() || !currentProcessingItem.matches(stack)) continue;

                String seller = extractSeller(stack);
                if (AutoBuyManager.INSTANCE.isBlacklisted(seller)) continue;

                long price = extractPrice(stack);
                if (price <= 0 || price == Long.MAX_VALUE) continue;

                int count = Math.max(1, stack.getCount());
                double unitPrice = (double) price / count;
                if (unitPrice < minUnitPrice) {
                    minUnitPrice = unitPrice;
                    found = true;
                }
            }

            if (found) {
                long finalPrice = (long) Math.floor(minUnitPrice) - AutoBuyManager.INSTANCE.undercutPrice;
                if (finalPrice < 1) finalPrice = 1;

                forceCloseMenu();
                mc.getConnection().sendCommand("ah sell " + finalPrice);
                AutoBuyManager.INSTANCE.addHistory(currentProcessingItem.getDisplayName(), finalPrice, true);
                setState(State.VERIFY_SELL, 2500);
            }
        }
    }

    private void handleVerifySell(long now) {
        if (mc.player != null && currentProcessingItem != null && !currentProcessingItem.matches(mc.player.getMainHandItem())) {
            currentProcessingItem = null;
            forceCloseMenu();
            mc.getConnection().sendCommand("ah");
            setState(State.SEARCH_AND_BUY, 0);
        }
    }

    private void handleClearLimitOpen() {
        forceCloseMenu();
        mc.getConnection().sendCommand("ah");
        setState(State.CLEAR_LIMIT_CLICK_CHEST, 4000);
    }

    private void handleClearLimitChest() {
        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu != null) {
            int chestSlot = findEnderChestSlot(menu);
            if (chestSlot != -1) {
                clickSlot(menu, chestSlot);
                setState(State.CLEAR_LIMIT_WITHDRAW, 6000);
            }
        }
    }

    private void handleClearLimitWithdraw(long now) {
        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu == null || now - lastClickTime < 220) return;

        for (int i = 0; i < 18 && i < menu.slots.size(); i++) {
            Slot slot = menu.getSlot(i);
            if (!slot.getItem().isEmpty()) {
                clickSlot(menu, i);
                lastClickTime = now;
                return;
            }
        }

        forceCloseMenu();
        setState(State.SEARCH_AND_BUY, 0);
    }

    private void handleTimeout() {
        if (state == State.VERIFY_SELL) {
            forceCloseMenu();
            setState(State.CLEAR_LIMIT_OPEN, 4000);
        } else if (state == State.ANTI_AFK_CLOSE_WAIT || state == State.ANTI_AFK_ERRATIC_LOOK || state == State.ANTI_AFK_STAND_IDLE) {
            currentDeltaX = 0;
            currentDeltaY = 0;
            if (mc.getConnection() != null) {
                mc.getConnection().sendCommand("ah");
            }
            setState(State.SEARCH_AND_BUY, 0);
        } else {
            setState(State.SEARCH_AND_BUY, 0);
        }
    }

    private AutoBuyItem findMatchingConfig(ItemStack stack) {
        AutoBuyManager.INSTANCE.ensureInitialized();
        for (AutoBuyItem it : AutoBuyManager.INSTANCE.items) {
            if (it.matches(stack)) return it;
        }
        return null;
    }

    private AutoBuyItem findActiveItemInInventory() {
        if (mc.player == null) return null;
        AutoBuyManager.INSTANCE.ensureInitialized();
        for (AutoBuyItem it : AutoBuyManager.INSTANCE.items) {
            if (it.isEnabled() && hasItemInInventory(it)) return it;
        }
        return null;
    }

    private boolean hasItemInInventory(AutoBuyItem item) {
        if (mc.player == null) return false;
        for (int i = 0; i < 36; i++) {
            if (item.matches(mc.player.getInventory().getItem(i))) return true;
        }
        return false;
    }

    private boolean prepareItemInMainHand(AutoBuyItem target) {
        if (mc.player == null) return false;
        if (target.matches(mc.player.getMainHandItem())) return true;

        int hotbarSlot = InventoryUtil.findHotbarSlot(mc.player, target::matches);
        if (hotbarSlot != -1) {
            mc.player.getInventory().setSelectedSlot(hotbarSlot);
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(hotbarSlot));
            return true;
        }

        int invSlot = InventoryUtil.findInventorySlot(mc.player, target::matches);
        if (invSlot != -1) {
            int current = mc.player.getInventory().getSelectedSlot();
            InventoryUtil.swapsinHotbars(invSlot, current);
            return true;
        }
        return false;
    }

    public static String extractSeller(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) return "";
        for (var line : lore.lines()) {
            String str = AutoBuyItem.normalize(line.getString());
            if (str.contains("продавец:") || str.contains("выставил:")) {
                int idx = str.indexOf(':');
                if (idx != -1) return str.substring(idx + 1).trim();
            }
        }
        return "";
    }

    public static long extractPrice(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Long.MAX_VALUE;
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || lore.lines().isEmpty()) return Long.MAX_VALUE;

        for (var line : lore.lines()) {
            String text = AutoBuyItem.normalize(line.getString()).replace('\u00A0', ' ').replace('\u202F', ' ');
            if (text.contains("цена") || text.contains("стоимость") || text.contains("price")) {
                int colonIdx = text.indexOf(':');
                String after = colonIdx != -1 ? text.substring(colonIdx + 1) : text;
                String clean = after.replaceAll("[^0-9]", "");
                if (!clean.isEmpty()) {
                    try { return Long.parseLong(clean); } catch (Exception ignored) {}
                }
            }
        }
        return Long.MAX_VALUE;
    }

    private int findRefreshEmeraldSlot(AbstractContainerMenu menu) {
        for (int i = 45; i < menu.slots.size(); i++) {
            if (menu.getSlot(i).getItem().is(Items.EMERALD)) return i;
        }
        return -1;
    }

    private int findEnderChestSlot(AbstractContainerMenu menu) {
        for (int i = 45; i < menu.slots.size(); i++) {
            if (menu.getSlot(i).getItem().is(Items.ENDER_CHEST)) return i;
        }
        return -1;
    }

    private void clickSlot(AbstractContainerMenu menu, int slotId) {
        if (mc.gameMode == null || mc.player == null) return;
        mc.gameMode.handleContainerInput(menu.containerId, slotId, 0, ContainerInput.PICKUP, mc.player);
    }

    private void forceCloseMenu() {
        if (mc.gui != null && mc.gui.screen() != null) mc.gui.setScreen(null);
        if (mc.player != null) mc.player.closeContainer();
    }

    private void recalculateDelay() {
        long base = AutoBuyManager.INSTANCE.refreshDelay;
        long rand = AutoBuyManager.INSTANCE.refreshRandom;
        currentRefreshDelay = rand > 0 ? Math.max(50, base + ThreadLocalRandom.current().nextLong(-rand, rand + 1)) : base;
    }
}