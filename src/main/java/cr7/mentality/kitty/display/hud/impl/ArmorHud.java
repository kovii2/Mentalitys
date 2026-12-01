package cr7.mentality.kitty.display.hud.impl;

import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;

public final class ArmorHud extends HudElement implements IMinecraft {

    private final ModeSetting orientation = mode("Orientation", "Horizontal", "Horizontal", "Vertical");
    private final ModeSetting shadowMode = mode("Shadow", "Theme", "Off", "Soft", "Theme", "Glow");

    private static final float CORNER_RADIUS = 5.5F;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    public ArmorHud() {
        super("armorhud", "Armor Hud", 10.0F, 160.0F, 84.0F, 33.0F);
    }



    private int getThemeShadowColor(float alphaMult) {
        int accent = Theme.getAccentColor();
        return switch (shadowMode.get()) {
            case "Soft" -> ColorUtil.withAlpha(Theme.SHADOW, (int) (65 * alphaMult));
            case "Theme" -> ColorUtil.withAlpha(accent, (int) (115 * alphaMult));
            case "Glow" -> ColorUtil.withAlpha(accent, (int) (175 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (shadowMode.get()) {
            case "Soft" -> 5.0F;
            case "Theme" -> 7.5F;
            case "Glow" -> 10.0F;
            default -> 0.0F;
        };
    }

    @Override
    public boolean shouldRender() {
        return enabled && mc.player != null;
    }

    @Override
    public void draw(Render2DEvent event) {
        if (mc.player == null) return;

        float slotSize = 16.0F;
        float gap = 3.5F;
        float padX = 5.0F;
        float padY = 4.0F;
        float textH = 7.0F;
        float textGap = 1.5F;

        boolean isHorizontal = orientation.is("Horizontal");

        float targetW, targetH;
        if (isHorizontal) {
            targetW = padX * 2.0F + (ARMOR_SLOTS.length * slotSize) + ((ARMOR_SLOTS.length - 1) * gap);
            targetH = padY * 2.0F + textH + textGap + slotSize;
        } else {
            targetW = padX * 2.0F + slotSize + 4.0F + 18.0F;
            targetH = padY * 2.0F + (ARMOR_SLOTS.length * slotSize) + ((ARMOR_SLOTS.length - 1) * gap);
        }

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();

        draggable.setSize(targetW, targetH, screenW, screenH);

        float x = getX();
        float y = getY();
        float width = getWidth();
        float height = getHeight();
        if (!shadowMode.is("Off")) {
            Render2D.drawShadow(x, y, width, height, CORNER_RADIUS, getShadowRadius(), getThemeShadowColor(1));
        }
        Render2D.drawBlur(x, y, width, height, CORNER_RADIUS, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), 1.0F);
        Render2D.drawGradientRound(x, y, width, height, CORNER_RADIUS, getThemeBgTop(), getThemeBgTop(), getThemeBgBottom(), getThemeBgBottom());

        if (isHorizontal) {
            drawHorizontal(event, slotSize, gap, padX, padY, textH, textGap);
        } else {
            drawVertical(event, slotSize, gap, padX, padY);
        }
    }

    private void drawHorizontal(Render2DEvent event, float slotSize, float gap, float padX, float padY, float textH, float textGap) {
        float x = getX();
        float y = getY();
        var extractor = event.getGuiGraphicsExtractor();

        float curX = x + padX;
        float textY = y + padY;
        float itemY = y + padY + textH + textGap;

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = mc.player.getItemBySlot(slot);
            Render2D.drawRoundedRect(curX, itemY, slotSize, slotSize, 3.0F, getSlotBg());

            if (stack.isEmpty()) {
                Fonts.drawCenteredIcon(IconUse.CROSS, curX + slotSize / 2.0F, itemY + 5.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, 0.55F));
            } else {
                if (stack.isDamageableItem()) {
                    int currentDura = stack.getMaxDamage() - stack.getDamageValue();
                    float percent = getDurabilityPercent(stack);
                    int duraColor = getDurabilityColor(percent);
                    String duraStr = String.valueOf(currentDura);
                    Fonts.drawCenteredString(Fonts.SF_MEDIUM, duraStr, curX + slotSize / 2.0F, textY, 6.0F, duraColor);
                }

                if (extractor != null) {
                    Render2DUtil.flush();
                    extractor.pose().pushMatrix();
                    extractor.pose().translate(curX, itemY);
                    extractor.item(stack, 0, 0);
                    extractor.pose().popMatrix();
                    Render2DUtil.flush();
                }
            }

            curX += slotSize + gap;
        }
    }

    private void drawVertical(Render2DEvent event, float slotSize, float gap, float padX, float padY) {
        float x = getX();
        float y = getY();
        var extractor = event.getGuiGraphicsExtractor();

        float itemX = x + padX;
        float curY = y + padY;

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = mc.player.getItemBySlot(slot);

            Render2D.drawRoundedRect(itemX, curY, slotSize, slotSize, 3.0F, getSlotBg());

            if (stack.isEmpty()) {
                Fonts.drawCenteredIcon(IconUse.CROSS, itemX + slotSize / 2.0F, curY + 5.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, 0.55F));
            } else {
                if (extractor != null) {
                    Render2DUtil.flush();
                    extractor.pose().pushMatrix();
                    extractor.pose().translate(itemX, curY);
                    extractor.item(stack, 0, 0);
                    extractor.pose().popMatrix();
                    Render2DUtil.flush();
                }

                if (stack.isDamageableItem()) {
                    int currentDura = stack.getMaxDamage() - stack.getDamageValue();
                    float percent = getDurabilityPercent(stack);
                    int duraColor = getDurabilityColor(percent);
                    String duraStr = String.valueOf(currentDura);
                    Fonts.drawString(Fonts.SF_MEDIUM, duraStr, itemX + slotSize + 3.5F, curY + slotSize / 2.0F - 3.0F, 6.5F, duraColor);
                }
            }

            curY += slotSize + gap;
        }
    }

    private float getDurabilityPercent(ItemStack stack) {
        if (!stack.isDamageableItem() || stack.getMaxDamage() == 0) return 1.0F;
        float max = stack.getMaxDamage();
        float current = max - stack.getDamageValue();
        return Math.max(0.0F, Math.min(1.0F, current / max));
    }

    private int getDurabilityColor(float percent) {
        if (percent >= 1.0F) return ColorUtil.rgba(120, 240, 120, 255);
        return ColorUtil.rgba(
                (int) (255 * (1.0F - percent)),
                (int) (225 * percent + 30),
                80,
                255
        );
    }
}