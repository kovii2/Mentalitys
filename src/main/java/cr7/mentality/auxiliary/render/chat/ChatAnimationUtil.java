package cr7.mentality.auxiliary.render.chat;

import lombok.Getter;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.WeakHashMap;

public final class ChatAnimationUtil {

    private static final Map<GuiMessage.Line, Long> lineSpawnTimes = new WeakHashMap<>();

    private static boolean chatScreenOpen = false;
    @Getter
    private static boolean chatScreenClosing = false;
    private static long chatOpenTime = 0L;
    private static long chatCloseTime = 0L;

    private static long pushStartTime = 0L;
    private static float pushLinesOffset = 0.0F;

    private ChatAnimationUtil() {}

    public static void reset() {
        lineSpawnTimes.clear();
        chatScreenOpen = false;
        chatScreenClosing = false;
        chatOpenTime = 0L;
        chatCloseTime = 0L;
        pushStartTime = 0L;
        pushLinesOffset = 0.0F;
    }

    public static void onChatScreenOpen() {
        chatScreenOpen = true;
        chatScreenClosing = false;
        chatOpenTime = System.currentTimeMillis();
        chatCloseTime = 0L;
    }

    public static void onChatScreenStartClose() {
        chatScreenClosing = true;
        chatCloseTime = System.currentTimeMillis();
    }

    public static void onChatScreenClose() {
        chatScreenOpen = false;
        chatScreenClosing = false;
        chatOpenTime = 0L;
        chatCloseTime = 0L;
    }

    public static void stopPush() {
        pushLinesOffset = 0.0F;
        pushStartTime = 0L;
    }

    public static void messageAdded(GuiMessage message, int lineCount, boolean scrolled) {
        long now = System.currentTimeMillis();
        if (!scrolled && lineCount > 0) {
            pushLinesOffset += lineCount;
            pushStartTime = now;
        }
    }

    public static void recordLineSpawn(GuiMessage.Line line) {
        lineSpawnTimes.putIfAbsent(line, System.currentTimeMillis());
    }

    public static void updateChatMode(boolean isOpen, boolean scrolled) {
        if (isOpen && !chatScreenOpen && !chatScreenClosing) {
            onChatScreenOpen();
        } else if (!isOpen && chatScreenOpen && !chatScreenClosing) {
            onChatScreenClose();
        }

        if (scrolled) {
            stopPush();
        }
    }

    public static float easeOutCubic(float x) {
        float clamped = Mth.clamp(x, 0.0F, 1.0F);
        return 1.0F - (float) Math.pow(1.0F - clamped, 3.0);
    }

    public static float easeInCubic(float x) {
        float clamped = Mth.clamp(x, 0.0F, 1.0F);
        return clamped * clamped * clamped;
    }

    public static float getChatOpenProgress(float durationMs) {
        if (!chatScreenOpen || chatOpenTime == 0L) return 1.0F;
        long now = System.currentTimeMillis();
        float elapsed = (float) (now - chatOpenTime);
        if (elapsed >= durationMs) {
            return 1.0F;
        }
        return easeOutCubic(elapsed / Math.max(10.0F, durationMs));
    }

    public static float getChatCloseProgress(float durationMs) {
        if (!chatScreenClosing || chatCloseTime == 0L) return 1.0F;
        long now = System.currentTimeMillis();
        float elapsed = (float) (now - chatCloseTime);
        if (elapsed >= durationMs) {
            return 1.0F;
        }
        return easeInCubic(elapsed / Math.max(10.0F, durationMs));
    }


    public static float horizontalOffset(GuiMessage.Line line, float distance, float durationMs, int currentTicks) {
        if (distance <= 0.0F) return 0.0F;

        boolean wasHiddenOnHud = (currentTicks - line.addedTime()) >= 200;

        if (chatScreenOpen && wasHiddenOnHud) {
            if (chatScreenClosing) {
                float closeProgress = getChatCloseProgress(durationMs);
                return -distance * closeProgress;
            }
            float openProgress = getChatOpenProgress(durationMs);
            if (openProgress < 1.0F) {
                return -distance * (1.0F - openProgress);
            }
            return 0.0F;
        }

        Long spawn = lineSpawnTimes.get(line);
        if (spawn != null) {
            long now = System.currentTimeMillis();
            float elapsed = (float) (now - spawn);
            if (elapsed < durationMs) {
                float progress = easeOutCubic(elapsed / Math.max(10.0F, durationMs));
                return -distance * (1.0F - progress);
            }
        }

        return 0.0F;
    }


    public static float verticalOffset(GuiMessage.Line line, int lineHeight, float durationMs) {
        long now = System.currentTimeMillis();
        float offset = 0.0F;
        float slideDist = 28.0F;

        if (chatScreenClosing) {
            float closeProgress = getChatCloseProgress(durationMs);
            offset += closeProgress * slideDist;
        } else if (chatScreenOpen) {
            float openProgress = getChatOpenProgress(durationMs);
            if (openProgress < 1.0F) {
                offset += (1.0F - openProgress) * slideDist;
            }
        }

        if (pushStartTime != 0L && pushLinesOffset > 0.0F) {
            Long spawn = lineSpawnTimes.get(line);
            if (spawn == null || spawn < pushStartTime) {
                float progress = (now - pushStartTime) / Math.max(10.0F, durationMs);
                if (progress >= 1.0F) {
                    pushLinesOffset = 0.0F;
                } else {
                    offset += (pushLinesOffset * lineHeight) * (1.0F - easeOutCubic(progress));
                }
            }
        }

        return offset;
    }

    public static float alphaProgress(GuiMessage.Line line, float durationMs, int currentTicks) {
        long now = System.currentTimeMillis();
        boolean wasHiddenOnHud = (currentTicks - line.addedTime()) >= 200;

        if (chatScreenOpen && wasHiddenOnHud) {
            if (chatScreenClosing) {
                return Math.max(0.0F, 1.0F - getChatCloseProgress(durationMs));
            }
            return getChatOpenProgress(durationMs);
        }

        Long spawn = lineSpawnTimes.get(line);
        if (spawn != null) {
            float progress = (now - spawn) / Math.max(10.0F, durationMs);
            return easeOutCubic(progress);
        }

        return 1.0F;
    }
}