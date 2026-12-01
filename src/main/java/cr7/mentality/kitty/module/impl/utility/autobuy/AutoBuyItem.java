package cr7.mentality.kitty.module.impl.utility.autobuy;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import cr7.mentality.IMinecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

public class AutoBuyItem implements IMinecraft {
    public enum OriginCategory {
        VANILLA, FUNTIME, HOLLYWORLD, CUSTOM
    }

    private static final Pattern STRIP_COLOR_PATTERN = Pattern.compile("(?i)[§&][0-9A-FK-ORX]");

    private final String id;
    private String displayName;
    private String searchName;
    private ItemStack iconStack;
    private OriginCategory category;
    private String skullTexture;

    private boolean enabled = false;
    private long customMaxPrice = 50000;
    private boolean useParserDiscount = true;
    private int minDurabilityPercent = 0;

    private final List<String> requiredLoreLines = new ArrayList<>();
    private boolean isCustom = false;

    public AutoBuyItem(String id, String displayName, String searchName, ItemStack iconStack, OriginCategory category) {
        this.id = id;
        this.displayName = displayName;
        this.searchName = searchName;
        this.iconStack = iconStack;
        this.category = category;
    }

    public AutoBuyItem withSkullTexture(String hash) {
        this.skullTexture = hash;
        if (this.iconStack != null && !this.iconStack.isEmpty()) {
            applySkullProfile(this.iconStack, hash);
        }
        return this;
    }

    private static void applySkullProfile(ItemStack stack, String textureHash) {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + textureHash + "\"}}}";
        Property property = new Property("textures", Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)));
        PropertyMap propertyMap = new PropertyMap(ImmutableMultimap.of(property.name(), property));
        UUID uuid = UUID.nameUUIDFromBytes(textureHash.getBytes(StandardCharsets.UTF_8));
        stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(uuid, "", propertyMap)));
    }

    public AutoBuyItem addLoreLine(String loreKeyword) {
        if (loreKeyword != null && !loreKeyword.isEmpty()) {
            this.requiredLoreLines.add(normalize(loreKeyword));
        }
        return this;
    }


    public boolean hasDurability() {
        if (iconStack == null || iconStack.isEmpty()) return false;
        Item item = iconStack.getItem();
        return item.components().has(DataComponents.MAX_DAMAGE);
    }

    public boolean matches(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;

        if (this.iconStack != null) {
            Item myItem = this.iconStack.getItem();
            Item stackItem = stack.getItem();

            if (myItem != stackItem) {
                boolean isChorusTrap = (myItem == Items.CHORUS_FRUIT || myItem == Items.POPPED_CHORUS_FRUIT)
                        && (stackItem == Items.CHORUS_FRUIT || stackItem == Items.POPPED_CHORUS_FRUIT);

                boolean isStunStar = (myItem == Items.NETHER_STAR || myItem == Items.FIREWORK_STAR)
                        && (stackItem == Items.NETHER_STAR || stackItem == Items.FIREWORK_STAR);

                if (!isChorusTrap && !isStunStar) {
                    return false;
                }
            }
        }

        String stackHoverName = normalize(stack.getHoverName().getString());
        String targetName = normalize(this.searchName != null && !this.searchName.isEmpty() ? this.searchName : this.displayName);

        if (!targetName.isEmpty() && !stackHoverName.contains(targetName)) {
            return false;
        }

        if (hasDurability() && this.minDurabilityPercent > 0 && stack.isDamageableItem()) {
            int maxDmg = stack.getMaxDamage();
            int curDmg = stack.getDamageValue();
            int hpPercent = Math.round(((float) (maxDmg - curDmg) / (float) maxDmg) * 100.0f);
            if (hpPercent < this.minDurabilityPercent) return false;
        }

        List<String> allLines = extractItemLines(stack);

        if (targetName.contains("взрывн") || this.id.toLowerCase().contains("explosive")) {
            boolean hasVoronka = false;
            for (String l : allLines) {
                if (l.contains("воронк")) { hasVoronka = true; break; }
            }
            if (!hasVoronka) return false;
        } else if (targetName.contains("трапк") || this.id.toLowerCase().contains("trap")) {
            boolean hasKorobka = false;
            for (String l : allLines) {
                if (l.contains("воронк")) return false;
                if (l.contains("коробк")) hasKorobka = true;
            }
            if (!hasKorobka) return false;
        } else if (targetName.contains("стан") || this.id.toLowerCase().contains("stun")) {
            boolean hasStunLore = false;
            for (String l : allLines) {
                if (l.contains("куб") || l.contains("оглуш") || l.contains("замедлен") || l.contains("30x30")) {
                    hasStunLore = true;
                    break;
                }
            }
            if (!hasStunLore) return false;
        }

        if (!this.requiredLoreLines.isEmpty()) {
            for (String req : this.requiredLoreLines) {
                boolean found = false;
                for (String line : allLines) {
                    if (line.contains(req)) {
                        found = true;
                        break;
                    }
                }
                if (!found) return false;
            }
        }

        return true;
    }

    private List<String> extractItemLines(ItemStack stack) {
        List<String> lines = new ArrayList<>();

        if (mc.player != null && mc.level != null) {
            try {
                List<Component> tooltip = stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
                for (Component comp : tooltip) {
                    lines.add(normalize(comp.getString()));
                }
                return lines;
            } catch (Exception ignored) {}
        }

        ItemLore loreComp = stack.get(DataComponents.LORE);
        if (loreComp != null) {
            for (Component comp : loreComp.lines()) {
                lines.add(normalize(comp.getString()));
            }
        }

        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchants.isEmpty()) {
            enchants = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        }
        for (Holder<Enchantment> holder : enchants.keySet()) {
            int lvl = enchants.getLevel(holder);
            holder.unwrapKey().ifPresent(k -> {
                lines.add(normalize(k.identifier().getPath() + " " + lvl));
                lines.add(normalize(Component.translatable(holder.value().description().getString()).getString() + " " + lvl));
            });
        }

        return lines;
    }

    public static String normalize(String text) {
        if (text == null) return "";
        String clean = STRIP_COLOR_PATTERN.matcher(text).replaceAll("").toLowerCase(Locale.ROOT);
        clean = clean.replace('ё', 'е');

        return clean
                .replace("ᴀ", "a").replace("ʙ", "b").replace("ᴄ", "c").replace("ᴅ", "d")
                .replace("ᴇ", "e").replace("ғ", "f").replace("ɢ", "g").replace("ʜ", "h")
                .replace("ɪ", "i").replace("ᴊ", "j").replace("ᴋ", "k").replace("ʟ", "l")
                .replace("ᴍ", "m").replace("ɴ", "n").replace("ᴏ", "o").replace("ᴘ", "p")
                .replace("ǫ", "q").replace("ʀ", "r").replace("s", "s").replace("ᴛ", "t")
                .replace("ᴜ", "u").replace("ᴠ", "v").replace("ᴡ", "w").replace("x", "x")
                .replace("ʏ", "y").replace("ᴢ", "z")
                .replaceAll("[♦★☿⚡⇅♱•«»\"']", "")
                .trim();
    }

    public String getName() { return displayName != null ? displayName : id; }
    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getSearchName() { return searchName; }
    public void setSearchName(String searchName) { this.searchName = searchName; }
    public String getSearchQuery() { return (searchName != null && !searchName.isEmpty()) ? searchName : displayName; }
    public ItemStack getIconStack() { return iconStack; }
    public OriginCategory getCategory() { return category; }
    public void setCategory(OriginCategory category) { this.category = category; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public long getCustomMaxPrice() { return customMaxPrice; }
    public void setCustomMaxPrice(long customMaxPrice) { this.customMaxPrice = customMaxPrice; }
    public boolean isUseParserDiscount() { return useParserDiscount; }
    public void setUseParserDiscount(boolean useParserDiscount) { this.useParserDiscount = useParserDiscount; }
    public int getMinDurabilityPercent() { return minDurabilityPercent; }
    public void setMinDurabilityPercent(int minDurabilityPercent) { this.minDurabilityPercent = minDurabilityPercent; }
    public boolean isCustom() { return isCustom; }
    public void setCustom(boolean custom) { isCustom = custom; }
    public List<String> getRequiredLoreLines() { return requiredLoreLines; }
}