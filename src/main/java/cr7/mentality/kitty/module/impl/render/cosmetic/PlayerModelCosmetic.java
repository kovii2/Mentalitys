package cr7.mentality.kitty.module.impl.render.cosmetic;

import cr7.mentality.kitty.module.cosmetic.Cosmetic;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;

public class PlayerModelCosmetic extends Cosmetic {
    public static final String NORMAL = "Обычная";
    public static final String SMALL = "Маленькая";

    public static final String VARIANT_NEW = "Средни";
    public static final String VARIANT_OLD = "Поменьше";

    public static final float SMALL_SCALE = 0.72F;
    public static final float SMALL_SCALE_OLD = 0.50F;

    public static PlayerModelCosmetic INSTANCE;

    public final ModeSetting size;
    public final ModeSetting variant;

    public PlayerModelCosmetic() {
        super("Модель", "Размер собственной модели игрока");
        INSTANCE = this;
        this.size = mode("Модель", NORMAL, NORMAL, SMALL);
        this.variant = mode("Вариант", VARIANT_NEW, VARIANT_NEW, VARIANT_OLD);
    }

    public boolean isSmall() {
        return this.size != null && SMALL.equalsIgnoreCase(this.size.getValue());
    }

    public boolean isOld() {
        return this.variant != null && VARIANT_OLD.equalsIgnoreCase(this.variant.getValue());
    }

    public float scale() {
        if (!isSmall()) return 1.0F;
        return isOld() ? SMALL_SCALE_OLD : SMALL_SCALE;
    }
}
