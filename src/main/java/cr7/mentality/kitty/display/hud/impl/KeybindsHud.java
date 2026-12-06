package cr7.mentality.kitty.display.hud.impl;

import cr7.mentality.kitty.module.settings.BindMode;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import net.minecraft.util.Mth;
import cr7.mentality.Client;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.display.mainmenu.PanelLapSuperimposition;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingBind;
import cr7.mentality.kitty.module.settings.SettingBindUtil;
import cr7.mentality.kitty.module.settings.impl.BindSetting;

import java.util.*;

public final class KeybindsHud extends HudElement implements IMinecraft {

    public enum ShadowMode implements EnumChoice {
        OFF("Off"), SOFT("Soft"), DARK("Dark"), GLOW("Glow");
        final String title;
        ShadowMode(String title) { this.title = title; }

        @Override
        public String getRenderName() {
            return title;
        }
    }

    public final EnumSetting<ShadowMode> s = enumSetting("Shadow", ShadowMode.DARK);

    private static final class DisplayKeybind {
        final String id;
        String name;
        String bind;
        Category category;
        final Animation anim = new Animation(0.0F, 0.22F);
        boolean active = true;
        boolean removed = false;

        DisplayKeybind(String id, String name, String bind, Category category, boolean active) {
            this.id = id;
            this.name = name;
            this.bind = bind;
            this.category = category;
            this.active = active;
            this.anim.setValue(0.0F);
            this.anim.setTarget(1.0F);
        }
    }

    private final List<DisplayKeybind> displayKeybinds = new ArrayList<>();

    private float animatedW = 76.0F;
    private float animatedH = 28.0F;

    public KeybindsHud() {
        super("keybinds", "Keybinds", 10.0F, 180.0F, 76.0F, 28.0F);
    }

    private int getShadowColor(float alphaMult) {
        return switch (s.get()) {
            case SOFT -> ColorUtil.rgba(0, 0, 0, (int) (90 * alphaMult));
            case DARK -> ColorUtil.rgba(0, 0, 0, (int) (165 * alphaMult));
            case GLOW -> ColorUtil.withAlpha(Theme.getAccentColor(), (int) (110 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (s.get()) {
            case SOFT -> 5.0F;
            case DARK -> 7.5F;
            case GLOW -> 10.0F;
            default -> 0.0F;
        };
    }

    @Override
    public boolean shouldRender() {
        if (!enabled) return false;

        updateKeybinds();

        return HudManager.getInstance().isDraggableScreenOpen() || hasVisibleKeybinds();
    }

    private boolean hasVisibleKeybinds() {
        for (DisplayKeybind k : displayKeybinds) {
            if (!k.removed || k.anim.getValue() > 0.01F) return true;
        }
        return false;
    }

    @Override
    public void draw(Render2DEvent event) {
        boolean inEdit = HudManager.getInstance().isDraggableScreenOpen();

        Iterator<DisplayKeybind> it = displayKeybinds.iterator();
        while (it.hasNext()) {
            DisplayKeybind k = it.next();
            k.anim.update();
            if (k.removed && k.anim.getValue() <= 0.005F) {
                it.remove();
            }
        }

        if (displayKeybinds.isEmpty() && !inEdit) return;

        float paddingX = 4.0F;
        float paddingTop = 2.5F;
        float paddingBottom = 2.8F;
        float rowH = 13.5F;
        float rowGap = 1.5F;
        float catIconSize = 6.8F;

        float maxBindW = 20.0F;
        for (DisplayKeybind c : displayKeybinds) {
            if (c.anim.getValue() > 0.02F) {
                float bw = Fonts.SF_MEDIUM.getWidth(c.bind, 6.8F);
                if (bw > maxBindW) maxBindW = bw;
            }
        }

        float maxW = 60.0F;
        float totalListH = 0.0F;
        int visibleCount = 0;

        for (DisplayKeybind entry : displayKeybinds) {
            float rowProg = entry.anim.getValue();
            if (rowProg <= 0.01F) continue;

            float nameW = Fonts.SF_MEDIUM.getWidth(entry.name, 6.8F);
            float rowW = catIconSize + 4.0F + nameW + 8.0F + maxBindW;
            if (rowW > maxW) maxW = rowW;

            totalListH += (rowH + rowGap) * rowProg;
            visibleCount++;
        }

        float targetW = Math.max(76.0F, maxW + paddingX * 2.0F);
        float targetH = Math.max(18.0F, paddingTop + paddingBottom + Math.max(0.0F, totalListH - (visibleCount > 0 ? rowGap : 0.0F)));

        this.animatedW = Mth.lerp(0.20F, this.animatedW, targetW);
        this.animatedH = Mth.lerp(0.20F, this.animatedH, targetH);

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();
        draggable.setSize(this.animatedW, this.animatedH, screenW, screenH);

        float x = getX();
        float y = getY();
        float w = getWidth();
        float h = getHeight();

        if (s.get() != ShadowMode.OFF) {
            Render2D.drawShadow(x, y, w, h, 6.0F, getShadowRadius(), getShadowColor(1.0F));
        }

        Render2D.drawBlur(x, y, w, h, 6.0F, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), 1.0F);

        Render2D.drawGradientRound(x, y, w, h, 6.0F, getThemeBgTop(), getThemeBgTop(), getThemeBgBottom(), getThemeBgBottom());

        float curY = y + paddingTop;
        int themeAccent = Theme.getAccentColor();

        for (DisplayKeybind entry : displayKeybinds) {
            float rowProg = entry.anim.getValue();
            if (rowProg <= 0.005F) continue;

            float currentRowH = rowH * rowProg;
            float rowAlpha = rowProg * rowProg;
            float slideX = (1.0F - rowProg) * -3.5F;

            float iconX = x + paddingX + slideX;
            float iconY = curY + (currentRowH - catIconSize) / 2.0F + 1.2F;
            IconUse catIcon = PanelLapSuperimposition.getCategoryIcon(entry.category);
            Fonts.drawIcon(catIcon, iconX, iconY, catIconSize, ColorUtil.multiplyAlpha(themeAccent, rowAlpha));

            float bindW = Fonts.SF_MEDIUM.getWidth(entry.bind, 6.8F);
            float bindX = x + w - paddingX - bindW;
            int themedTextCol = entry.active
                    ? ColorUtil.multiplyAlpha(themeAccent, rowAlpha)
                    : ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, rowAlpha);
            Fonts.drawString(Fonts.SF_MEDIUM, entry.bind, bindX, curY + (currentRowH - 6.8F) / 2.0F, 6.8F, themedTextCol);

            float nameX = iconX + catIconSize + 4.0F;
            float maxNameW = Math.max(10.0F, (bindX - 4.0F) - nameX);
            String trimmedName = Fonts.SF_MEDIUM.trimToWidth(entry.name, maxNameW, 6.8F);
            Fonts.drawString(Fonts.SF_MEDIUM, trimmedName, nameX, curY + (currentRowH - 6.8F) / 2.0F, 6.8F,
                    ColorUtil.multiplyAlpha(entry.active ? Theme.TEXT_MAIN : Theme.TEXT_MUTED, rowAlpha));

            curY += (rowH + rowGap) * rowProg;
        }
    }

    private void updateKeybinds() {
        if (Client.INSTANCE == null || Client.INSTANCE.moduleManager == null) return;

        for (DisplayKeybind k : displayKeybinds) {
            k.removed = true;
            k.anim.setTarget(0.0F);
        }

        for (Module m : Client.INSTANCE.moduleManager.getModules()) {
            if (!m.isEnabled() || m.isCosmetic()) continue;

            BindSetting bind = m.getBind();
            int moduleBindCount = bind == null || bind.isEmpty() ? 0 : bind.size();
            for (int i = 0; i < moduleBindCount; i++) {
                if (!bind.isVisibleAt(i)) continue;
                int code = bind.get(i);
                if (!BindSetting.isValidKey(code)) continue;

                String bindStr = KeyUtil.getKeyName(code);
                if (bindStr == null || bindStr.isEmpty() || bindStr.equalsIgnoreCase("NONE") || bindStr.equalsIgnoreCase("UNKNOWN")) {
                    continue;
                }

                bindStr = bindStr.replace("[", "").replace("]", "").trim();
                String id = m.getName() + "_" + code;

                addOrUpdateKeybind(id, m.getName(), bindStr, m.getCategory());
            }

            for (Setting<?> setting : m.getSettings()) {
                if (setting.isListHidden() || !setting.isVisible()) continue;
                SettingBind settingBind = setting.getBind();
                if (settingBind == null || settingBind.isEmpty()) continue;

                String settingName = Localization.get(setting.getName());

                for (int i = 0; i < settingBind.size(); i++) {
                    SettingBind.Entry entry = settingBind.get(i);
                    if (entry.getMode() == BindMode.TOGGLE && !SettingBindUtil.isActive(setting, entry.getValue())) continue;
                    int code = entry.getCode();
                    if (!BindSetting.isValidKey(code)) continue;

                    String settingBindStr = KeyUtil.getKeyName(code);
                    if (settingBindStr == null || settingBindStr.isEmpty()
                            || settingBindStr.equalsIgnoreCase("NONE") || settingBindStr.equalsIgnoreCase("UNKNOWN")) {
                        continue;
                    }

                    settingBindStr = settingBindStr.replace("[", "").replace("]", "").trim();
                    String value = SettingBindUtil.valueLabel(setting, entry.getValue());
                    String displayName = value.isEmpty()
                            ? m.getName() + " " + settingName
                            : m.getName() + " " + settingName + ": " + value;
                    String settingId = m.getName() + "_" + setting.getName() + "_" + code + "_" + entry.getValue();

                    addOrUpdateKeybind(settingId, displayName, settingBindStr, m.getCategory(),
                            SettingBindUtil.isActive(setting, entry.getValue()));
                }
            }
        }
    }

    private void addOrUpdateKeybind(String id, String name, String bind, Category category) {
        addOrUpdateKeybind(id, name, bind, category, true);
    }

    private void addOrUpdateKeybind(String id, String name, String bind, Category category, boolean active) {
        for (DisplayKeybind k : displayKeybinds) {
            if (k.id.equals(id)) {
                k.name = name;
                k.bind = bind;
                k.category = category;
                k.active = active;
                k.removed = false;
                k.anim.setTarget(1.0F);
                return;
            }
        }
        displayKeybinds.add(new DisplayKeybind(id, name, bind, category, active));
    }
}
