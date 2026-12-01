package cr7.mentality.kitty.sosiski.command.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import cr7.mentality.auxiliary.client.persiki.AHUtils;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.GameTickEvent;
import cr7.mentality.kitty.module.impl.utility.AHHelper;
import cr7.mentality.kitty.sosiski.command.Command;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class SellCommand extends Command {

    private boolean awaitingAh = false;
    private int handCount = 1;
    private long startTime = 0;

    public SellCommand() {
        super("sell", "Автоматически селлит предмет с руки по минимальной цене");
        EventManager.register(this);
    }

    @Override
    public List<String> aliases() {
        return List.of("ahsell");
    }

    @Override
    public void build(LiteralArgumentBuilder<ClientSuggestionProvider> builder) {
        builder.executes(context -> {
            executeSell();
            return 1;
        });
    }

    private void executeSell() {
        if (mc.player == null || mc.getConnection() == null) return;

        ItemStack handStack = mc.player.getMainHandItem();
        if (handStack.isEmpty()) {
            ChatUtil.info("§cВозьмите предмет в главную руку!");
            return;
        }

        this.handCount = handStack.getCount();

        if (AHHelper.INSTANCE == null) {
            ChatUtil.info("§cAHHelper не загружен!");
            return;
        }

        String itemName = AHHelper.INSTANCE.resolveRussianName(handStack);
        String searchQuery = "";

        if (!itemName.isEmpty()) {
            searchQuery = AHHelper.INSTANCE.cleanForSearch(itemName);
        }

        if (searchQuery.isEmpty()) {
            ChatUtil.info("§cНе смог определить название предмета.");
            return;
        }

        this.awaitingAh = true;
        this.startTime = System.currentTimeMillis();

        ChatUtil.info("§7Ищу цену для: §a" + searchQuery + "§7...");
        mc.getConnection().sendCommand("ah search " + searchQuery);
    }

    @EventTarget
    public void onUpdate(GameTickEvent event) {
        if (!awaitingAh) return;

        if (mc.player == null || mc.getConnection() == null) {
            awaitingAh = false;
            return;
        }

        if (System.currentTimeMillis() - startTime > 4000) {
            awaitingAh = false;
            ChatUtil.info("§cНе смог дождаться аукциона (таймаут).");
            return;
        }

        if (System.currentTimeMillis() - startTime < 350) {
            return;
        }

        AbstractContainerMenu menu = mc.player.containerMenu;
        if (menu == null) return;

        Component title = mc.gui.screen() != null ? mc.gui.screen().getTitle() : null;

        if (AHUtils.isAuction(menu, title)) {
            double minUnitPrice = Double.MAX_VALUE;
            boolean foundAny = false;

            for (int i = 0; i < 45 && i < menu.slots.size(); i++) {
                Slot slot = menu.getSlot(i);
                ItemStack stack = slot.getItem();
                if (stack.isEmpty()) continue;

                if (AHHelper.INSTANCE.shouldIgnore(stack)) continue;

                long price = AHUtils.getPrice(stack);
                if (price == Long.MAX_VALUE || price <= 0) continue;

                int count = Math.max(1, stack.getCount());
                double unitPrice = (double) price / count;

                if (unitPrice < minUnitPrice) {
                    minUnitPrice = unitPrice;
                    foundAny = true;
                }
            }

            if (foundAny) {
                awaitingAh = false;

                long finalUnitPrice = (long) Math.floor(minUnitPrice);
                long totalSellPrice = finalUnitPrice * handCount;
                if (totalSellPrice < 1) totalSellPrice = 1;

                mc.player.closeContainer();

                mc.getConnection().sendCommand("ah sell " + totalSellPrice);

                ChatUtil.info("§7Мин. цена: §a" + finalUnitPrice + "$/шт§7. Выставляю §f" + handCount + " шт. §7за §a" + totalSellPrice + "$");
            }
        }
    }
}