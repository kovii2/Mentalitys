package cr7.mentality.kitty.display.hud.impl;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.auxiliary.render.renders.font.MsdfFont;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.media.MusicManager;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;

import java.util.List;

public final class MusicPlayerHud extends HudElement implements IMinecraft {

    private final ModeSetting shadowMode = mode("Shadow", "Theme", "Off", "Soft", "Theme", "Glow");
    private final CheckBox showLyrics = checkbox("Show Lyrics", true);

    private static final float BASE_WIDTH = 150.0F;
    private static final float BASE_HEIGHT = 35.0F;

    private boolean expanded = false;
    private float expandAnim = 0.0F;
    private float animatedW = BASE_WIDTH;
    private float animatedH = BASE_HEIGHT;
    private long lastTime = System.currentTimeMillis();

    private float smoothLyricsScroll = 0.0F;
    private int lastLineIndex = -1;
    private float lineTransitionAnim = 1.0F;
    private String prevLineText = "";

    private boolean wasLmbDown = false;

    public MusicPlayerHud() {
        super("musicplayer", "Music", 10.0F, 115.0F, BASE_WIDTH, BASE_HEIGHT);
    }

    private boolean isShadow(String mode) {
        return shadowMode.getValue().equalsIgnoreCase(mode);
    }


    private int getThemeShadowColor() {
        if (isShadow("Soft")) return ColorUtil.multiplyAlpha(Theme.SHADOW,(int) (65 ));
        if (isShadow("Theme")) return ColorUtil.rgba(0, 0, 0, 165);
        if (isShadow("Glow")) return ColorUtil.withAlpha(Theme.getAccentColor(), 110);
        return 0;
    }

    private float getShadowRadius() {
        if (isShadow("Soft")) return 6.0F;
        if (isShadow("Theme")) return 8.5F;
        if (isShadow("Glow")) return 14.0F;
        return 0.0F;
    }

    private float getHudScale() {
        float s = draggable.getScale();
        return s > 0.01F ? s : 1.0F;
    }

    private void pushScissorScaled(float rx, float ry, float rw, float rh) {
        float s = getHudScale();
        float x = getX();
        float y = getY();
        float sx = x + (rx - x) * s;
        float sy = y + (ry - y) * s;
        float sw = rw * s;
        float sh = rh * s;
        Render2D.pushScissor(sx, sy, Math.max(1.0F, sw), Math.max(1.0F, sh));
    }

    private String formatTime(long ms) {
        if (ms <= 0) return "0:00";
        long totalSec = ms / 1000L;
        long min = totalSec / 60L;
        long sec = totalSec % 60L;
        return String.format("%d:%02d", min, sec);
    }

    @Override
    public boolean shouldRender() {
        return enabled && (MusicManager.getInstance().hasMedia() || HudManager.getInstance().isDraggableScreenOpen());
    }

    @Override
    public void draw(Render2DEvent event) {
        long now = System.currentTimeMillis();
        float delta = Math.min(0.1F, (now - lastTime) / 1000.0F);
        lastTime = now;

        boolean inChat = screen() instanceof ChatScreen;

        if (inChat) {
            handleChatMouseInput();
        } else {
            wasLmbDown = false;
            if (!HudManager.getInstance().isDraggableScreenOpen()) {
                expanded = false;
            }
        }

        float targetExpand = expanded ? 1.0F : 0.0F;
        expandAnim += (targetExpand - expandAnim) * Math.min(1.0F, delta * 14.0F);

        float targetW = BASE_WIDTH + (expandAnim * 25.0F);
        float targetH = BASE_HEIGHT + (expandAnim * (showLyrics.getValue() ? 62.0F : 30.0F));

        animatedW += (targetW - animatedW) * Math.min(1.0F, delta * 12.0F);
        animatedH += (targetH - animatedH) * Math.min(1.0F, delta * 12.0F);

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();
        draggable.setSize(animatedW, animatedH, screenW, screenH);

        float x = getX();
        float y = getY();
        float width = getWidth();
        float height = getHeight();

        float corner = 6.0F;
        if (!isShadow("Off")) {
            Render2D.drawShadow(x, y, width, height, corner, getShadowRadius(), getThemeShadowColor());
        }
        Render2D.drawBlur(x, y, width, height, corner, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), 1.0F);

        Render2D.drawGradientRound(x, y, width, height, corner, getThemeBgTop(), getThemeBgTop(), getThemeBgBottom(), getThemeBgBottom());

        MusicManager mm = MusicManager.getInstance();

        float coverSize = 22.0F;
        float coverX = x + 5.5F;
        float coverY = y + 5.0F;

        if (mm.getCoverTexture() != null) {
            Render2D.drawTexture(mm.getCoverTexture(), coverX, coverY, coverSize, coverSize, 4.0F, 0xFFFFFFFF);
        } else {
            Render2D.drawRoundedRect(coverX, coverY, coverSize, coverSize, 4.0F, Theme.BG_ELEMENT);
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, "♫", coverX + coverSize / 2.0F, coverY + 6.0F, 9.5F, Theme.getAccentColor());
        }

        float contentX = x + 33.0F;
        float contentW = width - 41.0F;

        if (expandAnim < 0.95F) {
            if (this.showLyrics.getValue() && !mm.getLyrics().isEmpty()) {
                drawSmoothKaraokeLine(contentX, y + 4.5F, contentW, delta);
            } else {
                drawMarquee(Fonts.SF_MEDIUM, mm.getCurrentTitle(), contentX, y + 4.5F, contentW, 7.5F, Theme.TEXT_MAIN, 0L);
            }

            float line2Y = y + 15.5F;
            float barX = x + 6.0F;
            float barW = width - 12.0F;

            long dur = mm.getTrackDurationMs();
            long rawPos = mm.getTrackPositionMs();
            long pos = Math.max(0L, dur > 0 ? Math.min(rawPos, dur) : rawPos);
            String maxTimeStr = dur > 0 ? formatTime(dur) : "0:00";
            float maxTimeW = Fonts.SF_MEDIUM.getWidth(maxTimeStr, 6.0F);
            float artistMaxW = Math.max(20.0F, (barX + barW - maxTimeW - 5.0F) - contentX);
            drawMarquee(Fonts.SF_MEDIUM, mm.getCurrentArtist(), contentX, line2Y, artistMaxW, 6.5F, Theme.TEXT_MUTED, 2000L);
            Fonts.drawString(Fonts.SF_MEDIUM, maxTimeStr, barX + barW - maxTimeW, line2Y + 0.5F, 6.0F, Theme.TEXT_MUTED);

            float barY = y + 27.5F;
            float barH = 1.8F;
            float progress = (dur > 0) ? Math.max(0.0F, Math.min(1.0F, (float) pos / (float) dur)) : 0.0F;

            Render2D.drawRoundedRect(barX, barY, barW, barH, 0.9F, ColorUtil.rgba(255, 255, 255, 14));
            if (progress > 0.005F) {
                Render2D.drawRoundedRect(barX, barY, barW * progress, barH, 0.9F, Theme.getAccentColor());
            }
        }

        if (expandAnim > 0.05F) {
            float alphaMul = expandAnim;

            drawMarquee(Fonts.SF_MEDIUM, mm.getCurrentTitle(), contentX, y + 4.5F, contentW, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alphaMul), 0L);
            drawMarquee(Fonts.SF_MEDIUM, mm.getCurrentArtist(), contentX, y + 14.0F, contentW, 6.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alphaMul), 2000L);

            Render2D.drawRoundedRect(x + 5.0F, y + 33.0F, width - 10.0F, 0.5F, 0.25F, ColorUtil.multiplyAlpha(Theme.DIVIDER_COLOR, alphaMul));

            float btnY = y + 42.0F;
            float cx = x + width / 2.0F;
            var extractor = event.getGuiGraphicsExtractor();

            float scale = getHudScale();
            double localMx = (HudManager.getMouseX() - x) / scale + x;
            double localMy = (HudManager.getMouseY() - y) / scale + y;

            boolean hoverPrev = inChat && localMy >= btnY - 7.0F && localMy <= btnY + 9.0F && localMx >= cx - 35.0F && localMx <= cx - 14.0F;
            boolean hoverPlay = inChat && localMy >= btnY - 7.0F && localMy <= btnY + 9.0F && localMx >= cx - 12.0F && localMx <= cx + 12.0F;
            boolean hoverNext = inChat && localMy >= btnY - 7.0F && localMy <= btnY + 9.0F && localMx >= cx + 14.0F && localMx <= cx + 35.0F;

            if (hoverPrev) Render2D.drawRoundedRect(cx - 33.0F, btnY - 6.0F, 14.0F, 12.0F, 3.0F, Theme.BG_ELEMENT);
            if (hoverPlay) Render2D.drawRoundedRect(cx - 8.0F, btnY - 6.0F, 16.0F, 12.0F, 3.0F, Theme.BG_ELEMENT);
            if (hoverNext) Render2D.drawRoundedRect(cx + 19.0F, btnY - 6.0F, 14.0F, 12.0F, 3.0F, Theme.BG_ELEMENT);

            int btnColor = ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alphaMul);
            int hoverColor = ColorUtil.multiplyAlpha(Theme.getAccentColor(), alphaMul);

            drawRotatedIcon(extractor, IconUse.UP, cx - 26.0F, btnY, -90.0F, 7.5F, hoverPrev ? hoverColor : btnColor);

            if (mm.isPlaying()) {
                Fonts.drawIcon(IconUse.MICROSOFT, cx - 3.5F, btnY - 3.5F, 7.0F, hoverPlay ? hoverColor : btnColor);
            } else {
                drawRotatedIcon(extractor, IconUse.UP, cx, btnY, 90.0F, 7.5F, hoverPlay ? hoverColor : btnColor);
            }

            drawRotatedIcon(extractor, IconUse.UP, cx + 26.0F, btnY, 90.0F, 7.5F, hoverNext ? hoverColor : btnColor);

            if (this.showLyrics.getValue()) {
                float lyricY = y + 54.0F;
                Render2D.drawRoundedRect(x + 5.0F, lyricY - 2.0F, width - 10.0F, 0.5F, 0.25F, ColorUtil.multiplyAlpha(Theme.DIVIDER_COLOR, alphaMul));
                drawExpandedLyrics(x + 5.0F, lyricY + 2.0F, width - 10.0F, alphaMul, delta);
            }
        }
    }

    private void drawSmoothKaraokeLine(float lx, float ly, float maxW, float delta) {
        MusicManager mm = MusicManager.getInstance();
        long pos = mm.getTrackPositionMs() + 320L;
        List<MusicManager.LyricLine> lines = mm.getLyrics();

        int currentIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (pos >= lines.get(i).timeMs) {
                currentIdx = i;
            }
        }

        int targetIdx = currentIdx;

        if (currentIdx == -1) {
            if (!lines.isEmpty() && pos >= lines.get(0).timeMs - 1800L) targetIdx = 0;
        } else if (currentIdx + 1 < lines.size()) {
            MusicManager.LyricLine cur = lines.get(currentIdx);
            MusicManager.LyricLine next = lines.get(currentIdx + 1);
            long lineDur = singingDurationMs(cur.text, next.timeMs - cur.timeMs);
            long finishTime = cur.timeMs + lineDur;
            if (pos > finishTime && pos >= next.timeMs - 1800L) targetIdx = currentIdx + 1;
        }

        if (targetIdx != lastLineIndex) {
            if (lastLineIndex >= 0 && lastLineIndex < lines.size()) {
                prevLineText = lines.get(lastLineIndex).text;
            }
            lastLineIndex = targetIdx;
            lineTransitionAnim = 0.0F;
        }

        if (lineTransitionAnim < 1.0F) {
            lineTransitionAnim = Math.min(1.0F, lineTransitionAnim + delta * 5.5F);
        }

        boolean inBreak = false;
        if (targetIdx >= 0 && targetIdx < lines.size()) {
            if (targetIdx == currentIdx && currentIdx + 1 < lines.size()) {
                MusicManager.LyricLine cur = lines.get(currentIdx);
                MusicManager.LyricLine next = lines.get(currentIdx + 1);
                long gap = next.timeMs - cur.timeMs;
                long dur = singingDurationMs(cur.text, gap);
                if (gap > 6500L && pos > (cur.timeMs + dur + 800L) && pos < next.timeMs - 1800L) {
                    inBreak = true;
                }
            }
        } else {
            inBreak = true;
        }

        if (targetIdx >= 0 && targetIdx < lines.size() && !inBreak) {
            MusicManager.LyricLine targetLine = lines.get(targetIdx);
            MusicManager.LyricLine nextAfterTarget = (targetIdx + 1 < lines.size()) ? lines.get(targetIdx + 1) : null;

            long start = targetLine.timeMs;
            long gap = (nextAfterTarget != null) ? (nextAfterTarget.timeMs - start) : 3500L;
            long lineDur = singingDurationMs(targetLine.text, gap);

            float rawProgress = (pos >= start) ? Math.max(0.0F, Math.min(1.0F, (float) (pos - start) / (float) lineDur)) : 0.0F;

            String text = targetLine.text;
            float progress = getWeightedProgress(text, rawProgress);

            if (lineTransitionAnim < 1.0F && !prevLineText.isEmpty()) {
                pushScissorScaled(lx, ly - 2.0F, maxW, 12.0F);
                float exitY = ly - (lineTransitionAnim * 6.0F);
                int exitAlpha = (int) ((1.0F - lineTransitionAnim) * 190.0F);
                Fonts.drawString(Fonts.SF_MEDIUM, prevLineText, lx, exitY, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, exitAlpha / 255.0F));
                Render2D.popScissor();
            }

            float enterY = ly + ((1.0F - lineTransitionAnim) * 5.0F);
            int sungColor = ColorUtil.multiplyAlpha(Theme.getAccentColor(), lineTransitionAnim);
            int unsungColor = ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, lineTransitionAnim);

            drawKaraokeLine(Fonts.SF_MEDIUM, text, lx, enterY, 7.5F, maxW, progress, sungColor, unsungColor, false);
        } else {
            drawMarquee(Fonts.SF_MEDIUM, mm.getCurrentTitle(), lx, ly, maxW, 7.5F, Theme.TEXT_MAIN, 0L);
        }
    }

    private void drawExpandedLyrics(float lx, float ly, float maxW, float alpha, float delta) {
        MusicManager mm = MusicManager.getInstance();
        long pos = mm.getTrackPositionMs() + 100L;
        List<MusicManager.LyricLine> lines = mm.getLyrics();

        if (lines.isEmpty()) {
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, "Lyrics not found", lx + maxW / 2.0F, ly + 12.0F, 7.0F,
                    ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
            return;
        }

        int activeIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (pos >= lines.get(i).timeMs) activeIdx = i;
        }

        float lineHeight = 11.0F;
        float targetScroll = Math.max(0, activeIdx) * lineHeight;
        smoothLyricsScroll += (targetScroll - smoothLyricsScroll) * Math.min(1.0F, delta * 7.5F);

        float viewH = 36.0F;
        float centerY = ly + (viewH / 2.0F) - 4.5F;

        pushScissorScaled(lx, ly - 2.0F, maxW, viewH);

        for (int i = Math.max(0, activeIdx - 3); i <= Math.min(lines.size() - 1, activeIdx + 3); i++) {
            MusicManager.LyricLine line = lines.get(i);
            float lineY = centerY + (i * lineHeight) - smoothLyricsScroll;
            float distFromCenter = Math.abs(lineY - centerY);
            float lineAlpha = Math.max(0.18F, 1.0F - (distFromCenter / (viewH * 0.75F))) * alpha;

            if (i == activeIdx) {
                MusicManager.LyricLine nextLine = (activeIdx + 1 < lines.size()) ? lines.get(activeIdx + 1) : null;
                long start = line.timeMs;
                long gap = (nextLine != null) ? (nextLine.timeMs - start) : 3500L;
                long lineDur = singingDurationMs(line.text, gap);

                float rawProgress = Math.max(0.0F, Math.min(1.0F, (float) (pos - start) / (float) lineDur));
                float progress = getWeightedProgress(line.text, rawProgress);
                int sungColor = ColorUtil.multiplyAlpha(Theme.getAccentColor(), lineAlpha);
                int unsungColor = ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, lineAlpha);
                drawKaraokeLine(Fonts.SF_MEDIUM, line.text, lx, lineY, 7.5F, maxW, progress, sungColor, unsungColor, true);
            } else {
                float size = 6.5F;
                String shown = Fonts.SF_MEDIUM.trimToWidth(line.text, maxW, size);
                Fonts.drawCenteredString(Fonts.SF_MEDIUM, shown, lx + maxW / 2.0F, lineY, size, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, lineAlpha));
            }
        }

        Render2D.popScissor();
    }


    private long singingDurationMs(String text, long gap) {
        long span = gap > 0 ? gap : 3500L;
        long estimate = Math.max(900L, Math.round(text.length() * 72.0F));
        return Math.max(600L, Math.min(span, estimate));
    }

    private static float sungWidth(MsdfFont.Line line, float size, float progress) {
        int glyphs = line.glyphCount();
        if (glyphs <= 0) return 0.0F;
        float t = Math.max(0.0F, Math.min(1.0F, progress)) * glyphs;
        int index = (int) t;
        if (index >= glyphs) return line.width(size, 0.0F);
        float frac = t - index;
        float start = line.penX(index, size, 0.0F);
        float end = index + 1 < glyphs ? line.penX(index + 1, size, 0.0F) : line.width(size, 0.0F);
        return start + (end - start) * frac;
    }


    private void drawKaraokeLine(MsdfFont font, String text, float x, float y, float size, float maxW,
                                 float progress, int sungColor, int unsungColor, boolean centered) {
        if (text == null || text.isEmpty()) return;
        MsdfFont.Line line = font.shape(text).lines().get(0);
        if (line.glyphCount() <= 0) return;

        float fullW = line.width(size, 0.0F);
        float sungW = sungWidth(line, size, progress);

        float drawX;
        if (fullW <= maxW) {
            drawX = centered ? x + (maxW - fullW) * 0.5F : x;
        } else {
            float scroll = (fullW - maxW + 4.0F) * (fullW > 0.0F ? Math.min(1.0F, sungW / fullW) : 0.0F);
            drawX = x - scroll;
        }

        pushScissorScaled(x, y - 2.0F, maxW, size + 5.0F);
        Fonts.drawString(font, text, drawX, y, size, unsungColor);
        if (sungW > 0.01F) {
            pushScissorScaled(drawX, y - 2.0F, sungW, size + 5.0F);
            Fonts.drawString(font, text, drawX, y, size, sungColor);
            Render2D.popScissor();
        }
        Render2D.popScissor();
    }

    private float getWeightedProgress(String text, float progress) {
        if (text == null || text.isEmpty()) return 0.0F;
        if (progress <= 0.0F) return 0.0F;
        if (progress >= 1.0F) return 1.0F;

        int len = text.length();
        int lastWordIdx = 0;
        for (int i = len - 1; i >= 0; i--) {
            if (Character.isWhitespace(text.charAt(i))) { lastWordIdx = i + 1; break; }
        }

        float totalWeight = 0.0F;
        for (int i = 0; i < len; i++) totalWeight += getCharWeight(text, i, lastWordIdx);
        if (totalWeight <= 0.0F) return progress;

        float targetWeight = progress * totalWeight;
        float accum = 0.0F;
        for (int i = 0; i < len; i++) {
            float w = getCharWeight(text, i, lastWordIdx);
            if (accum + w >= targetWeight) {
                return (i + (targetWeight - accum) / Math.max(w, 0.0001F)) / (float) len;
            }
            accum += w;
        }

        return 1.0F;
    }

    private float getCharWeight(String text, int i, int lastWordIdx) {
        char c = Character.toLowerCase(text.charAt(i));
        float w = isVowel(c) ? 2.0F : (Character.isWhitespace(c) || isPunctuation(c) ? 0.6F : 1.0F);
        return (i >= lastWordIdx) ? w * 1.5F : w;
    }

    private static boolean isVowel(char c) { return "aeiouyаеёиоуыэюя".indexOf(c) != -1; }
    private static boolean isPunctuation(char c) { return ",.!?:;\"'-—()[]".indexOf(c) != -1; }

    private void drawMarquee(MsdfFont font, String text, float tx, float ty, float maxW, float size, int color, long timeOffset) {
        if (text == null || text.isEmpty()) return;

        float textW = font.getWidth(text, size);
        if (textW <= maxW) {
            Fonts.drawString(font, text, tx, ty, size, color);
            return;
        }

        float overflow = textW - maxW + 6.0F;
        float cycle = 8.6F;
        float progress = ((System.currentTimeMillis() + timeOffset) % (long)(cycle * 1000L)) / 1000.0F;

        float scroll;
        if (progress < 1.8F) scroll = 0.0F;
        else if (progress < 4.3F) scroll = overflow * (float) (0.5 - 0.5 * Math.cos(((progress - 1.8F) / 2.5F) * Math.PI));
        else if (progress < 6.1F) scroll = overflow;
        else scroll = overflow * (float) (0.5 + 0.5 * Math.cos(((progress - 6.1F) / 2.5F) * Math.PI));

        pushScissorScaled(tx, ty - 2.0F, maxW, size + 5.0F);
        Fonts.drawString(font, text, tx - scroll, ty, size, color);
        Render2D.popScissor();
    }

    private void drawRotatedIcon(GuiGraphicsExtractor extractor, IconUse icon, float centerX, float centerY, float angleDeg, float size, int color) {
        if (extractor == null) return;
        Render2DUtil.flush();
        extractor.pose().pushMatrix();
        extractor.pose().translate(centerX, centerY);
        extractor.pose().rotate((float) Math.toRadians(angleDeg));
        Fonts.drawIcon(icon, -size / 2.0F, -size / 2.0F, size, color);
        Render2DUtil.flush();
        extractor.pose().popMatrix();
    }

    private void handleChatMouseInput() {
        long window = mc.getWindow().handle();
        boolean lmb = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        double mx = HudManager.getMouseX();
        double my = HudManager.getMouseY();

        float x = getX();
        float y = getY();
        float width = getWidth();
        float height = getHeight();

        float scale = getHudScale();
        double localMx = (mx - x) / scale + x;
        double localMy = (my - y) / scale + y;

        if (lmb && !wasLmbDown) {
            if (localMx >= x && localMx <= x + width && localMy >= y && localMy <= y + height) {
                if (!expanded) {
                    expanded = true;
                } else {
                    float btnY = y + 42.0F;
                    float cx = x + width / 2.0F;

                    if (localMy >= btnY - 8.0F && localMy <= btnY + 12.0F) {
                        if (localMx >= cx - 35.0F && localMx <= cx - 14.0F) {
                            MusicManager.getInstance().mediaPrev();
                        } else if (localMx >= cx - 12.0F && localMx <= cx + 12.0F) {
                            MusicManager.getInstance().mediaPlayPause();
                        } else if (localMx >= cx + 14.0F && localMx <= cx + 35.0F) {
                            MusicManager.getInstance().mediaNext();
                        }
                    } else if (localMy <= y + 33.0F) {
                        expanded = false;
                    }
                }
            }
        }
        wasLmbDown = lmb;
    }
}