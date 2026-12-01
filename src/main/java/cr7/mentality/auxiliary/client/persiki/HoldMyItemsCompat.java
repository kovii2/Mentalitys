package cr7.mentality.auxiliary.client.persiki;

import cr7.mentality.IMinecraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import cr7.mentality.kitty.module.impl.render.HoldMyItems;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;


public final class HoldMyItemsCompat implements IMinecraft {
    private static long forceGroundStyleUntil;

    private HoldMyItemsCompat() {
    }

    public static void updateHmiState(boolean enabled) {
        String[] targets = {
                "com.holdmylua.source.HoldMyItems",
                "com.holdmylua.source.render.HoldMyItemsRenderer",
                "com.holdmylua.source.render.FirstPersonRenderer"
        };
        for (String target : targets) {
            try {
                Class<?> clazz = Class.forName(target, false, HoldMyItemsCompat.class.getClassLoader());
                for (Field field : clazz.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) && field.getType() == boolean.class) {
                        field.setAccessible(true);
                        field.setBoolean(null, enabled);
                    }
                }
            } catch (Throwable ignored) {
            }
        }
    }
    public static boolean shouldUseGroundAttackStyle(AbstractClientPlayer player) {
        return HoldMyItems.isActive()
                && player != null
                && player ==mc.player
                && System.nanoTime() < forceGroundStyleUntil;
    }

}