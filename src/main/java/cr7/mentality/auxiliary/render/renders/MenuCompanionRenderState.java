package cr7.mentality.auxiliary.render.renders;

import cr7.mentality.IMinecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2fc;


public abstract class MenuCompanionRenderState implements GuiElementRenderState, IMinecraft {
    private final float m00, m01, m10, m11, m20, m21;
    private final ScreenRectangle bounds;
    private final ScreenRectangle scissor;

    public record Box(float x, float y, float width, float height) {
    }

    protected MenuCompanionRenderState(Matrix3x2fc pose, ScreenRectangle scissor, Box box) {
        this(pose, scissor, box.x(), box.y(), box.width(), box.height());
    }

    protected MenuCompanionRenderState(Matrix3x2fc pose, ScreenRectangle scissor, float x, float y, float width, float height) {
        this.m00 = pose.m00();
        this.m01 = pose.m01();
        this.m10 = pose.m10();
        this.m11 = pose.m11();
        this.m20 = pose.m20();
        this.m21 = pose.m21();
        this.scissor = scissor;
        this.bounds = transformBounds(pose, x, y, width, height);
    }

    private static ScreenRectangle transformBounds(Matrix3x2fc pose, float x, float y, float width, float height) {
        float x0 = Math.round(x);
        float y0 = Math.round(y);
        float x1 = x0 + Math.max(1, Math.round(width));
        float y1 = y0 + Math.max(1, Math.round(height));

        float ax = pose.m00() * x0 + pose.m10() * y0 + pose.m20();
        float ay = pose.m01() * x0 + pose.m11() * y0 + pose.m21();
        float bx = pose.m00() * x1 + pose.m10() * y0 + pose.m20();
        float by = pose.m01() * x1 + pose.m11() * y0 + pose.m21();
        float cx = pose.m00() * x0 + pose.m10() * y1 + pose.m20();
        float cy = pose.m01() * x0 + pose.m11() * y1 + pose.m21();
        float dx = pose.m00() * x1 + pose.m10() * y1 + pose.m20();
        float dy = pose.m01() * x1 + pose.m11() * y1 + pose.m21();

        float minX = Math.min(Math.min(ax, bx), Math.min(cx, dx));
        float minY = Math.min(Math.min(ay, by), Math.min(cy, dy));
        float maxX = Math.max(Math.max(ax, bx), Math.max(cx, dx));
        float maxY = Math.max(Math.max(ay, by), Math.max(cy, dy));

        int left = Math.round(minX);
        int top = Math.round(minY);
        return new ScreenRectangle(
                left,
                top,
                Math.max(1, Math.round(maxX) - left),
                Math.max(1, Math.round(maxY) - top)
        );
    }

    protected final float transformX(float x, float y) {
        return this.m00 * x + this.m10 * y + this.m20;
    }

    protected final float transformY(float x, float y) {
        return this.m01 * x + this.m11 * y + this.m21;
    }

    @Override
    public final ScreenRectangle scissorArea() {
        return this.scissor;
    }

    @Override
    public final ScreenRectangle bounds() {
        return this.bounds;
    }
}