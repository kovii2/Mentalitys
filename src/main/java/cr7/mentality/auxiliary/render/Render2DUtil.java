package cr7.mentality.auxiliary.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import cr7.mentality.enjoy.mixin.accessor.GuiGraphicsExtractorAccessor;
import cr7.mentality.enjoy.RenderExtend;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import static cr7.mentality.IMinecraft.mc;


public final class Render2DUtil {
    private static final List<GuiElementRenderState> QUEUED = new ArrayList<>(128);
    private static final Deque<ScreenRectangle> SCISSORS = new ArrayDeque<>();

    private static final java.util.Map<Long, ScreenRectangle> SCISSOR_CACHE = new java.util.HashMap<>();

    private static ScreenRectangle cachedScissor(int x, int y, int width, int height) {
        long key = ((long) (x & 0x3FFF) << 48) | ((long) (y & 0x3FFF) << 34)
                | ((long) (width & 0x3FFF) << 17) | (height & 0x1FFFF);
        ScreenRectangle cached = SCISSOR_CACHE.get(key);
        if (cached != null) return cached;
        ScreenRectangle created = new ScreenRectangle(x, y, width, height);
        if (SCISSOR_CACHE.size() > 512) SCISSOR_CACHE.clear();
        SCISSOR_CACHE.put(key, created);
        return created;
    }

    public static void beginFrame() {
        QUEUED.clear();
        SCISSORS.clear();
    }

    public static void pushScissor(float x, float y, float width, float height) {
        int scissorX = Math.round(x);
        int scissorY = Math.round(y);
        int scissorWidth = Math.max(0, Math.round(x + width) - scissorX);
        int scissorHeight = Math.max(0, Math.round(y + height) - scissorY);
        ScreenRectangle next = cachedScissor(scissorX, scissorY, scissorWidth, scissorHeight);

        if (!SCISSORS.isEmpty()) {
            next = SCISSORS.peek().intersection(next);
            if (next == null) next = ScreenRectangle.empty();
        }

        if (next.width() > 0 && next.height() > 0) {
            int left = Math.max(0, next.left());
            int top = Math.max(0, next.top());
            int clampedWidth = next.right() - left;
            int clampedHeight = next.bottom() - top;
            next = clampedWidth > 0 && clampedHeight > 0
                    ? new ScreenRectangle(left, top, clampedWidth, clampedHeight)
                    : ScreenRectangle.empty();
        }

        if (next.width() > 0 && next.height() > 0) {
            var window = mc.getWindow();
            ScreenRectangle screen = cachedScissor(0, 0, window.getGuiScaledWidth(), window.getGuiScaledHeight());
            if (screen.intersection(next) == null) {
                next = ScreenRectangle.empty();
            }
        }

        SCISSORS.push(next);
    }

    public static void popScissor() {
        if (!SCISSORS.isEmpty()) {
            SCISSORS.pop();
        }
    }

    public static ScreenRectangle currentScissor() {
        return SCISSORS.peek();
    }

    public static boolean hasEmptyScissor() {
        ScreenRectangle scissor = currentScissor();
        return scissor != null && (scissor.width() <= 0 || scissor.height() <= 0);
    }

    public static void flush() {
        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor == null) {
            QUEUED.clear();
            return;
        }

        GuiGraphicsExtractorAccessor accessor = (GuiGraphicsExtractorAccessor) extractor;
        for (GuiElementRenderState state : QUEUED) {
            accessor.getGuiRenderState().addGuiElement(state);
        }
        QUEUED.clear();
    }

    public static void queue(GuiElementRenderState state) {
        if (hasEmptyScissor()) return;
        QUEUED.add(state);
    }
}