package cr7.mentality.auxiliary.player;

import cr7.mentality.enjoy.event.EventManager;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.SetSprintEvent;
import cr7.mentality.enjoy.event.list.SprintEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MoveBlockUtility {

    public static final MoveBlockUtility INSTANCE = new MoveBlockUtility();

    private static final Map<Object, Integer> freezeLocks = new ConcurrentHashMap<>();
    private static final Map<Object, Integer> sprintBlockLocks = new ConcurrentHashMap<>();

    static {
        EventManager.register(INSTANCE);
    }

    private MoveBlockUtility() {
    }

    @EventTarget
    public void onSprint(SprintEvent event) {
        if (isSprintBlocked()) {
            event.setSprinting(false);
        }
    }

    @EventTarget
    public void onSetSprint(SetSprintEvent event) {
        if (isSprintBlocked()) {
            event.setSprint(false);
        }
    }

    public static void freeze(Object owner, int ticks) {
        if (owner != null && ticks > 0) {
            freezeLocks.put(owner, ticks);
        }
    }

    public static void blockSprint(Object owner, int ticks) {
        if (owner != null && ticks > 0) {
            sprintBlockLocks.put(owner, ticks);
        }
    }

    public static void unblock(Object owner) {
        if (owner != null) {
            freezeLocks.remove(owner);
            sprintBlockLocks.remove(owner);
        }
    }

    public static void unblockAll() {
        freezeLocks.clear();
        sprintBlockLocks.clear();
    }

    public static boolean isFrozen() {
        return !freezeLocks.isEmpty();
    }

    public static boolean isSprintBlocked() {
        return !sprintBlockLocks.isEmpty() || isFrozen();
    }

    public static void onTick() {
        if (!freezeLocks.isEmpty()) {
            for (Object key : freezeLocks.keySet()) {
                freezeLocks.computeIfPresent(key, (k, val) -> (val <= 1) ? null : val - 1);
            }
        }

        if (!sprintBlockLocks.isEmpty()) {
            for (Object key : sprintBlockLocks.keySet()) {
                sprintBlockLocks.computeIfPresent(key, (k, val) -> (val <= 1) ? null : val - 1);
            }
        }
    }
}