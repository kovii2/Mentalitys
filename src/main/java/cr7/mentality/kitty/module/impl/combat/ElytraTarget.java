package cr7.mentality.kitty.module.impl.combat;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import lombok.Getter;

@Getter
public class ElytraTarget extends Module {
    public static ElytraTarget INSTANCE;

    public ElytraTarget() {
        super("ElytraTarget", "Предикт на эликах виу виу пиу пиу", Category.MOVEMENT);
        INSTANCE = this;sub("Basic");
    }
}