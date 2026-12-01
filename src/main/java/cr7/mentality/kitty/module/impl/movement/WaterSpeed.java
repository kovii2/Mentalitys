package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;


public class WaterSpeed extends Module {
    public static WaterSpeed INSTANCE;
    public WaterSpeed(){super("WaterSpeed","Хз легитные вроде много где ще робят", Category.MOVEMENT);sub("Rage") ; INSTANCE = this;}
}
