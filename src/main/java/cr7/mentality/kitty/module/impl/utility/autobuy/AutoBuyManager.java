package cr7.mentality.kitty.module.impl.utility.autobuy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import cr7.mentality.Client;
import cr7.mentality.kitty.sosiski.config.Configurable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

public class AutoBuyManager implements Configurable {
    public static final AutoBuyManager INSTANCE = new AutoBuyManager();

    public boolean autoParserEnabled = true;
    public boolean autoBuyStarted = false;

    public float parserDiscountPercent = 25.0f;
    public long refreshDelay = 600;
    public long refreshRandom = 150;
    public long sellDelay = 800;
    public long undercutPrice = 1;
    public long minBuyPriceGlobal = 1000;

    public final List<AutoBuyItem> items = new CopyOnWriteArrayList<>();
    public final Set<String> blacklistedSellers = new LinkedHashSet<>();
    public final List<BuyHistoryRecord> history = new CopyOnWriteArrayList<>();

    private JsonObject cachedConfigJson = null;
    private boolean catalogInitialized = false;

    private AutoBuyManager() {
        initModerators();
        if (Client.INSTANCE != null && Client.INSTANCE.configManager != null) {
            Client.INSTANCE.configManager.register(this);
        }
    }

    public static boolean areComponentsBound() {
        try {
            return Items.TOTEM_OF_UNDYING != null
                    && Items.TOTEM_OF_UNDYING.builtInRegistryHolder() != null
                    && Items.TOTEM_OF_UNDYING.builtInRegistryHolder().components() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    public synchronized void ensureInitialized() {
        if (catalogInitialized) return;
        if (!areComponentsBound()) return;

        initItemsCatalog();
        catalogInitialized = true;

        if (cachedConfigJson != null) {
            applyItemsConfig(cachedConfigJson);
            cachedConfigJson = null;
        }
    }

    public List<AutoBuyItem> getItems() {
        ensureInitialized();
        return items;
    }

    private void initModerators() {
        String[] mods = {
                "0_am", "1IQMOvE", "1k__", "_3AK0_", "__sny___", "_d3adly_", "_KARToFAnCHicK_", "_KiKLoP_", "_proshka2_", "_Skizi0", "_SweetL1fe_", "_wavyy", "_Winged_ange_", "Abobab414", "Adzhika", "amogys345", "AplecationSS", "ARTYP_MUKAELYAN", "artemchyk", "artemijmsm1", "ArtOfXD", "ARTUT48", "Asya_Masya", "bancame", "Bedlam", "Berry_lov", "blacstyl", "BOBURJON", "bodeero", "bulbulatorrrr", "CAMAPA", "canute", "CJ", "Ckills", "damskiygodnikk", "Derty_1001", "Derzkaya_sonya", "dimuch75555", "EX_Machine_", "faMAN", "Fesgri_XD2", "Fl1ckzzz", "fxctar", "Gawa22335544", "gromaforz", "Hanrasen", "HE_D3ADLY", "HeaDekBaTuK", "heccidd", "Heidyy", "Holfys", "hw2024lite", "igarekchotkiy", "IJUSTTILTED", "Its_jedsaed", "J4sukeHigashikat", "Jumarf", "Kabanchik129", "Kapibara442", "kgasta_", "KievSkiY_KnyaZb", "kissloxd", "Kkendyaqs", "Krokodyl_IL1230", "LastHitKing", "LIIAX_u_MAT", "LonelyConfident", "Masileka", "MatGab11", "Microsoft_Client", "MillerXXD", "Millioner_07", "mipon123G", "MrDarvesLiq", "MrPastaKing", "MupocJlaBa", "neklch_19", "NeKycok", "neskyW", "Nick122", "no_life", "nuaraw", "pod_amfetaminom", "Polar_star", "PopalVoVseVeniEz", "princeofqueen", "Pukkopi", "Recycle_Bin", "San1a_676869", "Sicicide", "Siree", "SomeOneDay", "stylesreason", "SuperGrinch1", "sweaterholes", "ThatOneBear", "To4HO_HE_D3ADLY", "ToplecCHIKA", "Traiwy", "turkeyGod", "vados48", "vertloren", "WhiteHater", "Xoma4ok_0", "Yaser2099", "Zardem1"};
        blacklistedSellers.addAll(Arrays.asList(mods));
    }

    private void initItemsCatalog() {
        if (!items.isEmpty()) return;

        try {
            items.add(new AutoBuyItem("totem", "Тотем бессмертия", "Тотем бессмертия", new ItemStack(Items.TOTEM_OF_UNDYING), AutoBuyItem.OriginCategory.VANILLA));
            items.add(new AutoBuyItem("elytra", "Элитры", "Элитры", new ItemStack(Items.ELYTRA), AutoBuyItem.OriginCategory.VANILLA));
            items.add(new AutoBuyItem("gap", "Зачар. яблоко", "Зачарованное золотое яблоко", new ItemStack(Items.ENCHANTED_GOLDEN_APPLE), AutoBuyItem.OriginCategory.VANILLA));
            items.add(new AutoBuyItem("shulker", "Шалкер", "Шалкеровый ящик", new ItemStack(Items.SHULKER_BOX), AutoBuyItem.OriginCategory.VANILLA));
            items.add(new AutoBuyItem("netherite_ingot", "Незеритовый слиток", "Незеритовый слиток", new ItemStack(Items.NETHERITE_INGOT), AutoBuyItem.OriginCategory.VANILLA));
            items.add(new AutoBuyItem("mace", "Булава", "Булава", new ItemStack(Items.MACE), AutoBuyItem.OriginCategory.VANILLA));

            items.add(new AutoBuyItem("hw_et_helm", "Шлем ETERNITY", "Шлем ETERNITY", new ItemStack(Items.NETHERITE_HELMET), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .addLoreLine("Непробиваемый")
                    .addLoreLine("Protection V"));

            items.add(new AutoBuyItem("hw_et_chest", "Нагрудник ETERNITY", "Нагрудник ETERNITY", new ItemStack(Items.NETHERITE_CHESTPLATE), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .addLoreLine("Непробиваемый")
                    .addLoreLine("Protection V"));

            items.add(new AutoBuyItem("hw_et_legs", "Штаны ETERNITY", "Штаны ETERNITY", new ItemStack(Items.NETHERITE_LEGGINGS), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .addLoreLine("Непробиваемый")
                    .addLoreLine("Protection V"));

            items.add(new AutoBuyItem("hw_et_boots", "Ботинки ETERNITY", "Ботинки ETERNITY", new ItemStack(Items.NETHERITE_BOOTS), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .addLoreLine("Непробиваемый")
                    .addLoreLine("Protection V"));

            items.add(new AutoBuyItem("hw_et_pickaxe", "Кирка ETERNITY", "Кирка ETERNITY", new ItemStack(Items.NETHERITE_PICKAXE), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .addLoreLine("Бур II")
                    .addLoreLine("Efficiency X"));

            items.add(new AutoBuyItem("hw_et_sword", "Меч ETERNITY", "Меч ETERNITY", new ItemStack(Items.NETHERITE_SWORD), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .addLoreLine("Sharpness"));

            items.add(new AutoBuyItem("hw_trap_box", "Трапка (Коробка)", "Трапка", new ItemStack(Items.POPPED_CHORUS_FRUIT), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .addLoreLine("создаёт коробку"));

            items.add(new AutoBuyItem("hw_trap_crater", "Взрывная трапка", "Взрывная трапка", new ItemStack(Items.PRISMARINE_SHARD), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .addLoreLine("создаёт воронку"));

            items.add(new AutoBuyItem("hw_stan", "Стан", "Стан", new ItemStack(Items.NETHER_STAR), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .addLoreLine("куб (30x30x30)")
                    .addLoreLine("Замедление I"));

            items.add(new AutoBuyItem("hw_sph_cerber", "Сфера Цербера", "Сфера Цербера", new ItemStack(Items.PLAYER_HEAD), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .withSkullTexture("b095a7fd90daa1bbe7069089740e05d0bfc66296ee3c40ee71a4e0a6616b2bbc")
                    .addLoreLine("Урон V")
                    .addLoreLine("Спешка I"));

            items.add(new AutoBuyItem("hw_sph_speed", "Сфера Скорости III", "Легендарная сфера", new ItemStack(Items.PLAYER_HEAD), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .withSkullTexture("dc9365642c6eddcfedf5b5e14e2bc71257d9e4a3363d123c6f33c55cafbf6d")
                    .addLoreLine("Скорость III"));

            items.add(new AutoBuyItem("hw_sph_flash", "Сфера Флеша", "Сфера Флеша", new ItemStack(Items.PLAYER_HEAD), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .withSkullTexture("77400ea19dbd84f75c39ad6823ac4ef786f39f48fc6f84602366ac29b837422"));

            items.add(new AutoBuyItem("hw_sph_et", "Сфера ETERNITY", "Сфера ETERNITY", new ItemStack(Items.PLAYER_HEAD), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .withSkullTexture("dc9365642c6eddcfedf5b5e14e2bc71257d9e4a3363d123c6f33c55cafbf6d"));

            items.add(new AutoBuyItem("hw_sph_armor", "Сфера ARMORTALITY", "Сфера ARMORTALITY", new ItemStack(Items.PLAYER_HEAD), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .withSkullTexture("ea62b9de6a26b86869ca22ea40f1bde80a0430a54547becce8fda8707777258f"));

            items.add(new AutoBuyItem("hw_sph_immortal", "Сфера IMMORTALITY", "Сфера IMMORTALITY", new ItemStack(Items.PLAYER_HEAD), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .withSkullTexture("83ed4ce23933e66e04df16070644f7599eeb55307f7eafe8d92f40fb3520863c"));

            items.add(new AutoBuyItem("hw_sph_shard", "Осколок сферы", "Осколок сферы", new ItemStack(Items.PLAYER_HEAD), AutoBuyItem.OriginCategory.HOLLYWORLD)
                    .withSkullTexture("ff7bbce23e8162e42d207055b0ce90f0ed57b015e5212139ac8fc7e6d45ddfca"));

            items.add(new AutoBuyItem("hw_tal_inf", "Талисман INFINITY", "Талисман INFINITY", new ItemStack(Items.TOTEM_OF_UNDYING), AutoBuyItem.OriginCategory.HOLLYWORLD));
            items.add(new AutoBuyItem("hw_tal_et", "Талисман ETERNITY", "Талисман ETERNITY", new ItemStack(Items.TOTEM_OF_UNDYING), AutoBuyItem.OriginCategory.HOLLYWORLD));

            items.add(new AutoBuyItem("hw_c4", "C4 Взрывчатка", "С4 ВзРыВчАтКа", new ItemStack(Items.TNT), AutoBuyItem.OriginCategory.HOLLYWORLD));
            items.add(new AutoBuyItem("hw_stiller", "Стиллер", "Стиллер", new ItemStack(Items.TNT), AutoBuyItem.OriginCategory.HOLLYWORLD));
            items.add(new AutoBuyItem("hw_cannon", "Тнт-Пушка", "Тнт-Пушка", new ItemStack(Items.DISPENSER), AutoBuyItem.OriginCategory.HOLLYWORLD));
            items.add(new AutoBuyItem("hw_spawner", "Золотой Спавнер", "Золотой Спавнер", new ItemStack(Items.SPAWNER), AutoBuyItem.OriginCategory.HOLLYWORLD));

            items.add(new AutoBuyItem("hw_bp1", "Рюкзак (I ур.)", "Рюкзак (I", new ItemStack(Items.SHULKER_BOX), AutoBuyItem.OriginCategory.HOLLYWORLD).addLoreLine("Вместимость"));
            items.add(new AutoBuyItem("hw_bp2", "Рюкзак (II ур.)", "Рюкзак (II", new ItemStack(Items.SHULKER_BOX), AutoBuyItem.OriginCategory.HOLLYWORLD).addLoreLine("Вместимость"));
            items.add(new AutoBuyItem("hw_bp3", "Рюкзак (III ур.)", "Рюкзак (III", new ItemStack(Items.SHULKER_BOX), AutoBuyItem.OriginCategory.HOLLYWORLD).addLoreLine("Вместимость"));
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public boolean isBlacklisted(String seller) {
        if (seller == null || seller.isEmpty()) return false;
        String clean = seller.replaceAll("[^a-zA-Z0-9_]", "").toLowerCase();
        for (String b : blacklistedSellers) {
            if (b.equalsIgnoreCase(clean)) return true;
        }
        return false;
    }

    public void addHistory(String name, long price, boolean sold) {
        history.add(0, new BuyHistoryRecord(name, price, sold));
        if (history.size() > 100) history.remove(history.size() - 1);
    }

    @Override
    public String getConfigKey() {
        return "autobuy_manager";
    }

    @Override
    public JsonObject saveConfig() {
        ensureInitialized();
        JsonObject json = new JsonObject();
        json.addProperty("autoParserEnabled", autoParserEnabled);
        json.addProperty("autoBuyStarted", autoBuyStarted);
        json.addProperty("parserDiscountPercent", parserDiscountPercent);
        json.addProperty("refreshDelay", refreshDelay);
        json.addProperty("refreshRandom", refreshRandom);
        json.addProperty("sellDelay", sellDelay);
        json.addProperty("undercutPrice", undercutPrice);
        json.addProperty("minBuyPriceGlobal", minBuyPriceGlobal);

        JsonArray modsArr = new JsonArray();
        for (String s : blacklistedSellers) modsArr.add(s);
        json.add("blacklistedSellers", modsArr);

        if (items.isEmpty() && cachedConfigJson != null && cachedConfigJson.has("items")) {
            json.add("items", cachedConfigJson.get("items"));
        } else {
            JsonArray itemsArr = new JsonArray();
            for (AutoBuyItem item : items) {
                JsonObject io = new JsonObject();
                io.addProperty("id", item.getId());
                io.addProperty("enabled", item.isEnabled());
                io.addProperty("customMaxPrice", item.getCustomMaxPrice());
                io.addProperty("useParserDiscount", item.isUseParserDiscount());
                io.addProperty("minDurabilityPercent", item.getMinDurabilityPercent());
                itemsArr.add(io);
            }
            json.add("items", itemsArr);
        }
        return json;
    }

    @Override
    public void loadConfig(JsonObject json) {
        if (json == null) return;
        if (json.has("autoParserEnabled")) autoParserEnabled = json.get("autoParserEnabled").getAsBoolean();
        if (json.has("autoBuyStarted")) autoBuyStarted = json.get("autoBuyStarted").getAsBoolean();
        if (json.has("parserDiscountPercent")) parserDiscountPercent = json.get("parserDiscountPercent").getAsFloat();
        if (json.has("refreshDelay")) refreshDelay = json.get("refreshDelay").getAsLong();
        if (json.has("refreshRandom")) refreshRandom = json.get("refreshRandom").getAsLong();
        if (json.has("sellDelay")) sellDelay = json.get("sellDelay").getAsLong();
        if (json.has("undercutPrice")) undercutPrice = json.get("undercutPrice").getAsLong();
        if (json.has("minBuyPriceGlobal")) minBuyPriceGlobal = json.get("minBuyPriceGlobal").getAsLong();

        if (json.has("blacklistedSellers")) {
            blacklistedSellers.clear();
            for (JsonElement e : json.getAsJsonArray("blacklistedSellers")) {
                blacklistedSellers.add(e.getAsString());
            }
        }

        if (areComponentsBound()) {
            ensureInitialized();
            applyItemsConfig(json);
        } else {
            this.cachedConfigJson = json;
        }
    }

    private void applyItemsConfig(JsonObject json) {
        if (json == null || !json.has("items")) return;
        for (JsonElement e : json.getAsJsonArray("items")) {
            JsonObject io = e.getAsJsonObject();
            String id = io.get("id").getAsString();
            for (AutoBuyItem it : items) {
                if (it.getId().equals(id)) {
                    if (io.has("enabled")) it.setEnabled(io.get("enabled").getAsBoolean());
                    if (io.has("customMaxPrice")) it.setCustomMaxPrice(io.get("customMaxPrice").getAsLong());
                    if (io.has("useParserDiscount")) it.setUseParserDiscount(io.get("useParserDiscount").getAsBoolean());
                    if (io.has("minDurabilityPercent")) it.setMinDurabilityPercent(io.get("minDurabilityPercent").getAsInt());
                    break;
                }
            }
        }
    }
}