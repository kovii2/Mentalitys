package cr7.mentality.auxiliary.client.persiki;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AHUtils {
    private static final Pattern PRICE_PATTERN = Pattern.compile("(?:Цена|Стоимость|Price):?\\s*\\$?([0-9\\s,.]+)(?:\\$|монет|руб)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern NUM_CLEAN_PATTERN = Pattern.compile("[^0-9]");


    public static boolean isAuction(AbstractContainerMenu menu, Component title) {
        if (title != null) {
            String str = title.getString().toLowerCase();
            if (str.contains("аукцион") || str.contains("рынок") || str.contains("auction") || str.contains("поиск:")) {
                return true;
            }
        }

        if (menu != null && menu.slots.size() >= 54) {
            ItemStack slot45 = menu.getSlot(45).getItem();
            if (slot45.is(Items.PAPER)) {
                String name = slot45.getHoverName().getString().toLowerCase();
                if (name.contains("обновить") || name.contains("список")) {
                    return true;
                }
            }

            int paperCount = 0;
            for (int i = 45; i < 54; i++) {
                ItemStack stack = menu.getSlot(i).getItem();
                if (stack.is(Items.PAPER)) {
                    paperCount++;
                }
            }

            if (paperCount >= 3) {
                return true;
            }

            if (menu.getSlot(49).getItem().is(Items.NETHER_STAR)) {
                return true;
            }
        }

        return false;
    }

    public static long getPrice(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Long.MAX_VALUE;

        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || lore.lines().isEmpty()) return Long.MAX_VALUE;

        for (Component line : lore.lines()) {
            String text = line.getString().replaceAll("(?i)§[0-9a-fk-or]", "").trim();
            Matcher matcher = PRICE_PATTERN.matcher(text);
            if (matcher.find()) {
                String rawPrice = matcher.group(1);
                String cleanPrice = NUM_CLEAN_PATTERN.matcher(rawPrice).replaceAll("");
                if (!cleanPrice.isEmpty()) {
                    try {
                        return Long.parseLong(cleanPrice);
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return Long.MAX_VALUE;
    }
}