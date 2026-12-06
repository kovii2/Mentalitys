package cr7.mentality.kitty.display.kidscry2day;

import cr7.mentality.kitty.display.mainmenu.PanelPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.enjoy.mixin.accessor.GuiGraphicsExtractorAccessor;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

public final class Fallings {

    public static boolean rendering = false;
    public static boolean screenActive = false;
    public static boolean allowVanilla = false;
    public static boolean useVanilla = false;

    private static final float CHECKBOX = 10.5F;
    private static final float TEXT_SIZE = 8.5F;
    private static final float VALUE_SIZE = 7.5F;

    private static final Map<Object, Animation> HOVER = new WeakHashMap<>();
    private static String onText;
    private static String offText;

    private Fallings() {
    }


    public static void drawBackdrop(GuiGraphicsExtractor graphics, int width, int height) {
        if (graphics == null || width <= 0 || height <= 0) return;

        int accent = Theme.getAccentColor();
        begin(graphics);
        try {
            Render2D.drawBlur(0.0F, 0.0F, width, height, 0.0F, PanelPalette.BACKDROP_TINT, 1.0F);
            Render2D.drawGradientRound(0, 0, width, height, 0.0F,
                    PanelPalette.BACKDROP_TOP, PanelPalette.BACKDROP_TOP,
                    PanelPalette.BACKDROP_BOT, PanelPalette.BACKDROP_BOT);
            Render2D.drawGradientRound(0, -height * 0.3F, width, height * 0.7F, 0.0F,
                    ColorUtil.multiplyAlpha(accent, 0.035F), ColorUtil.multiplyAlpha(accent, 0.035F), 0, 0);
        } finally {
            end();
        }
    }


    public static boolean shouldStyle(AbstractWidget widget) {
        if (!rendering || widget == null) return false;
        if (!widget.visible) return false;
        return widget.getWidth() >= 40 && widget.getHeight() >= 14;
    }

    public static void drawButton(GuiGraphicsExtractor graphics, AbstractWidget widget) {
        if (widget instanceof CycleButton<?> cycle && drawSegments(graphics, cycle)) return;

        String raw = widget.getMessage().getString();
        int x = widget.getX();
        int y = widget.getY();
        int w = widget.getWidth();
        int h = widget.getHeight();
        boolean active = widget.active;
        float hover = hoverProgress(widget, widget.isHovered() && active);

        int sep = raw.lastIndexOf(": ");
        String name = sep > 0 ? raw.substring(0, sep) : raw;
        String value = sep > 0 ? raw.substring(sep + 2) : null;
        boolean toggle = value != null && isToggleValue(value);

        begin(graphics);
        try {
            drawPlate(x, y, w, h, active, hover);

            if (toggle) {
                String label = Fonts.SF_MEDIUM.trimToWidth(name, w - 28.0F, TEXT_SIZE);
                Fonts.drawString(Fonts.SF_MEDIUM, label, x + 7.0F, y + (h - TEXT_SIZE) / 2.0F + 0.4F, TEXT_SIZE,
                        active ? PanelPalette.TEXT_MAIN : PanelPalette.TEXT_MUTED);
                drawCheckbox(x + w - 7.0F - CHECKBOX, y + (h - CHECKBOX) / 2.0F, isOn(value), hover);
            } else if (value != null) {
                float valueW = Fonts.SF_MEDIUM.getWidth(value, VALUE_SIZE);
                String label = Fonts.SF_MEDIUM.trimToWidth(name, w - 16.0F - valueW - 6.0F, TEXT_SIZE);
                Fonts.drawString(Fonts.SF_MEDIUM, label, x + 7.0F, y + (h - TEXT_SIZE) / 2.0F + 0.4F, TEXT_SIZE,
                        active ? PanelPalette.TEXT_MAIN : PanelPalette.TEXT_MUTED);
                Fonts.drawString(Fonts.SF_MEDIUM, value, x + w - 8.0F - valueW, y + (h - VALUE_SIZE) / 2.0F + 0.6F,
                        VALUE_SIZE, ColorUtil.multiplyAlpha(Theme.getAccentColor(), active ? 0.95F : 0.45F));
            } else {
                String label = Fonts.SF_MEDIUM.trimToWidth(name, w - 14.0F, TEXT_SIZE);
                Fonts.drawCenteredString(Fonts.SF_MEDIUM, label, x + w / 2.0F, y + (h - TEXT_SIZE) / 2.0F + 0.4F,
                        TEXT_SIZE, active ? PanelPalette.TEXT_MAIN : PanelPalette.TEXT_MUTED);
            }
        } finally {
            end();
        }
    }


    public static boolean hasSegments(AbstractWidget widget) {
        if (!(widget instanceof CycleButton<?> cycle)) return false;
        List<?> values = cycleValues(cycle);
        return values.size() >= 2 && values.size() <= 4 && !(values.get(0) instanceof Boolean);
    }

    private static boolean drawSegments(GuiGraphicsExtractor graphics, CycleButton<?> cycle) {
        if (!hasSegments(cycle)) return false;

        List<?> values = cycleValues(cycle);
        if (values.isEmpty()) return false;

        String raw = cycle.getMessage().getString();
        int sep = raw.lastIndexOf(": ");
        String name = sep > 0 ? raw.substring(0, sep) : raw;

        int x = cycle.getX();
        int y = cycle.getY();
        int w = cycle.getWidth();
        int h = cycle.getHeight();
        boolean active = cycle.active;
        Object current = cycle.getValue();

        float left = segmentLeft(cycle);
        float segW = segmentWidth(cycle, values.size());

        begin(graphics);
        try {
            drawPlate(x, y, w, h, active, 0.0F);

            String label = Fonts.SF_MEDIUM.trimToWidth(name, left - x - 8.0F, TEXT_SIZE);
            Fonts.drawString(Fonts.SF_MEDIUM, label, x + 7.0F, y + (h - TEXT_SIZE) / 2.0F + 0.4F, TEXT_SIZE,
                    active ? PanelPalette.TEXT_MAIN : PanelPalette.TEXT_MUTED);

            for (int i = 0; i < values.size(); i++) {
                Object value = values.get(i);
                boolean selected = value == current || (value != null && value.equals(current));
                float sx = left + i * (segW + 2.5F);
                int cell = selected
                        ? ColorUtil.multiplyAlpha(Theme.getAccentColor(), active ? 0.92F : 0.4F)
                        : ColorUtil.multiplyAlpha(PanelPalette.CELL, active ? 1.0F : 0.6F);
                Render2D.drawRoundedRect(sx, y + 3.5F, segW, h - 7.0F, 3.0F, cell);

                String text = Fonts.SF_MEDIUM.trimToWidth(cycleLabel(cycle, value), segW - 4.0F, 7.2F);
                Fonts.drawCenteredString(Fonts.SF_MEDIUM, text, sx + segW / 2.0F, y + (h - 7.2F) / 2.0F + 0.5F,
                        7.2F, selected ? 0xFF0B0C11 : PanelPalette.TEXT_MUTED);
            }
        } finally {
            end();
        }
        return true;
    }

    public static boolean handleSegmentClick(AbstractWidget widget, double mouseX, double mouseY) {
        if (!screenActive || !(widget instanceof CycleButton<?> cycle) || !hasSegments(cycle)) return false;
        if (!cycle.active || !cycle.visible) return false;
        if (mouseY < cycle.getY() + 2 || mouseY > cycle.getY() + cycle.getHeight() - 2) return false;

        List<?> values = cycleValues(cycle);
        float left = segmentLeft(cycle);
        float segW = segmentWidth(cycle, values.size());

        for (int i = 0; i < values.size(); i++) {
            float sx = left + i * (segW + 2.5F);
            if (mouseX >= sx && mouseX <= sx + segW) {
                setCycleValue(cycle, values.get(i));
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                return true;
            }
        }
        return false;
    }

    private static float segmentLeft(AbstractWidget widget) {
        return widget.getX() + Math.min(widget.getWidth() * 0.45F, 130.0F);
    }

    private static float segmentWidth(AbstractWidget widget, int count) {
        float area = widget.getX() + widget.getWidth() - 6.0F - segmentLeft(widget);
        return Math.max(12.0F, (area - 2.5F * (count - 1)) / count);
    }

    private static List<?> cycleValues(CycleButton<?> cycle) {
        try {
            CycleButton.ValueListSupplier<?> supplier = ((cr7.mentality.enjoy.mixin.accessor.CycleButtonAccessor) cycle).mentality$values();
            if (supplier == null) return List.of();
            List<?> values = supplier.getSelectedList();
            return values == null ? List.of() : values;
        } catch (Throwable ignored) {
            return List.of();
        }
    }

    private static String cycleLabel(CycleButton<?> cycle, Object value) {
        try {
            Function<Object, Component> stringifier = ((cr7.mentality.enjoy.mixin.accessor.CycleButtonAccessor) cycle).mentality$stringifier();
            if (stringifier != null) {
                Component component = stringifier.apply(value);
                if (component != null) return component.getString();
            }
        } catch (Throwable ignored) {
        }
        return String.valueOf(value);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void setCycleValue(CycleButton cycle, Object value) {
        cycle.setValue(value);
    }

    public static void drawSlider(GuiGraphicsExtractor graphics, AbstractWidget widget, double value) {
        String raw = widget.getMessage().getString();
        int x = widget.getX();
        int y = widget.getY();
        int w = widget.getWidth();
        int h = widget.getHeight();
        boolean active = widget.active;
        float hover = hoverProgress(widget, widget.isHovered() && active);

        int sep = raw.lastIndexOf(": ");
        String name = sep > 0 ? raw.substring(0, sep) : raw;
        String valueText = sep > 0 ? raw.substring(sep + 2) : "";

        begin(graphics);
        try {
            drawPlate(x, y, w, h, active, hover);

            float valueW = Fonts.SF_MEDIUM.getWidth(valueText, VALUE_SIZE);
            String label = Fonts.SF_MEDIUM.trimToWidth(name, w - 16.0F - valueW - 6.0F, TEXT_SIZE);
            Fonts.drawString(Fonts.SF_MEDIUM, label, x + 7.0F, y + 2.4F, TEXT_SIZE,
                    active ? PanelPalette.TEXT_MAIN : PanelPalette.TEXT_MUTED);
            Fonts.drawString(Fonts.SF_MEDIUM, valueText, x + w - 8.0F - valueW, y + 2.8F, VALUE_SIZE,
                    ColorUtil.multiplyAlpha(Theme.getAccentColor(), active ? 0.95F : 0.45F));

            float barX = x + 7.0F;
            float barY = y + h - 5.8F;
            float barW = w - 14.0F;
            float barH = 2.2F;
            float fill = barW * (float) Math.max(0.0D, Math.min(1.0D, value));

            Render2D.drawRoundedRect(barX, barY, barW, barH, barH / 2.0F, PanelPalette.TRACK_BG);

            int accent = Theme.getAccentColor();
            int tip = ColorUtil.lerp(accent, 0xFFFFFFFF, 0.28F);
            Render2D.drawGradientRound(barX, barY, Math.max(fill, barH), barH, barH / 2.0F, accent, tip, tip, accent);

            float knobX = barX + fill;
            float knobY = barY + barH / 2.0F;
            Render2D.drawCircle(knobX, knobY, 3.2F, ColorUtil.multiplyAlpha(accent, 0.20F));
            Render2D.drawCircle(knobX, knobY, 2.0F, PanelPalette.KNOB_COLOR);
        } finally {
            end();
        }
    }

    public static void drawPill(float x, float y, float w, float h, float hover, boolean active) {
        int base = active ? PanelPalette.PANEL_BASE : PanelPalette.PANEL_OFF;
        int bg = ColorUtil.lerp(base, ColorUtil.withAlpha(Theme.getAccentColor(), 70), hover * 0.85F);
        Render2D.drawRoundedRect(x, y, w, h, 3.5F, bg);
    }

    public static void drawCheckbox(float x, float y, boolean on, float hover) {
        drawCheckbox(x, y, CHECKBOX, on, hover);
    }

    public static void drawCheckbox(float x, float y, float size, boolean on, float hover) {
        float radius = 2.5F;
        if (on) {
            Render2D.drawRoundedRect(x, y, size, size, radius,
                    ColorUtil.lerp(Theme.getAccentColor(), 0xFFFFFFFF, 0.08F));
            float glyph = size - 3.2F;
            Fonts.drawIcon(IconUse.CHECK_V2, x + (size - glyph) / 2.0F, y + (size - glyph) / 2.0F + 0.2F,
                    glyph, PanelPalette.CHECKBOX_ACTIVE_ICON);
        } else {
            Render2D.drawRoundedRect(x, y, size, size, radius,
                    ColorUtil.lerp(PanelPalette.CELL, 0x33FFFFFF, hover));
        }
    }

    private static void drawPlate(int x, int y, int w, int h, boolean active, float hover) {
        int base = active ? PanelPalette.PANEL_BASE : PanelPalette.PANEL_OFF;
        int bg = ColorUtil.lerp(base, ColorUtil.withAlpha(Theme.getAccentColor(), 55), hover * 0.9F);
        Render2D.drawRoundedRect(x, y, w, h, 3.5F, bg);
    }

    public static float hoverProgress(Object key, boolean hovered) {
        Animation anim = HOVER.computeIfAbsent(key, ignored -> new Animation(0.0F, 0.16F));
        anim.setTarget(hovered ? 1.0F : 0.0F);
        anim.update();
        return anim.getValue();
    }

    private static boolean isToggleValue(String value) {
        return value.equalsIgnoreCase(onLabel()) || value.equalsIgnoreCase(offLabel())
                || value.equalsIgnoreCase("on") || value.equalsIgnoreCase("off")
                || value.equalsIgnoreCase("вкл") || value.equalsIgnoreCase("выкл");
    }

    private static boolean isOn(String value) {
        return value.equalsIgnoreCase(onLabel())
                || value.equalsIgnoreCase("on")
                || value.equalsIgnoreCase("вкл");
    }

    private static String onLabel() {
        if (onText == null) {
            try {
                onText = Component.translatable("options.on").getString();
            } catch (Throwable ignored) {
                onText = "ON";
            }
        }
        return onText;
    }

    private static String offLabel() {
        if (offText == null) {
            try {
                offText = Component.translatable("options.off").getString();
            } catch (Throwable ignored) {
                offText = "OFF";
            }
        }
        return offText;
    }


    public static void begin(GuiGraphicsExtractor graphics) {
        RenderExtend.enter2D(null, graphics, null);
        Render2DUtil.beginFrame();
        try {
            GuiGraphicsExtractorAccessor accessor = (GuiGraphicsExtractorAccessor) graphics;
            GuiGraphicsExtractor.ScissorStack stack = accessor.mentality$scissorStack();
            ScreenRectangle rect = stack != null ? stack.peek() : null;
            if (rect != null && rect.width() > 0 && rect.height() > 0) {
                Render2DUtil.pushScissor(rect.left(), rect.top(), rect.width(), rect.height());
            }
        } catch (Throwable ignored) {
        }
    }

    public static void end() {
        Render2DUtil.flush();
        RenderExtend.exit2D();
    }
}