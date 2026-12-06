package cr7.mentality.kitty.render;


public record UiRect(float x, float y, float width, float height) {

    public static UiRect of(float x, float y, float width, float height) {
        return new UiRect(x, y, width, height);
    }

    public float right() {
        return this.x + this.width;
    }

    public float bottom() {
        return this.y + this.height;
    }

    public boolean contains(float px, float py) {
        return px >= this.x && px <= this.x + this.width
                && py >= this.y && py <= this.y + this.height;
    }

    public UiRect inset(float dx, float dy) {
        return new UiRect(this.x + dx, this.y + dy, this.width - dx * 2.0F, this.height - dy * 2.0F);
    }
}
