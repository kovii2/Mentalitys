package cr7.mentality.kitty.display.hud.descrimention;

import com.google.gson.JsonObject;
import lombok.Getter;
import lombok.Setter;

public class HudDraggable {

    public enum AnchorX { LEFT, CENTER, RIGHT }
    public enum AnchorY { TOP, CENTER, BOTTOM }

    @Getter
    private float x;
    @Getter
    private float y;
    @Setter
    @Getter
    private float width;
    @Setter
    @Getter
    private float height;

    @Getter
    @Setter
    private float scale = 1.0F;

    private AnchorX anchorX = AnchorX.LEFT;
    private AnchorY anchorY = AnchorY.TOP;

    private float offsetX;
    private float offsetY;

    @Getter
    private boolean dragging;
    @Getter
    private float clickOffsetX;
    @Getter
    private float clickOffsetY;

    public HudDraggable(float defaultX, float defaultY, float width, float height) {
        this.x = defaultX;
        this.y = defaultY;
        this.width = width;
        this.height = height;
        this.offsetX = defaultX;
        this.offsetY = defaultY;
    }

    public void setSize(float newWidth, float newHeight, float screenW, float screenH) {
        this.width = newWidth;
        this.height = newHeight;

        if (!dragging && screenW > 0 && screenH > 0) {
            updatePositionFromAnchor(screenW, screenH);
        }
    }

    public void updatePositionFromAnchor(float screenW, float screenH) {
        if (screenW <= 0 || screenH <= 0) return;

        float scaledW = this.width * this.scale;
        float scaledH = this.height * this.scale;

        switch (anchorX) {
            case LEFT -> this.x = offsetX;
            case CENTER -> this.x = (screenW - scaledW) / 2.0F + offsetX;
            case RIGHT -> this.x = screenW - scaledW - offsetX;
        }

        switch (anchorY) {
            case TOP -> this.y = offsetY;
            case CENTER -> this.y = (screenH - scaledH) / 2.0F + offsetY;
            case BOTTOM -> this.y = screenH - scaledH - offsetY;
        }

        clampToBounds(screenW, screenH);
    }

    public void calculateAnchor(float screenW, float screenH) {
        if (screenW <= 0 || screenH <= 0) return;

        float scaledW = this.width * this.scale;
        float scaledH = this.height * this.scale;

        float centerX = this.x + scaledW / 2.0F;
        float centerY = this.y + scaledH / 2.0F;

        if (centerX < screenW * 0.35F) {
            this.anchorX = AnchorX.LEFT;
            this.offsetX = this.x;
        } else if (centerX > screenW * 0.65F) {
            this.anchorX = AnchorX.RIGHT;
            this.offsetX = screenW - (this.x + scaledW);
        } else {
            this.anchorX = AnchorX.CENTER;
            this.offsetX = centerX - screenW / 2.0F;
        }

        if (centerY < screenH * 0.35F) {
            this.anchorY = AnchorY.TOP;
            this.offsetY = this.y;
        } else if (centerY > screenH * 0.65F) {
            this.anchorY = AnchorY.BOTTOM;
            this.offsetY = screenH - (this.y + scaledH);
        } else {
            this.anchorY = AnchorY.CENTER;
            this.offsetY = centerY - screenH / 2.0F;
        }
    }

    public void updateAnchor(float screenW, float screenH) {
        calculateAnchor(screenW, screenH);
    }

    public void startDragging(double mouseX, double mouseY) {
        this.dragging = true;
        this.clickOffsetX = (float) mouseX - this.x;
        this.clickOffsetY = (float) mouseY - this.y;
    }

    public void updateDragPosition(float targetX, float targetY, float screenW, float screenH) {
        this.x = targetX;
        this.y = targetY;
        clampToBounds(screenW, screenH);
    }

    public void stopDragging(float screenW, float screenH) {
        this.dragging = false;
        calculateAnchor(screenW, screenH);
    }

    public void clampToBounds(float screenW, float screenH) {
        if (screenW <= 0 || screenH <= 0) return;
        float scaledW = this.width * this.scale;
        float scaledH = this.height * this.scale;
        this.x = Math.max(0.0F, Math.min(screenW - scaledW, this.x));
        this.y = Math.max(0.0F, Math.min(screenH - scaledH, this.y));
    }

    public boolean isHovered(double mouseX, double mouseY) {
        float scaledW = this.width * this.scale;
        float scaledH = this.height * this.scale;
        return mouseX >= this.x && mouseX <= this.x + scaledW &&
                mouseY >= this.y && mouseY <= this.y + scaledH;
    }

    public void writeConfig(JsonObject obj) {
        obj.addProperty("anchorX", anchorX.name());
        obj.addProperty("anchorY", anchorY.name());
        obj.addProperty("offsetX", offsetX);
        obj.addProperty("offsetY", offsetY);
    }

    public void readConfig(JsonObject obj, float screenW, float screenH) {
        if (obj == null) return;
        try {
            if (obj.has("anchorX")) anchorX = AnchorX.valueOf(obj.get("anchorX").getAsString());
            if (obj.has("anchorY")) anchorY = AnchorY.valueOf(obj.get("anchorY").getAsString());
            if (obj.has("offsetX")) offsetX = obj.get("offsetX").getAsFloat();
            if (obj.has("offsetY")) offsetY = obj.get("offsetY").getAsFloat();
            updatePositionFromAnchor(screenW, screenH);
        } catch (Exception ignored) {}
    }

    public void setX(float x) { this.x = x; this.offsetX = x; }

    public void setY(float y) { this.y = y; this.offsetY = y; }
}