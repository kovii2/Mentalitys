package cr7.mentality.kitty.display.hud.descrimention;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.math.anim.EaseAnimation;
import cr7.mentality.auxiliary.render.renders.font.Fonts;

import java.util.ArrayList;
import java.util.List;

public final class AnimatedTextTracker {

    private static class CharSlot {
        char targetChar = ' ';
        char oldChar = ' ';
        boolean greater = true;
        boolean animating = false;
        final EaseAnimation anim = new EaseAnimation(240L, EaseAnimation.Easing.EASE_OUT_CUBIC);
    }

    private final List<CharSlot> slots = new ArrayList<>();
    private String currentText = "";

    public void update(String newText) {
        if (newText == null) newText = "";
        if (newText.equals(currentText)) return;

        while (slots.size() < newText.length()) {
            slots.add(new CharSlot());
        }
        while (slots.size() > newText.length()) {
            slots.remove(slots.size() - 1);
        }

        for (int i = 0; i < newText.length(); i++) {
            char newC = newText.charAt(i);
            CharSlot slot = slots.get(i);

            if (i < currentText.length()) {
                char oldC = currentText.charAt(i);
                if (newC != oldC) {
                    slot.oldChar = slot.animating ? slot.targetChar : oldC;
                    slot.targetChar = newC;
                    if (Character.isDigit(oldC) && Character.isDigit(newC)) {
                        slot.greater = newC > oldC;
                    } else {
                        slot.greater = true;
                    }

                    slot.animating = true;
                    slot.anim.animate(0.0F, 1.0F, 240L, EaseAnimation.Easing.EASE_OUT_CUBIC);
                }
            } else {
                slot.targetChar = newC;
                slot.oldChar = newC;
                slot.animating = false;
            }
        }

        this.currentText = newText;
    }

    public void render(float startX, float y, float size, int baseColor) {
        float curX = startX;
        float maxOffset = 5.5F;
        int originalAlpha = ColorUtil.alpha(baseColor);

        for (CharSlot slot : slots) {
            String targetStr = String.valueOf(slot.targetChar);
            float charW = Fonts.SF_MEDIUM.getWidth(targetStr, size);

            if (slot.animating) {
                if (slot.anim.isFinished()) {
                    slot.animating = false;
                    Fonts.drawString(Fonts.SF_MEDIUM, targetStr, curX, y, size, baseColor);
                } else {
                    float ease = slot.anim.getValue();

                    float offsetOld;
                    float offsetNew;

                    if (slot.greater) {
                        offsetOld = ease * maxOffset;
                        offsetNew = -maxOffset + (ease * maxOffset);
                    } else {
                        offsetOld = -ease * maxOffset;
                        offsetNew = maxOffset - (ease * maxOffset);
                    }

                    int alphaOld = (int) (originalAlpha * (1.0F - ease));
                    int alphaNew = (int) (originalAlpha * ease);

                    int colorOld = ColorUtil.withAlpha(baseColor, Math.max(0, Math.min(255, alphaOld)));
                    int colorNew = ColorUtil.withAlpha(baseColor, Math.max(0, Math.min(255, alphaNew)));

                    if (alphaOld > 2) {
                        Fonts.drawString(Fonts.SF_MEDIUM, String.valueOf(slot.oldChar), curX, y + offsetOld, size, colorOld);
                    }
                    if (alphaNew > 2) {
                        Fonts.drawString(Fonts.SF_MEDIUM, targetStr, curX, y + offsetNew, size, colorNew);
                    }
                }
            } else {
                Fonts.drawString(Fonts.SF_MEDIUM, targetStr, curX, y, size, baseColor);
            }

            curX += charW;
        }
    }
}