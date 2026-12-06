package cr7.mentality.kitty.display.hud.impl;

import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.module.impl.utility.InfoSpoof;
import cr7.mentality.kitty.module.settings.EnumChoice;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ScoreboardHud extends HudElement implements IMinecraft {

    public static boolean bypassSidebarCancel = false;

    public enum BgStyle implements EnumChoice {
        BLUR("Blur"),
        FLAT("Flat"),
        CLEAN("Clean");

        final String title;
        BgStyle(String title) { this.title = title; }

        @Override
        public String getRenderName() {
            return title;
        }
    }

    public enum ShadowMode implements EnumChoice {
        OFF("Off"),
        SOFT("Soft"),
        DARK("Dark"),
        GLOW("Glow");

        final String title;
        ShadowMode(String title) { this.title = title; }

        @Override
        public String getRenderName() {
            return title;
        }
    }

    private final EnumSetting<ShadowMode> shadow = enumSetting("Shadow", ShadowMode.DARK);
    private final EnumSetting<BgStyle> bgStyle = enumSetting("Background", BgStyle.BLUR);
    private final CheckBox showNumbers = checkbox("Scores", true);
    private final CheckBox accentLine = checkbox("Accent Line", true);

    private static final int RED_SCORE_COLOR = 0xFFFF5555;

    private static final Comparator<PlayerScoreEntry> SCORE_DISPLAY_ORDER =
            Comparator.comparing(PlayerScoreEntry::value).reversed()
                    .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

    public ScoreboardHud() {
        super("scoreboard", "Scoreboard", 750.0F, 120.0F, 110.0F, 80.0F);
    }

    private int getShadowColor(float alphaMult) {
        return switch (shadow.get()) {
            case SOFT -> ColorUtil.rgba(0, 0, 0, (int) (90 * alphaMult));
            case DARK -> ColorUtil.rgba(0, 0, 0, (int) (165 * alphaMult));
            case GLOW -> ColorUtil.withAlpha(Theme.getAccentColor(), (int) (110 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (shadow.get()) {
            case SOFT -> 5.0F;
            case DARK -> 7.5F;
            case GLOW -> 10.0F;
            default -> 0.0F;
        };
    }

    private record DisplayEntry(Component name, Component score, int scoreWidth) {}

    @Override
    public boolean shouldRender() {
        if (!enabled) return false;
        if (HudManager.getInstance().isDraggableScreenOpen()) return true;
        if (mc.level == null) return false;
        Scoreboard scoreboard = mc.level.getScoreboard();
        if (scoreboard == null) return false;

        bypassSidebarCancel = true;
        try {
            return scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR) != null;
        } finally {
            bypassSidebarCancel = false;
        }
    }

    @Override
    public void draw(Render2DEvent event) {
        if (!enabled) return;

        Scoreboard scoreboard = mc.level != null ? mc.level.getScoreboard() : null;
        Objective objective = null;

        if (scoreboard != null) {
            bypassSidebarCancel = true;
            try {
                objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
            } finally {
                bypassSidebarCancel = false;
            }
        }

        Font font = mc.font;
        Component titleComp;
        List<DisplayEntry> lines = new ArrayList<>();

        if (objective != null) {
            String rawTitle = objective.getDisplayName().getString();
            String spoofedTitle = InfoSpoof.filter(rawTitle);
            titleComp = spoofedTitle.equals(rawTitle) ? objective.getDisplayName() : Component.literal(spoofedTitle);
            NumberFormat scoreFormat = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);

            var rawScores = scoreboard.listPlayerScores(objective);
            List<PlayerScoreEntry> sorted = new ArrayList<>(rawScores);
            sorted.removeIf(PlayerScoreEntry::isHidden);
            sorted.sort(SCORE_DISPLAY_ORDER);

            int maxCount = Math.min(15, sorted.size());
            for (int i = 0; i < maxCount; i++) {
                PlayerScoreEntry entry = sorted.get(i);
                PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());

                Component formattedName = PlayerTeam.formatNameForTeam(team, entry.ownerName());
                Component scoreVal = entry.formatValue(scoreFormat);
                int scoreW = font.width(scoreVal);

                lines.add(new DisplayEntry(formattedName, scoreVal, scoreW));
            }
        } else if (HudManager.getInstance().isDraggableScreenOpen()) {
            titleComp = Component.literal("§lScoreboard");
            lines.add(createDummyEntry(font, "Mentality", "67"));
            lines.add(createDummyEntry(font, "Player", "1"));
            lines.add(createDummyEntry(font, "§ft.me/mentality_dlc", "0"));
        } else {
            return;
        }

        int titleWidth = font.width(titleComp);
        int maxLineWidth = titleWidth;

        for (DisplayEntry e : lines) {
            int lineW = font.width(e.name);
            int total = lineW + ((showNumbers.getValue() && e.score != null) ? e.scoreWidth + 8 : 0);
            if (total > maxLineWidth) {
                maxLineWidth = total;
            }
        }

        float padX = 6.0F;
        float padY = 4.0F;
        float lineHeight = 9.5F;
        float headerHeight = 12.0F;

        float calculatedWidth = maxLineWidth + padX * 2.0F;
        float calculatedHeight = padY + headerHeight + (lines.size() * lineHeight) + padY;

        float screenW = (float) mc.getWindow().getGuiScaledWidth();
        float screenH = (float) mc.getWindow().getGuiScaledHeight();

        draggable.setSize(calculatedWidth, calculatedHeight, screenW, screenH);

        float x = draggable.getX();
        float y = draggable.getY();
        float width = draggable.getWidth();
        float height = draggable.getHeight();

        if (shadow.get() != ShadowMode.OFF && bgStyle.get() != BgStyle.CLEAN) {
            Render2D.drawShadow(x, y, width, height, 6.0F, getShadowRadius(), getShadowColor(1.0F));
        }

        if (bgStyle.get() == BgStyle.BLUR) {
            Render2D.drawBlur(x, y, width, height, 6.0F, 16.0F, ColorUtil.multiplyAlpha(Theme.DIVIDER_COLOR, 0.45F), 1.0F);
        }

        if (bgStyle.get() != BgStyle.CLEAN) {
            int bgTop = getThemeBgTop();
            int bgBottom = getThemeBgBottom();
            Render2D.drawGradientRound(x, y, width, height, 6.0F, bgTop, bgTop, bgBottom, bgBottom);
        }

        if (accentLine.getValue() && bgStyle.get() != BgStyle.CLEAN) {
            Render2D.drawRoundedRect(x + 4.0F, y + headerHeight + 1.0F, width - 8.0F, 1.0F, 0.5F, Theme.getAccentColor());
        }

        Render2DUtil.flush();

        GuiGraphicsExtractor graphics = RenderExtend.currentGuiGraphicsExtractor();
        if (graphics != null) {
            graphics.nextStratum();

            int titleX = (int) (x + (width - titleWidth) / 2.0F);
            int titleY = (int) (y + padY);
            graphics.text(font, titleComp, titleX, titleY, -1, false);

            float curY = y + padY + headerHeight + 2.5F;
            for (DisplayEntry entry : lines) {
                int lineY = (int) curY;

                graphics.text(font, entry.name, (int) (x + padX), lineY, -1, false);

                if (showNumbers.getValue() && entry.score != null) {
                    int scoreX = (int) (x + width - padX - entry.scoreWidth);
                    graphics.text(font, entry.score, scoreX, lineY, RED_SCORE_COLOR, false);
                }

                curY += lineHeight;
            }
        }
    }

    private DisplayEntry createDummyEntry(Font font, String text, String score) {
        Component name = Component.literal(InfoSpoof.filter(text));
        Component scoreComp = Component.literal(score);
        return new DisplayEntry(name, scoreComp, font.width(scoreComp));
    }
}