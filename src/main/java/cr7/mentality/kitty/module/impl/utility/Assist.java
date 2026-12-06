package cr7.mentality.kitty.module.impl.utility;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket.Action;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.ItemLore;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.auxiliary.player.InventoryUtil;
import cr7.mentality.auxiliary.player.MoveBlockUtility;
import cr7.mentality.auxiliary.player.SwapManager;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.KeyboardInputEvent;
import cr7.mentality.enjoy.event.list.MouseInputEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.mainmenu.popup.impl.module.ServerHelperModal;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.module.settings.impl.ButtonSetting;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.sosiski.friend.FriendManager;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

public final class Assist extends Module {

    public static Assist INSTANCE;

    public final MultiModeSetting helper = multiMode("Helper",
            List.of("No Friend Damage", "No Ball Place"),
            "No Friend Damage", "No Ball Place"
    );
    public final CheckBox helpPvp = checkbox("Help PvP", true);
    public final CheckBox rps = checkbox("RpSpoofer", false);
    public final ButtonSetting openMenuBtn = button("Настроить бинды", () -> {
        PanelRefractions.openModal(new ServerHelperModal(this));
    });

    public enum ItemAction {
        USE("Использовать"),
        HOLD("Взять в руку");

        private final String displayName;

        ItemAction(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public static class EffectReq {
        public final Holder<MobEffect> effect;
        public final int minAmp;

        public EffectReq(Holder<MobEffect> effect, int minAmp) {
            this.effect = effect;
            this.minAmp = minAmp;
        }
    }

    @Getter
    @Setter
    public static class BindableItem {
        private final String id;
        private String displayName;
        private Item item;
        private final BindSetting bind;
        private String category;
        private List<String> loreKeywords;
        private String nameFallback;
        private List<EffectReq> effectReqs;
        private boolean custom;
        private String customTagOrId = "";
        private String customNameMatch = "";
        private ItemAction action = ItemAction.USE;

        public BindableItem(String id, String displayName, Item item, String category, BindSetting bind) {
            this.id = id;
            this.displayName = displayName;
            this.item = item;
            this.category = category;
            this.bind = bind;
            this.custom = "Кастом".equals(category);
        }
    }

    public final List<BindableItem> allItems = new CopyOnWriteArrayList<>();

    public final BindSetting ftDisorient = new BindSetting("Дезориентация");
    public final BindSetting ftDust      = new BindSetting("Явная пыль");
    public final BindSetting ftPlast     = new BindSetting("Пласт");
    public final BindSetting ftSnow      = new BindSetting("Снежок (ФТ)");
    public final BindSetting ftGodAura   = new BindSetting("Божья Аура");
    public final BindSetting ftTrap      = new BindSetting("Трапка (ФТ)");
    public final BindSetting ftFireSwirl = new BindSetting("Огненный смерч");
    public final BindSetting ftHolyWater = new BindSetting("Святая вода");
    public final BindSetting ftAnger     = new BindSetting("Зелье Гнева");
    public final BindSetting ftPaladin   = new BindSetting("Зелье Паладина");
    public final BindSetting ftAssassin  = new BindSetting("Зелье Ассасина");
    public final BindSetting ftRadiation = new BindSetting("Зелье Радиации");
    public final BindSetting ftSleep     = new BindSetting("Снотворное");
    public final BindSetting ftClapper   = new BindSetting("Хлопушка");
    public final BindSetting hwExplosiveTrap = new BindSetting("Взрывная трапка");
    public final BindSetting hwNormalTrap    = new BindSetting("Обычная трапка");
    public final BindSetting hwStun          = new BindSetting("Стан");
    public final BindSetting hwSnow          = new BindSetting("Снежок (ХВ)");
    public final BindSetting hwBomb          = new BindSetting("Взрывная штучка");

    private enum State {
        IDLE,
        STOP_SPRINT,
        SWAP_AND_USE,
        COOLDOWN
    }

    private State state = State.IDLE;
    private boolean itemQueued = false;
    private BindableItem pendingItem = null;
    private int cooldownTicks = 0;

    private Item lastUsedItem = Items.AIR;

    private long lastPvPTime = 0L;
    private String lastPvpCommand = "";
    private long lastCommandPromptTime = 0L;

    @Getter
    @Setter
    private boolean bypassDisconnect = false;

    public Assist() {
        super("Assist", "Бинды и просто помощь", Category.UTILITY);
        sub("Misc");
        INSTANCE = this;
        setupItems();
        NetworkUtils.registerCommandFilter(this::checkAndCancelCommand);
    }

    private void setupItems() {
        allItems.clear();
        allItems.add(create("ft_disorient", "Дезориентация", Items.ENDER_EYE, "Предметы", ftDisorient, List.of("чем ближе цель"), "дезориентация", null));
        allItems.add(create("ft_dust", "Явная пыль", Items.SUGAR, "Предметы", ftDust, List.of("световая вспышка", "свечение", "слепота"), "явная пыль", null));
        allItems.add(create("ft_plast", "Пласт", Items.DRIED_KELP, "Предметы", ftPlast, List.of("нерушимая стена"), "пласт", null));
        allItems.add(create("ft_snow", "Снежок", Items.SNOWBALL, "Предметы", ftSnow, List.of("ледяная сфера"), "снежок", null));
        allItems.add(create("ft_god_aura", "Божья Аура", Items.PHANTOM_MEMBRANE, "Предметы", ftGodAura, List.of("божественная аура"), "божья аура", null));
        allItems.add(create("ft_fire_swirl", "Огненный смерч", Items.FIRE_CHARGE, "Предметы", ftFireSwirl, List.of("огненная волна"), "смерч", null));
        allItems.add(create("hw_stun", "Стан", Items.NETHER_STAR, "Предметы", hwStun, null, "стан", null));
        allItems.add(create("hw_snow", "Снежок (ХВ)", Items.SNOWBALL, "Предметы", hwSnow, null, "снежок", null));
        allItems.add(create("hw_bomb", "Взрывная штучка", Items.FIRE_CHARGE, "Предметы", hwBomb, null, "взрывн", null));
        allItems.add(create("ft_holy_water", "Святая вода", Items.SPLASH_POTION, "Зелья", ftHolyWater, null, "святая вода",
                List.of(new EffectReq(MobEffects.REGENERATION, 1), new EffectReq(MobEffects.INVISIBILITY, 0))));
        allItems.add(create("ft_anger", "Зелье Гнева", Items.SPLASH_POTION, "Зелья", ftAnger, null, "зелье гнева",
                List.of(new EffectReq(MobEffects.STRENGTH, 3), new EffectReq(MobEffects.SLOWNESS, 2))));
        allItems.add(create("ft_paladin", "Зелье Паладина", Items.SPLASH_POTION, "Зелья", ftPaladin, null, "зелье паладина",
                List.of(new EffectReq(MobEffects.RESISTANCE, 0), new EffectReq(MobEffects.FIRE_RESISTANCE, 0))));
        allItems.add(create("ft_assassin", "Зелье Ассасина", Items.SPLASH_POTION, "Зелья", ftAssassin, null, "зелье ассасина",
                List.of(new EffectReq(MobEffects.STRENGTH, 2), new EffectReq(MobEffects.SPEED, 1))));
        allItems.add(create("ft_radiation", "Зелье Радиации", Items.SPLASH_POTION, "Зелья", ftRadiation, null, "зелье радиации",
                List.of(new EffectReq(MobEffects.POISON, 0), new EffectReq(MobEffects.WITHER, 0))));
        allItems.add(create("ft_sleep", "Снотворное", Items.SPLASH_POTION, "Зелья", ftSleep, null, "снотворное",
                List.of(new EffectReq(MobEffects.WEAKNESS, 0), new EffectReq(MobEffects.MINING_FATIGUE, 0))));
        allItems.add(create("ft_clapper", "Хлопушка", Items.SPLASH_POTION, "Зелья", ftClapper, null, "хлопушка",
                List.of(new EffectReq(MobEffects.SLOWNESS, 8), new EffectReq(MobEffects.BLINDNESS, 8))));
        allItems.add(create("ft_trap", "Трапка", Items.NETHERITE_SCRAP, "Трапки", ftTrap, List.of("нерушимая клетка"), "трапка", null));
        allItems.add(create("hw_norm_trap", "Обычная трапка", Items.POPPED_CHORUS_FRUIT, "Трапки", hwNormalTrap, null, "трапка", null));
        allItems.add(create("hw_exp_trap", "Взрывная трапка", Items.PRISMARINE_SHARD, "Трапки", hwExplosiveTrap, null, "взрывная трапка", null));
    }

    private BindableItem create(String id, String name, Item item, String cat, BindSetting bind, List<String> lore, String fallback, List<EffectReq> reqs) {
        BindableItem bi = new BindableItem(id, name, item, cat, bind);
        bi.setLoreKeywords(lore);
        bi.setNameFallback(fallback);
        bi.setCustomNameMatch(fallback != null ? fallback : "");
        bi.setEffectReqs(reqs);
        bi.setCustomTagOrId(BuiltInRegistries.ITEM.getKey(item).toString());
        return bi;
    }

    @Override
    protected void onDisable() {
        reset();
    }

    private void reset() {
        state = State.IDLE;
        itemQueued = false;
        pendingItem = null;
        cooldownTicks = 0;
        lastPvpCommand = "";
        lastCommandPromptTime = 0L;
        bypassDisconnect = false;
        lastUsedItem = Items.AIR;
        InventoryUtil.desyncCounter = 0.0F;
        SwapManager.INSTANCE.reset();
        MoveBlockUtility.unblock(this);
    }

    @EventTarget
    public void onKeyboardInput(KeyboardInputEvent event) {
        if (event.getAction() == GLFW.GLFW_PRESS) {
            handleInput(event.getKey(), false);
        }
    }

    @EventTarget
    public void onMouseInput(MouseInputEvent event) {
        if (event.getAction() == GLFW.GLFW_PRESS && handleInput(event.getButton(), true)) {
            event.cancel();
        }
    }

    private boolean handleInput(int keyOrButton, boolean isMouse) {
        if (mc.gui.screen() != null || PanelRefractions.isOpen() || state != State.IDLE) return false;
        if (player() == null || SwapManager.INSTANCE.waitSwapping) return false;

        for (BindableItem item : allItems) {
            if (item.getBind() != null && item.getBind().isBound() && matches(item.getBind(), keyOrButton, isMouse)) {
                pendingItem = item;
                itemQueued = true;
                return true;
            }
        }
        return false;
    }

    private boolean matches(BindSetting setting, int keyOrBtn, boolean isMouse) {
        return isMouse ? setting.matchesMouse(keyOrBtn) : setting.matches(keyOrBtn);
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;
        if (!inGame() || player() == null || mc.gameMode == null) {
            reset();
            return;
        }

        if (player().hurtTime > 0) {
            tagPvP();
        }

        LocalPlayer player = player();

        if (itemQueued && pendingItem != null) {
            if (pendingItem.getAction() == ItemAction.USE) {
                if (SwapManager.INSTANCE.waitSwapping) {
                    return;
                }

                itemQueued = false;

                if (matchesInfo(player.getMainHandItem(), pendingItem)) {
                    InventoryUtil.useDirect(player);
                } else if (pendingItem.getItem() != null && pendingItem.getItem() != Items.AIR) {
                    this.lastUsedItem = pendingItem.getItem();
                    InventoryUtil.legitThrow(pendingItem.getItem());
                }

                pendingItem = null;
                return;
            }

            if (pendingItem.getAction() == ItemAction.HOLD) {
                itemQueued = false;

                if (matchesInfo(player.getMainHandItem(), pendingItem)) {
                    pendingItem = null;
                    return;
                }

                int hotbarSlot = findInHotbar(player, pendingItem);
                if (hotbarSlot != -1) {
                    player.getInventory().setSelectedSlot(hotbarSlot);
                    if (mc.getConnection() != null) {
                        mc.getConnection().send(new ServerboundSetCarriedItemPacket(hotbarSlot));
                    }
                    pendingItem = null;
                    return;
                }

                int invSlot = findInMainInventory(player, pendingItem);
                if (invSlot != -1) {
                    state = State.STOP_SPRINT;
                } else {
                    pendingItem = null;
                }
            }
        }
        switch (state) {
            case STOP_SPRINT -> {
                if (player.isSprinting()) {
                    player.setSprinting(false);
                }

                if (player.onGround()) {
                    player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
                }

                MoveBlockUtility.freeze(this, 4);
                MoveBlockUtility.blockSprint(this, 5);

                state = State.SWAP_AND_USE;
            }

            case SWAP_AND_USE -> {
                if (player.onGround()) {
                    player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
                }

                if (pendingItem != null) {
                    int invSlot = findInMainInventory(player, pendingItem);
                    if (invSlot != -1) {
                        int selectedHotbar = player.getInventory().getSelectedSlot();
                        mc.gameMode.handleContainerInput(player.inventoryMenu.containerId, invSlot, selectedHotbar, ContainerInput.SWAP, player);
                    }
                }

                cooldownTicks = 2;
                state = State.COOLDOWN;
            }

            case COOLDOWN -> {
                MoveBlockUtility.freeze(this, 2);
                if (player.onGround()) {
                    player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
                }

                if (--cooldownTicks <= 0) {
                    state = State.IDLE;
                    pendingItem = null;
                    MoveBlockUtility.unblock(this);
                }
            }

            case IDLE -> {
            }
        }
    }

    private int findInHotbar(LocalPlayer player, BindableItem info) {
        return InventoryUtil.findHotbarSlot(player, stack -> matchesInfo(stack, info));
    }

    private int findInMainInventory(LocalPlayer player, BindableItem info) {
        return InventoryUtil.findInventorySlot(player, stack -> matchesInfo(stack, info));
    }

    public boolean matchesInfo(ItemStack stack, BindableItem info) {
        if (stack == null || stack.isEmpty()) return false;

        if (info.getCustomTagOrId() != null && !info.getCustomTagOrId().trim().isEmpty()) {
            String query = info.getCustomTagOrId().trim().toLowerCase();
            String fullId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().toLowerCase();
            String pathId = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase();
            if (!fullId.equals(query) && !pathId.equals(query)) {
                return false;
            }
        } else if (info.getItem() != null && !stack.is(info.getItem())) {
            return false;
        }

        String hoverName = cleanText(stack.getHoverName().getString()).toLowerCase();

        if (info.getCustomNameMatch() != null && !info.getCustomNameMatch().trim().isEmpty()) {
            return hoverName.contains(info.getCustomNameMatch().trim().toLowerCase());
        }

        if (info.getEffectReqs() != null && !info.getEffectReqs().isEmpty()) {
            return matchesPotion(stack, info.getEffectReqs());
        }

        if (info.getLoreKeywords() != null && !info.getLoreKeywords().isEmpty()) {
            ItemLore lore = stack.get(DataComponents.LORE);
            if (lore != null) {
                for (Component line : lore.lines()) {
                    String clean = cleanText(line.getString()).toLowerCase();
                    for (String kw : info.getLoreKeywords()) {
                        if (clean.contains(kw.toLowerCase())) return true;
                    }
                }
            }
            return false;
        }

        return true;
    }

    private boolean matchesPotion(ItemStack stack, List<EffectReq> reqs) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null) return false;

        Map<Holder<MobEffect>, Integer> activeEffects = new HashMap<>();
        for (MobEffectInstance instance : contents.customEffects()) {
            activeEffects.put(instance.getEffect(), instance.getAmplifier());
        }

        if (activeEffects.isEmpty()) return false;

        for (EffectReq req : reqs) {
            Integer amp = activeEffects.get(req.effect);
            if (amp == null || amp < req.minAmp) return false;
        }
        return true;
    }

    private String cleanText(String text) {
        if (text == null) return "";
        return text.replaceAll("(?i)§[0-9a-fk-or]", "").trim();
    }

    private BossHealthOverlay scanForBossOverlay(Object target) {
        if (target == null) return null;
        if (target instanceof BossHealthOverlay bho) return bho;

        Class<?> cl = target.getClass();
        while (cl != null && cl != Object.class) {
            for (Field f : cl.getDeclaredFields()) {
                if (BossHealthOverlay.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    try {
                        return (BossHealthOverlay) f.get(target);
                    } catch (Throwable ignored) {}
                }
            }
            cl = cl.getSuperclass();
        }
        return null;
    }

    private BossHealthOverlay findBossOverlay() {
        if (mc.gui == null) return null;
        BossHealthOverlay overlay = scanForBossOverlay(mc.gui);
        if (overlay != null) return overlay;

        try {
            for (Field f : mc.gui.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object val = f.get(mc.gui);
                if (val != null) {
                    overlay = scanForBossOverlay(val);
                    if (overlay != null) return overlay;
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<UUID, LerpingBossEvent> extractBossEvents(BossHealthOverlay overlay) {
        if (overlay == null) return null;
        try {
            Class<?> cl = overlay.getClass();
            while (cl != null && cl != Object.class) {
                for (Field f : cl.getDeclaredFields()) {
                    if (Map.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        return (Map<UUID, LerpingBossEvent>) f.get(overlay);
                    }
                }
                cl = cl.getSuperclass();
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public boolean isInPvP() {
        if (System.currentTimeMillis() - lastPvPTime < 20000L) {
            return true;
        }

        BossHealthOverlay bossOverlay = findBossOverlay();
        if (bossOverlay != null) {
            Map<UUID, LerpingBossEvent> events = extractBossEvents(bossOverlay);
            if (events != null && !events.isEmpty()) {
                for (LerpingBossEvent event : events.values()) {
                    if (event != null && event.getName() != null) {
                        String title = cleanText(event.getName().getString());
                        if (isPvpText(title)) {
                            tagPvP();
                            return true;
                        }
                    }
                }
            }
        }

        return false;
    }

    public void tagPvP() {
        this.lastPvPTime = System.currentTimeMillis();
    }

    private boolean isPvpText(String text) {
        if (text == null || text.isEmpty()) return false;
        String lower = text.toLowerCase();
        return lower.contains("pvp")
                || lower.contains("пвп")
                || lower.contains("бой")
                || lower.contains("боя")
                || lower.contains("бою")
                || lower.contains("кд")
                || lower.contains("combat")
                || lower.contains("релог")
                || lower.contains("битв")
                || lower.contains("сражен");
    }

    public boolean shouldConfirmDisconnect() {
        return isEnabled() && helpPvp.getValue() && isInPvP() && !bypassDisconnect;
    }

    public boolean shouldCancelAttack(Entity target) {
        if (!isEnabled() || !helper.isEnabled("No Friend Damage") || target == null) return false;
        if (target instanceof Player playerTarget) {
            FriendManager fm = FriendManager.getInstance();
            if (fm.isFriend(playerTarget)) return true;

            if (playerTarget.getGameProfile() != null && fm.isFriend(playerTarget.getGameProfile().name())) {
                return true;
            }

            String plainName = cleanText(playerTarget.getName().getString());
            if (fm.isFriend(plainName)) return true;

            String scoreName = cleanText(playerTarget.getScoreboardName());
            return fm.isFriend(scoreName);
        }
        return false;
    }

    public boolean shouldCancelHeadPlace(ItemStack stack) {
        if (!isEnabled() || stack == null || !stack.is(Items.PLAYER_HEAD)) return false;
        return helper.isEnabled("No Ball Place");
    }

    public boolean isBlockedCommand(String raw) {
        if (raw == null) return false;
        String cmd = raw.trim().toLowerCase();
        if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();

        String[] parts = cmd.split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) return false;
        String base = parts[0];

        if (base.equals("hub") || base.equals("lobby")) {
            return true;
        }
        if (base.matches("an\\d+")) {
            return true;
        }
        return base.equals("an") && parts.length > 1 && parts[1].matches("\\d+");
    }

    public JsonObject saveConfigData() {
        JsonObject root = new JsonObject();
        JsonArray itemsArray = new JsonArray();

        for (BindableItem item : allItems) {
            JsonObject itemObj = new JsonObject();
            itemObj.addProperty("id", item.getId());
            itemObj.addProperty("name", item.getDisplayName());
            if (item.getItem() != null) {
                itemObj.addProperty("item", BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
            }
            itemObj.addProperty("category", item.getCategory());
            itemObj.addProperty("custom", item.isCustom());
            itemObj.addProperty("tagOrId", item.getCustomTagOrId() != null ? item.getCustomTagOrId() : "");
            itemObj.addProperty("nameMatch", item.getCustomNameMatch() != null ? item.getCustomNameMatch() : "");
            itemObj.addProperty("action", item.getAction() != null ? item.getAction().name() : ItemAction.USE.name());

            JsonArray bindArray = new JsonArray();
            if (item.getBind() != null && item.getBind().getValue() != null) {
                for (int code : item.getBind().getValue()) {
                    bindArray.add(code);
                }
            }
            itemObj.add("bind", bindArray);
            itemsArray.add(itemObj);
        }

        root.add("items", itemsArray);
        return root;
    }

    public void loadConfigData(JsonObject root) {
        if (root == null || !root.has("items")) return;
        JsonArray itemsArray = root.getAsJsonArray("items");

        allItems.removeIf(BindableItem::isCustom);

        for (JsonElement elem : itemsArray) {
            if (!elem.isJsonObject()) continue;
            JsonObject itemObj = elem.getAsJsonObject();

            String id = itemObj.has("id") ? itemObj.get("id").getAsString() : "";
            boolean isCustom = itemObj.has("custom") && itemObj.get("custom").getAsBoolean();

            BindableItem target = null;
            for (BindableItem existing : allItems) {
                if (existing.getId().equals(id)) {
                    target = existing;
                    break;
                }
            }

            if (target == null && isCustom) {
                String name = itemObj.has("name") ? itemObj.get("name").getAsString() : "Custom";
                String itemKey = itemObj.has("item") ? itemObj.get("item").getAsString() : "";

                Item foundItem = Items.AIR;
                for (Item it : BuiltInRegistries.ITEM) {
                    if (BuiltInRegistries.ITEM.getKey(it).toString().equalsIgnoreCase(itemKey)) {
                        foundItem = it;
                        break;
                    }
                }

                BindSetting bind = new BindSetting(name);
                target = new BindableItem(id, name, foundItem, "Кастом", bind);
                allItems.add(target);
            }

            if (target != null) {
                if (itemObj.has("tagOrId")) {
                    target.setCustomTagOrId(itemObj.get("tagOrId").getAsString());
                }
                if (itemObj.has("nameMatch")) {
                    target.setCustomNameMatch(itemObj.get("nameMatch").getAsString());
                }
                if (itemObj.has("action")) {
                    try {
                        target.setAction(ItemAction.valueOf(itemObj.get("action").getAsString()));
                    } catch (Exception ignored) {
                        target.setAction(ItemAction.USE);
                    }
                }
                if (itemObj.has("bind") && target.getBind() != null) {
                    JsonElement bindElem = itemObj.get("bind");
                    if (bindElem.isJsonArray()) {
                        List<Integer> binds = new ArrayList<>();
                        for (JsonElement be : bindElem.getAsJsonArray()) {
                            binds.add(be.getAsInt());
                        }
                        target.getBind().setValue(binds);
                    } else if (bindElem.isJsonPrimitive()) {
                        target.getBind().setSingle(bindElem.getAsInt());
                    }
                }
            }
        }
    }

    public boolean checkAndCancelCommand(String rawCommand) {
        if (!isEnabled() || !helpPvp.getValue() || !isInPvP()) {
            return false;
        }
        if (!isBlockedCommand(rawCommand)) {
            return false;
        }

        long now = System.currentTimeMillis();
        String cmd = rawCommand.trim().toLowerCase();
        if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();

        if (cmd.equals(lastPvpCommand) && (now - lastCommandPromptTime < 5000L)) {
            lastPvpCommand = "";
            lastCommandPromptTime = 0L;
            return false;
        }

        lastPvpCommand = cmd;
        lastCommandPromptTime = now;
        ChatUtil.error("Вы в ПВП Семпайчик /" + cmd + " еще раз напишите <_>");
        return true;
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (event.getTarget() instanceof Player) {
            tagPvP();
        }

        if (shouldCancelAttack(event.getTarget())) {
            event.cancel();
        }
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (!inGame() || player() == null) return;
        if (event.getPacket() instanceof ClientboundContainerSetContentPacket packet && !InventoryUtil.savedItems.isEmpty()) {
            if (InventoryUtil.desyncCounter >= 2.0F) {
                InventoryUtil.savedItems = NonNullList.withSize(36, ItemStack.EMPTY);
                return;
            }

            int matches = 0;
            for (int i = 0; i < 36; i++) {
                int value = i + 9;
                if (value < packet.items().size()) {
                    ItemStack serverItem = packet.items().get(value);
                    int targetIndex = value >= 36 ? value - 36 : value;
                    if (targetIndex < InventoryUtil.savedItems.size() && serverItem.getItem().equals(InventoryUtil.savedItems.get(targetIndex).getItem())) {
                        matches++;
                    }
                }
            }

            ItemStack lastItem = packet.items().isEmpty() ? ItemStack.EMPTY : packet.items().getLast();
            boolean matchesLast = this.lastUsedItem != Items.AIR && lastItem.is(this.lastUsedItem);

            if (matches >= 36 || (matches >= 34 && (matchesLast || InventoryUtil.desyncCounter == 0.0F))) {
                if (matches >= 36 || (matches >= 34 && InventoryUtil.desyncCounter == 0.0F && !matchesLast)) {
                    InventoryUtil.desyncCounter++;
                }
                event.cancel();
            }
        }

        if (event.getPacket() instanceof ClientboundContainerSetSlotPacket packet
                && InventoryUtil.desyncCounter == 0.0F
                && this.lastUsedItem != Items.AIR
                && packet.getItem().is(this.lastUsedItem)) {
            event.cancel();
        }

        if (!isEnabled() && rps.get()) return;

        if (event.getPacket() instanceof ClientboundSetActionBarTextPacket packet) {
            if (isPvpText(cleanText(packet.text().getString()))) {
                tagPvP();
            }
        } else if (event.getPacket() instanceof ClientboundSystemChatPacket packet) {
            if (packet.overlay() && isPvpText(cleanText(packet.content().getString()))) {
                tagPvP();
            }
        }

        if (mc.player != null) {
            if (event.getPacket() instanceof ClientboundResourcePackPushPacket) {
                NetworkUtils.sendSilentPacket(new ServerboundResourcePackPacket(mc.player.getUUID(), Action.ACCEPTED));
                NetworkUtils.sendSilentPacket(new ServerboundResourcePackPacket(mc.player.getUUID(), Action.DOWNLOADED));
                NetworkUtils.sendSilentPacket(new ServerboundResourcePackPacket(mc.player.getUUID(), Action.SUCCESSFULLY_LOADED));
                event.cancel();
            }
        }
    }
}