package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;


public final class AntiPush extends Module {

    public static AntiPush INSTANCE;
    public final MultiModeSetting modes = multiMode("No push","Entity","Blocks","Water");

    public AntiPush() {
        super("AntiPush", "Убирает толкание от чего-то", Category.UTILITY);sub("Player");
        INSTANCE = this;
    }

}