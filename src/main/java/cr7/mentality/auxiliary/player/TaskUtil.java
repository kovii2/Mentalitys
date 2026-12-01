package cr7.mentality.auxiliary.player;

import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static cr7.mentality.IMinecraft.mc;

public final class TaskUtil {

    public static final TaskUtil INSTANCE = new TaskUtil();

    private static final List<ScheduledTask> PRE_TASKS = new CopyOnWriteArrayList<>();
    private static final List<ScheduledTask> POST_TASKS = new CopyOnWriteArrayList<>();

    private record ScheduledTask(int ticksToWait, Runnable action, int[] timer) {}

    static {
        EventManager.register(INSTANCE);
    }

    private TaskUtil() {}

    public static void addTask(int delayTicks, Runnable action) {
        if (delayTicks <= 0) {
            action.run();
            return;
        }
        PRE_TASKS.add(new ScheduledTask(delayTicks, action, new int[]{0}));
    }


    public static void addPostTask(int delayTicks, Runnable action) {
        if (delayTicks <= 0) {
            action.run();
            return;
        }
        POST_TASKS.add(new ScheduledTask(delayTicks, action, new int[]{0}));
    }

    public static boolean hasTasks() {
        return !PRE_TASKS.isEmpty() || !POST_TASKS.isEmpty();
    }

    public static void clear() {
        PRE_TASKS.clear();
        POST_TASKS.clear();
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (mc.player == null || mc.level == null) {
            clear();
            return;
        }

        List<ScheduledTask> targetList = event.getPhase() == PlayerTickEvent.Phase.PRE ? PRE_TASKS : POST_TASKS;

        if (!targetList.isEmpty()) {
            targetList.removeIf(task -> {
                task.timer()[0]++;
                if (task.timer()[0] >= task.ticksToWait()) {
                    task.action().run();
                    return true;
                }
                return false;
            });
        }
    }
}