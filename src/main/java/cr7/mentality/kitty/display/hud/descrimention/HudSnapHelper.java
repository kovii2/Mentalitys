package cr7.mentality.kitty.display.hud.descrimention;

import cr7.mentality.kitty.display.hud.HudElement;
import lombok.Getter;

import java.util.List;


public final class HudSnapHelper {

    private static final float GRID_STEP = 10.0F;
    private static final float SNAP_DISTANCE = 6.0F;
    private static final float COLLISION_MARGIN = 2.0F;

    @Getter
    private static float activeSnapX = -1.0F;
    @Getter
    private static float activeSnapY = -1.0F;

    public static void resetSnapLines() {
        activeSnapX = -1.0F;
        activeSnapY = -1.0F;
    }

    public static float applySnappingX(Object handle, float curX, float width, float screenW, List<HudElement.Box> boxes) {
        float centerX = curX + width / 2.0F;
        float rightX = curX + width;
        float bestX = curX;
        float minDiff = SNAP_DISTANCE;
        float snappedLine = -1.0F;

        float gridX = Math.round(curX / GRID_STEP) * GRID_STEP;
        if (Math.abs(curX - gridX) < minDiff) {
            bestX = gridX;
            minDiff = Math.abs(curX - gridX);
            snappedLine = gridX;
        }

        float[] screenTargets = {0.0F, screenW / 2.0F, screenW};
        for (float target : screenTargets) {
            if (Math.abs(curX - target) < minDiff) { bestX = target; minDiff = Math.abs(curX - target); snappedLine = target; }
            if (Math.abs(centerX - target) < minDiff) { bestX = target - width / 2.0F; minDiff = Math.abs(centerX - target); snappedLine = target; }
            if (Math.abs(rightX - target) < minDiff) { bestX = target - width; minDiff = Math.abs(rightX - target); snappedLine = target; }
        }

        for (HudElement.Box b : boxes) {
            if (b.handle() == handle) continue;
            float elLeft = b.x();
            float elRight = b.x() + b.width();
            float elCenter = b.x() + b.width() / 2.0F;

            if (Math.abs(curX - elRight) < minDiff) { bestX = elRight; minDiff = Math.abs(curX - elRight); snappedLine = elRight; }
            if (Math.abs(rightX - elLeft) < minDiff) { bestX = elLeft - width; minDiff = Math.abs(rightX - elLeft); snappedLine = elLeft; }
            if (Math.abs(curX - elLeft) < minDiff) { bestX = elLeft; minDiff = Math.abs(curX - elLeft); snappedLine = elLeft; }
            if (Math.abs(centerX - elCenter) < minDiff) { bestX = elCenter - width / 2.0F; minDiff = Math.abs(centerX - elCenter); snappedLine = elCenter; }
        }

        activeSnapX = snappedLine;
        return bestX;
    }

    public static float applySnappingY(Object handle, float curY, float height, float screenH, List<HudElement.Box> boxes) {
        float centerY = curY + height / 2.0F;
        float bottomY = curY + height;
        float bestY = curY;
        float minDiff = SNAP_DISTANCE;
        float snappedLine = -1.0F;

        float gridY = Math.round(curY / GRID_STEP) * GRID_STEP;
        if (Math.abs(curY - gridY) < minDiff) {
            bestY = gridY;
            minDiff = Math.abs(curY - gridY);
            snappedLine = gridY;
        }
        float[] screenTargets = {0.0F, screenH / 2.0F, screenH};
        for (float target : screenTargets) {
            if (Math.abs(curY - target) < minDiff) { bestY = target; minDiff = Math.abs(curY - target); snappedLine = target; }
            if (Math.abs(centerY - target) < minDiff) { bestY = target - height / 2.0F; minDiff = Math.abs(centerY - target); snappedLine = target; }
            if (Math.abs(bottomY - target) < minDiff) { bestY = target - height; minDiff = Math.abs(bottomY - target); snappedLine = target; }
        }

        for (HudElement.Box b : boxes) {
            if (b.handle() == handle) continue;
            float elTop = b.y();
            float elBottom = b.y() + b.height();
            float elCenter = b.y() + b.height() / 2.0F;

            if (Math.abs(curY - elBottom) < minDiff) { bestY = elBottom; minDiff = Math.abs(curY - elBottom); snappedLine = elBottom; }
            if (Math.abs(bottomY - elTop) < minDiff) { bestY = elTop - height; minDiff = Math.abs(bottomY - elTop); snappedLine = elTop; }
            if (Math.abs(curY - elTop) < minDiff) { bestY = elTop; minDiff = Math.abs(curY - elTop); snappedLine = elTop; }
            if (Math.abs(centerY - elCenter) < minDiff) { bestY = elCenter - height / 2.0F; minDiff = Math.abs(centerY - elCenter); snappedLine = elCenter; }
        }

        activeSnapY = snappedLine;
        return bestY;
    }

    public static boolean checkOverlap(float x, float y, float w, float h, Object handle, List<HudElement.Box> boxes) {
        for (HudElement.Box b : boxes) {
            if (b.handle() == handle) continue;
            if (x - COLLISION_MARGIN < b.x() + b.width() &&
                    x + w + COLLISION_MARGIN > b.x() &&
                    y - COLLISION_MARGIN < b.y() + b.height() &&
                    y + h + COLLISION_MARGIN > b.y()) {
                return true;
            }
        }
        return false;
    }
}