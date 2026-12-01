package cr7.mentality.kitty.display.mainmenu.tabs;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.PanelLapState;
import cr7.mentality.kitty.display.mainmenu.popup.ColorPickerModal;
import cr7.mentality.kitty.display.mainmenu.popup.SwapSettingsModal;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.SettingRenderer;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class SettingsTab extends PanelTab {

    public static SettingsTab INSTANCE;

    private static final List<SettingsTab> INSTANCES = new CopyOnWriteArrayList<>();

    public final ModeSetting guiStyle = mode("GUI Style", Theme.getModePanel(), "Mode 1", "Mode 2", "Dropdown");
    public final ModeSetting colorMode = mode("Color Mode", Theme.getColorMode(), "1 Color", "2 Colors");
    public final SliderSetting gradientSpeed = slider("Gradient Speed", Theme.getGradientSpeed(), 0.2F, 3.0F, 0.1F).visible(() -> colorMode.is("2 Colors"));

    private final ColorSetting color1Proxy = new ColorSetting("Accent 1", Theme.getCustomColor1()) {
        @Override
        public void setValue(Integer val) {
            super.setValue(val);
            if (val != null) {
                Theme.setCustomColor1(val);
                Theme.setThemePreset("Custom");
            }
        }
    };

    private final ColorSetting color2Proxy = new ColorSetting("Accent 2", Theme.getCustomColor2()) {
        @Override
        public void setValue(Integer val) {
            super.setValue(val);
            if (val != null) {
                Theme.setCustomColor2(val);
                Theme.setThemePreset("Custom");
            }
        }
    };

    private String syncedTheme = "";

    public SettingsTab() {
        super(PanelLapState.Tab.SETTINGS, "Settings", IconUse.GEAR);
        INSTANCE = this;
        INSTANCES.add(this);
        this.syncedTheme = themeSnapshot();
    }

    public static void syncFromTheme() {
        for (SettingsTab tab : INSTANCES) {
            tab.pullFromTheme();
        }
    }

    private static String themeSnapshot() {
        return Theme.getModePanel() + "|" + Theme.getColorMode() + "|" + Theme.getGradientSpeed();
    }

    public void pullFromTheme() {
        guiStyle.setValue(Theme.getModePanel());
        colorMode.setValue(Theme.getColorMode());
        gradientSpeed.setValue(Theme.getGradientSpeed());
        this.syncedTheme = themeSnapshot();
    }

    private void syncIfThemeChanged() {
        String current = themeSnapshot();
        if (!current.equals(this.syncedTheme)) {
            pullFromTheme();
            this.syncedTheme = current;
        }
    }


    @Override
    public void open(PanelLapState state) {
        state.openSettingsTab();
    }

    private void applySettingsToTheme() {
        if (!guiStyle.getValue().equalsIgnoreCase(Theme.getModePanel())) {
            Theme.setCsGuiMode(guiStyle.getValue());
        }
        if (!colorMode.getValue().equalsIgnoreCase(Theme.getColorMode())) {
            Theme.setColorMode(colorMode.getValue());
        }
        if (Math.abs(gradientSpeed.getValue() - Theme.getGradientSpeed()) > 0.01F) {
            Theme.setGradientSpeed(gradientSpeed.getValue());
        }
        this.syncedTheme = themeSnapshot();
    }

    @Override
    public void render(PanelLapState state, float x, float y, float width, float height, int mouseX, int mouseY, float alpha) {
        syncIfThemeChanged();
        applySettingsToTheme();

        float currentScroll = state.getScrollOffset();
        float curY = y - currentScroll;

        float gearSize = 16.0F;
        float gearX = x + width - gearSize - 2.0F;
        float gearY = curY - 1.0F;
        boolean gearHover = mouseX >= gearX && mouseX <= gearX + gearSize && mouseY >= gearY && mouseY <= gearY + gearSize;
        Render2D.drawRoundedRect(gearX, gearY, gearSize, gearSize, 3.5F, ColorUtil.multiplyAlpha(gearHover ? Theme.getAccentColor() : 0x40161822, alpha));
        Fonts.drawIcon(IconUse.GEAR, gearX + 3.5F, gearY + 3.5F, 9.0F, ColorUtil.multiplyAlpha(gearHover ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
        curY += 20.0F;

        for (SettingRenderer<?> renderer : settingRenderers) {
            renderer.updateVisibility();
            float itemH = renderer.getHeight();
            if (itemH > 0.01F) {
                renderer.render(x + 2.0F, curY, width - 4.0F, itemH, mouseX, mouseY, alpha);
                curY += itemH + 2.0F;
            }
        }

        curY += 4.0F;
        Fonts.drawString(Fonts.SF_MEDIUM, Localization.get("Themes"), x + 2.0F, curY + 1.0F, 9.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        curY += 15.0F;

        float gap = 6.0F;
        float cardW = (width - gap - 4.0F) / 2.0F;
        float cardH = 46.0F;

        String[] themes = Theme.PRESETS;
        double time = System.currentTimeMillis() / 650.0;
        boolean is2Colors = Theme.getColorMode().equals("2 Colors");

        for (int i = 0; i < themes.length; i++) {
            String theme = themes[i];
            float cx = x + 2.0F + ((i % 2) * (cardW + gap));
            float cy = curY + ((i / 2) * (cardH + gap));

            boolean selected = Theme.getThemePreset().equalsIgnoreCase(theme);
            int cA1 = Theme.getPresetColor1(theme);
            int cA2 = Theme.getPresetColor2(theme);

            Render2D.drawRoundedRect(cx, cy, cardW, cardH, 4.0F, ColorUtil.multiplyAlpha(selected ? 0xFF141622 : 0xFF0E0F15, alpha));

            float shineFactor = (float) ((Math.sin(time + (i * 1.5)) + 1.0) / 2.0);
            int shineCol1 = ColorUtil.lerp(cA1, cA2, shineFactor);
            int shineCol2 = ColorUtil.lerp(cA2, cA1, shineFactor);

            Render2D.drawGradientRound(cx + 3.0F, cy + 0.8F, cardW - 6.0F, 1.8F, 1.0F,
                    ColorUtil.multiplyAlpha(shineCol1, alpha * 0.90F),
                    ColorUtil.multiplyAlpha(shineCol2, alpha * 0.90F),
                    ColorUtil.multiplyAlpha(shineCol2, alpha * 0.90F),
                    ColorUtil.multiplyAlpha(shineCol1, alpha * 0.90F));

            Fonts.drawString(Fonts.SF_MEDIUM, theme, cx + 8.0F, cy + 8.5F, 9.5F, ColorUtil.multiplyAlpha(selected ? ColorUtil.WHITE : Theme.TEXT_MAIN, alpha));
            String sub = theme.equals("Custom") ? Localization.get("Click colors to edit") : Localization.get("Preset");
            Fonts.drawString(Fonts.SF_MEDIUM, sub, cx + 8.0F, cy + 19.5F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha * 0.85F));

            float barX = cx + 8.0F;
            float barY = cy + cardH - 11.5F;
            float barW = cardW - 16.0F;
            float barH = 5.0F;

            if (is2Colors) {
                float pillGap = 3.5F;
                float halfW = (barW - pillGap) / 2.0F;
                Render2D.drawRoundedRect(barX, barY, halfW, barH, 1.5F, ColorUtil.multiplyAlpha(cA1, alpha));
                Render2D.drawRoundedRect(barX + halfW + pillGap, barY, halfW, barH, 1.5F, ColorUtil.multiplyAlpha(cA2, alpha));
            } else {
                Render2D.drawRoundedRect(barX, barY, barW, barH, 1.5F, ColorUtil.multiplyAlpha(cA1, alpha));
            }
        }

        int themeRows = (themes.length + 1) / 2;
        curY += (cardH * themeRows) + (gap * (themeRows - 1)) + 10.0F;

        float totalH = (curY + currentScroll) - y;
        state.setMaxScroll(Math.max(0.0F, totalH - height + 10.0F));
    }

    @Override
    public boolean mouseClicked(PanelLapState state, float x, float y, float width, float height, int mouseX, int mouseY, int button) {
        float curY = y - state.getScrollOffset();

        float gearSize = 16.0F;
        float gearX = x + width - gearSize - 2.0F;
        float gearY = curY - 1.0F;
        if (mouseX >= gearX && mouseX <= gearX + gearSize && mouseY >= gearY && mouseY <= gearY + gearSize) {
            state.openModal(new SwapSettingsModal());
            return true;
        }
        curY += 20.0F;

        for (SettingRenderer<?> renderer : settingRenderers) {
            float itemH = renderer.getHeight();
            if (itemH > 0.01F) {
                if (mouseY >= curY && mouseY <= curY + itemH && mouseY >= y && mouseY <= y + height) {
                    renderer.mouseClicked(mouseX, mouseY, button);
                    applySettingsToTheme();
                    return true;
                }
                curY += itemH + 2.0F;
            }
        }

        curY += 4.0F;
        curY += 15.0F;
        float gap = 6.0F;
        float cardW = (width - gap - 4.0F) / 2.0F;
        float cardH = 46.0F;
        String[] themes = Theme.PRESETS;
        boolean is2Colors = Theme.getColorMode().equals("2 Colors");

        for (int i = 0; i < themes.length; i++) {
            String theme = themes[i];
            float cx = x + 2.0F + ((i % 2) * (cardW + gap));
            float cy = curY + ((i / 2) * (cardH + gap));

            if (mouseX >= cx && mouseX <= cx + cardW && mouseY >= cy && mouseY <= cy + cardH) {
                float barX = cx + 8.0F;
                float barY = cy + cardH - 11.5F;
                float barW = cardW - 16.0F;
                float barH = 5.0F;

                if (theme.equals("Custom")) {
                    Theme.setThemePreset("Custom");
                    if (mouseY >= barY - 3.0F && mouseY <= barY + barH + 3.0F && mouseX >= barX && mouseX <= barX + barW) {
                        if (is2Colors) {
                            float pillGap = 3.5F;
                            float halfW = (barW - pillGap) / 2.0F;
                            if (mouseX <= barX + halfW) {
                                color1Proxy.setValue(Theme.getCustomColor1());
                                state.openModal(new ColorPickerModal(color1Proxy, (float) mouseX, (float) mouseY));
                            } else if (mouseX >= barX + halfW + pillGap) {
                                color2Proxy.setValue(Theme.getCustomColor2());
                                state.openModal(new ColorPickerModal(color2Proxy, (float) mouseX, (float) mouseY));
                            }
                        } else {
                            color1Proxy.setValue(Theme.getCustomColor1());
                            state.openModal(new ColorPickerModal(color1Proxy, (float) mouseX, (float) mouseY));
                        }
                    }
                    return true;
                }

                Theme.applyPreset(theme);
                return true;
            }
        }
        return false;
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        applySettingsToTheme();
    }
}