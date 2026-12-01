package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.chat.ChatAnimationUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.BossEvent;
import net.minecraft.world.food.FoodData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BetterMinecraft extends Module {

    public static BetterMinecraft INSTANCE;

    private static final Identifier FOOD_EMPTY_SPRITE = Identifier.withDefaultNamespace("hud/food_empty");
    private static final Identifier FOOD_HALF_SPRITE  = Identifier.withDefaultNamespace("hud/food_half");
    private static final Identifier FOOD_FULL_SPRITE  = Identifier.withDefaultNamespace("hud/food_full");

    public final MultiModeSetting modes = multiMode("Mode", "Chat", "BossBar", "Ф6", "Насыщенность");

    public final MultiModeSetting animations = multiMode("Анимации", "Чат", "Таб", "Инвентарь");

    public final CheckBox adaptiveChat = checkbox("Адаптивный чат", true).visible(() -> modes.isEnabled("Chat"));
    public final CheckBox keepChat = checkbox("Сохранять чат", true).visible(() -> modes.isEnabled("Chat"));
    public final SliderSetting chatDistance = slider("Сдвиг сообщений", 12.0F, 0.0F, 40.0F, 1.0F)
            .visible(() -> modes.isEnabled("Chat") && isChatAnimation());
    public final SliderSetting animSpeed = slider("Speed Animation", 250.0F, 100.0F, 600.0F, 10);

    public final CheckBox kinematicCamera = checkbox("Пьян Ф5", false).visible(() -> modes.isEnabled("Ф6"));

    private float tabAnimation = 0.0F;
    private boolean tabKeyPressed = false;
    private float invAnimation = 0.0F;
    private long lastAnimTime = System.currentTimeMillis();

    private final Map<UUID, Float> bossBarAnimations = new HashMap<>();
    public Map<UUID, LerpingBossEvent> evnts = null;

    public BetterMinecraft() {
        super("BetterMinecraft", "Прикольно меняет некие вещи в майне", Category.UTILITY);
        sub("Misc");
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        ChatAnimationUtil.reset();
        tabAnimation = 0.0F;
        tabKeyPressed = false;
        invAnimation = 0.0F;
        lastAnimTime = System.currentTimeMillis();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        ChatAnimationUtil.reset();
        tabAnimation = 0.0F;
        tabKeyPressed = false;
        invAnimation = 0.0F;
    }


    public boolean isAdaptiveChat() {
        return isEnabled() && modes.isEnabled("Chat") && adaptiveChat.getValue();
    }

    public boolean isKeepChat() {
        return isEnabled() && modes.isEnabled("Chat") && keepChat.getValue();
    }

    public boolean isChatAnimation() {
        return isEnabled() && animations.isEnabled("Чат");
    }

    public boolean isTabAnimation() {
        return isEnabled() && animations.isEnabled("Таб");
    }

    public boolean isInvAnimation() {
        return isEnabled() && animations.isEnabled("Инвентарь");
    }

    public float getChatDistance() {
        return chatDistance.getValue().floatValue();
    }

    public float getAnimSpeed() {
        return animSpeed.getValue().floatValue();
    }


    public void setTabKeyPressed(boolean pressed) {
        this.tabKeyPressed = pressed;
    }

    public float getTabAnimation() {
        return this.tabAnimation;
    }

    public void resetInvAnimation() {
        this.invAnimation = 0.0F;
        this.lastAnimTime = System.currentTimeMillis();
    }


    public float getTabOffsetY(float maxOffset) {
        if (!isTabAnimation()) return 0.0F;
        float ease = 1.0F - (float) Math.pow(1.0F - tabAnimation, 3.0);
        return -(1.0F - ease) * maxOffset;
    }

    public float getInvScale() {
        if (!isInvAnimation()) return 1.0F;
        float ease = 1.0F - (float) Math.pow(1.0F - invAnimation, 3.0);
        return 0.85F + (0.15F * ease);
    }

    public void updateAnimations() {
        long now = System.currentTimeMillis();
        float delta = (now - lastAnimTime) / 1000.0F;
        lastAnimTime = now;
        delta = Math.max(0.001F, Math.min(0.05F, delta));

        float speedMultiplier = (animSpeed.getValue().floatValue() / 100.0F) * 6.0F;

        if (tabKeyPressed && isTabAnimation()) {
            tabAnimation += (1.0F - tabAnimation) * Math.min(1.0F, delta * speedMultiplier);
            if (tabAnimation > 0.999F) tabAnimation = 1.0F;
        } else {
            tabAnimation += (0.0F - tabAnimation) * Math.min(1.0F, delta * speedMultiplier * 1.3F);
            if (tabAnimation < 0.005F) tabAnimation = 0.0F;
        }

        if (screen() != null && isInvAnimation()) {
            invAnimation += (1.0F - invAnimation) * Math.min(1.0F, delta * speedMultiplier);
            if (invAnimation > 0.999F) invAnimation = 1.0F;
        } else {
            invAnimation += (0.0F - invAnimation) * Math.min(1.0F, delta * speedMultiplier * 1.3F);
            if (invAnimation < 0.005F) invAnimation = 0.0F;
        }
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        updateAnimations();

        renderSaturation(event.getGuiGraphicsExtractor());
        if (evnts != null && !evnts.isEmpty()) {
            renderBossBars(evnts);
        }
    }

    public void renderSaturation(GuiGraphicsExtractor extractor) {
        if (!isEnabled() || !modes.isEnabled("Насыщенность") || mc.player == null) return;
        if (mc.player.isCreative() || mc.player.isSpectator()) return;

        if (extractor == null) {
            extractor = RenderExtend.currentGuiGraphicsExtractor();
            if (extractor == null) return;
        }

        FoodData foodData = mc.player.getFoodData();
        float saturation = foodData.getSaturationLevel();

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        int right = screenWidth / 2 + 91;
        int y = screenHeight - 49;

        if (mc.player.getAirSupply() < mc.player.getMaxAirSupply()) {
            y -= 10;
        }

        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - 9;
            extractor.blitSprite(RenderPipelines.GUI_TEXTURED, FOOD_EMPTY_SPRITE, x, y, 9, 9);
            float satForSlot = saturation - (i * 2);

            if (satForSlot >= 1.8F) {
                extractor.blitSprite(RenderPipelines.GUI_TEXTURED, FOOD_FULL_SPRITE, x, y, 9, 9);
            } else if (satForSlot > 0.1F) {
                extractor.blitSprite(RenderPipelines.GUI_TEXTURED, FOOD_HALF_SPRITE, x, y, 9, 9);
            }
        }
    }

    public void renderBossBars(Map<UUID, LerpingBossEvent> events) {
        if (!isEnabled() || !modes.isEnabled("BossBar") || events == null || events.isEmpty()) return;

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        float currentY = 12;

        for (Map.Entry<UUID, LerpingBossEvent> entry : events.entrySet()) {
            LerpingBossEvent bossEvent = entry.getValue();
            UUID id = entry.getKey();

            float targetProgress = bossEvent.getProgress();
            float currentProgress = bossBarAnimations.getOrDefault(id, targetProgress);
            currentProgress = currentProgress + (targetProgress - currentProgress) * 0.15F;
            bossBarAnimations.put(id, currentProgress);

            String name = bossEvent.getName().getString();
            float fontSize = 7;
            float nameW = Fonts.SF_MEDIUM.getWidth(name, fontSize);

            float barW = 160;
            float barH = 3;
            float islandW = Math.max(barW + 20, nameW + 24);
            float islandH = 24;

            float islandX = (screenWidth - islandW) / 2;
            float islandY = currentY;

            Render2D.drawBlur(islandX, islandY, islandW, islandH, 5, ColorUtil.multiplyAlpha(Theme.getAccentColor(), 0.2f), 1);

            Fonts.drawString(Fonts.SF_MEDIUM, name, (screenWidth - nameW) / 2, islandY + 3.5f, fontSize, Theme.TEXT_MAIN);

            float barX = (screenWidth - barW) / 2;
            float barY = islandY + 14;
            Render2D.drawRoundedRect(barX, barY, barW, barH, 2, 0x30FFFFFF);

            if (currentProgress > 0.005F) {
                float fillW = Math.max(barW * currentProgress, barH);
                int fillColor = getBossBarColor(bossEvent.getColor());
                Render2D.drawRoundedRect(barX, barY, fillW, barH, 2, fillColor);
            }

            currentY += islandH + 6;
            if (currentY >= mc.getWindow().getGuiScaledHeight() / 3f) break;
        }

        bossBarAnimations.keySet().retainAll(events.keySet());
    }

    private int getBossBarColor(BossEvent.BossBarColor color) {
        return switch (color) {
            case PINK -> 0xFFFF82AA;
            case BLUE -> 0xFF64B4FF;
            case RED -> 0xFFFF5555;
            case GREEN -> 0xFF64FF82;
            case YELLOW -> 0xFFFFE664;
            case PURPLE -> 0xFFB482FF;
            case WHITE -> 0xFFE6E6E6;
        };
    }
}