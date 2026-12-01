package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.cc.RotationHandler;
import cr7.mentality.cc.utils.CorrectionMode;
import cr7.mentality.cc.utils.MovementCorrection;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.EnumSetting;

public final class MoveFix extends Module {

    public static MoveFix INSTANCE;

    public final EnumSetting<CorrectionMode> mode = enumSetting("Mode", CorrectionMode.SILENT);

    public MoveFix() {
        super("MoveFix", "s", Category.MOVEMENT);
        sub("Basic");
        INSTANCE = this;
        setEnabled(true);
    }

    @Override
    protected void onDisable() {
        setEnabled(true);
    }

    @EventTarget
    public void onInput(PlayerInputEvent event) {
        if (!inGame() || player() == null) return;
        if (!RotationHandler.isActive()) return;
        CorrectionMode effectiveMode = this.mode.getValue();

        String customModeStr = RotationHandler.getMoveCorrection();
        if (customModeStr != null && !customModeStr.equalsIgnoreCase("Default")) {
            CorrectionMode custom = CorrectionMode.fromString(customModeStr);
            if (custom != null) {
                effectiveMode = custom;
            }
        }

        MovementCorrection.handleInput(event, effectiveMode, RotationHandler.getTargetEntity());
    }
}