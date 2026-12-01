package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.combat.AuraModule;
import cr7.mentality.kitty.module.settings.impl.CheckBox;

public final class NoInteract extends Module {

    public static NoInteract INSTANCE;

    public final CheckBox onlyAura = checkbox("Только с Аурой", false);

    public NoInteract() {
        super("NoInteract", "Не дает контакт с блоками и объектами", Category.UTILITY);sub("Misc");
        INSTANCE = this;
    }

    public boolean shouldBlock() {
        if (!isEnabled()) return false;
        if (onlyAura.getValue()) {
            return AuraModule.INSTANCE != null && AuraModule.INSTANCE.isEnabled();
        }
        return true;
    }
}