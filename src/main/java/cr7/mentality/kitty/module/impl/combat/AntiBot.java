package cr7.mentality.kitty.module.impl.combat;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;

public class AntiBot extends Module {
    public static AntiBot INSTANCE;
    public AntiBot(){super("AntiBot","Ботики не", Category.COMBAT);INSTANCE = this;sub("Basic");}

}
