package cr7.mentality.kitty.module.cosmetic;

import java.util.ArrayList;
import java.util.List;

public final class Cosmetics {
    private static final List<Cosmetic> ALL = new ArrayList<>();

    private Cosmetics() {}

    public static void register(Cosmetic cosmetic) {
        if (cosmetic != null && !ALL.contains(cosmetic)) {
            ALL.add(cosmetic);
        }
    }

    public static List<Cosmetic> all() {
        return ALL;
    }
}
