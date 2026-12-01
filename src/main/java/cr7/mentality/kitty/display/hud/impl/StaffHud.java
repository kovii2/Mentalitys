package cr7.mentality.kitty.display.hud.impl;

import com.google.gson.JsonObject;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.level.GameType;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.StaffUtils;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;

import java.util.ArrayList;
import java.util.List;

public final class StaffHud extends HudElement implements IMinecraft {

    public enum ShadowMode implements EnumChoice {
        OFF("Off", 0.0F, 0),
        SOFT("Soft", 6.0F, 70),
        THEME("Theme", 8.5F, 115),
        GLOW("Glow", 12.0F, 175);

        public final String label;
        public final float radius;
        public final int alpha;

        ShadowMode(String label, float radius, int alpha) {
            this.label = label;
            this.radius = radius;
            this.alpha = alpha;
        }
        @Override public String getRenderName(){return label;}
    }
    private final EnumSetting<ShadowMode> a = enumSetting("Shadow",ShadowMode.OFF);
    private final boolean showPrefix = true;
    private final boolean showSpectatorBadge = true;

    private static final float ROW_H = 13.5f;
    private static final float ROW_GAP = 2;
    private static final float PADDING_X = 5;
    private static final float PADDING_Y = 4;
    private static final float HEAD_SIZE = 10.5F;

    private record StaffEntry(String name, String prefix, PlayerInfo info, boolean isSpectator) {}
    private final List<StaffEntry> currentStaff = new ArrayList<>();

    public StaffHud() {
        super("staff", "Staff", 10.0F, 120.0F, 90.0F, ROW_H);
    }


    private int getShadowColor(float alphaMult) {
        if (a.get() == ShadowMode.OFF) return 0;
        int accent = Theme.getAccentColor();
        int baseAlpha = (int) (a.get().alpha * alphaMult);
        if (a.get() == ShadowMode.SOFT) {
            return ColorUtil.rgba(0, 0, 0, baseAlpha);
        }
        return ColorUtil.rgba(ColorUtil.red(accent), ColorUtil.green(accent), ColorUtil.blue(accent), baseAlpha);
    }


    @Override
    public boolean shouldRender() {
        if (!enabled) return false;
        boolean inEdit = HudManager.getInstance().isDraggableScreenOpen();
        return inEdit || !currentStaff.isEmpty();
    }

    @Override
    public void draw(Render2DEvent event) {
        updateStaffList();

        boolean inEdit = HudManager.getInstance().isDraggableScreenOpen();
        List<StaffEntry> displayList = new ArrayList<>(currentStaff);

        if (displayList.isEmpty() && inEdit) {
            displayList.add(new StaffEntry("Artur", "Admin", null, false));
            displayList.add(new StaffEntry("Vasya", "Spec", null, true));
        }

        if (displayList.isEmpty()) return;

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();

        float maxContentW = 80.0F;
        for (StaffEntry s : displayList) {
            float textW = Fonts.SF_MEDIUM.getWidth(s.name, 8.0F);
            if (showPrefix && !s.prefix.isEmpty()) {
                textW += Fonts.SF_MEDIUM.getWidth("[" + s.prefix + "] ", 7.0F) + 1.0F;
            }
            float rowW = PADDING_X + HEAD_SIZE + 4.0F + textW + (showSpectatorBadge && s.isSpectator ? 21.0F : 0.0F) + PADDING_X;
            if (rowW > maxContentW) maxContentW = rowW;
        }

        float totalH = (PADDING_Y * 2.0F) + (displayList.size() * ROW_H) + (Math.max(0, displayList.size() - 1) * ROW_GAP);
        draggable.setSize(maxContentW, totalH, screenW, screenH);

        float x = getX();
        float y = getY();

        if (a.get() != ShadowMode.OFF) {
            Render2D.drawShadow(x, y, maxContentW, totalH, 5.0F, a.get().radius, getShadowColor(1.0F));
        }

        Render2D.drawBlur(x, y, maxContentW, totalH, 5.0F, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), 1.0F);
        Render2D.drawGradientRound(x, y, maxContentW, totalH, 5.0F, getThemeBgTop(), getThemeBgTop(), getThemeBgBottom(), getThemeBgBottom());
        float curY = y + PADDING_Y;
        for (StaffEntry s : displayList) {
            renderStaffRow(s, x + PADDING_X, curY, maxContentW - (PADDING_X * 2.0F), ROW_H);
            curY += ROW_H + ROW_GAP;
        }
    }

    private void renderStaffRow(StaffEntry entry, float rx, float ry, float rw, float rh) {
        float headY = ry + (rh - HEAD_SIZE) / 2.0F;
        float curX = rx;

        if (entry.info != null && entry.info.getSkin() != null) {
            Render2D.drawHead(entry.info.getSkin().body().texturePath(), curX, headY, HEAD_SIZE, 2.5F);
        } else {
            Render2D.drawRoundedRect(curX, headY, HEAD_SIZE, HEAD_SIZE, 2.5F, Theme.BG_ELEMENT);
            Fonts.drawCenteredIcon(IconUse.PERSONS, curX + HEAD_SIZE / 2.0F, headY + 2.0F, 5.5F, Theme.TEXT_MUTED);
        }

        curX += HEAD_SIZE + 4.0F;
        float textY = ry + rh / 2.0F - 3.5F;

        if (showPrefix && !entry.prefix.isEmpty()) {
            String pStr = "[" + entry.prefix + "] ";
            Fonts.drawString(Fonts.SF_MEDIUM, pStr, curX, textY, 7.0F, Theme.getAccentColor());
            curX += Fonts.SF_MEDIUM.getWidth(pStr, 7.0F);
        }

        Fonts.drawString(Fonts.SF_MEDIUM, entry.name, curX, textY, 7.5F, Theme.TEXT_MAIN);
        if (showSpectatorBadge && entry.isSpectator) {
            float badgeW = 16.0F;
            float badgeH = 8.5F;
            float badgeX = rx + rw - badgeW;
            float badgeY = ry + (rh - badgeH) / 2.0F;

            Render2D.drawRoundedRect(badgeX, badgeY, badgeW, badgeH, 2.0F, ColorUtil.rgba(235, 75, 75, 45));
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, "Spec", badgeX + badgeW / 2.0F, badgeY + 1.2F, 5.5F, ColorUtil.rgba(255, 95, 95, 230));
        }
    }

    private void updateStaffList() {
        currentStaff.clear();
        if (mc.getConnection() == null || mc.player == null) return;

        String selfName = mc.player.getGameProfile().name();

        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            if (info == null || info.getProfile() == null) continue;
            String name = info.getProfile().name();
            if (name == null || name.equalsIgnoreCase(selfName)) continue;

            if (StaffUtils.isStaff(info)) {
                boolean isSpec = info.getGameMode() == GameType.SPECTATOR;
                String prefix = StaffUtils.getStaffPrefix(info);

                currentStaff.add(new StaffEntry(name, prefix, info, isSpec));
            }
        }
    }


}