package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.cc.RotationHandler;
import net.minecraft.client.CameraType;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;


public class FreeLook extends Module {

    public static FreeLook INSTANCE;


    public static float cameraYaw = 0.0F;
    public static float cameraPitch = 0.0F;

    private boolean active = false;
    private CameraType previousCameraType = CameraType.FIRST_PERSON;

    public FreeLook() {
        super("FreeLook", "Свободный обзор камеры", Category.RENDER);sub("Cosmetic");
        INSTANCE = this;
    }
    @Override
    public void onEnable(){
        if (screen()!= null ||mc.player == null || mc.getWindow() == null) {
            if (active) stopFreeLook();
            return;
        }
        if( !active){
            startFreeLook();
        }
    }


    public void startFreeLook() {
        if (screen()!= null ||   active || mc.player == null) return;
        active = true;

        previousCameraType = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);

        if (RotationHandler.isActive()) {
            cameraYaw = RotationHandler.getFreeYaw();
            cameraPitch = RotationHandler.getFreePitch();
        } else {
            cameraYaw = mc.player.getYRot();
            cameraPitch = mc.player.getXRot();
        }
    }

    public void stopFreeLook() {
        if (!active) return;
        active = false;

        if (mc.options != null) {
            mc.options.setCameraType(previousCameraType);
        }
    }

    public void handleTurn(double yRot, double xRot) {
        if (!active) return;

        float sensFactor = 0.15F;
        float deltaYaw = (float) yRot * sensFactor * ( 1.0F);
        float deltaPitch = (float) xRot * sensFactor * (1.0F);

        cameraYaw += deltaYaw;
        cameraPitch = Mth.clamp(cameraPitch + deltaPitch, -90.0F, 90.0F);
    }

    public boolean isActive() {
        return isEnabled() && active;
    }

    @Override
    protected void onDisable() {
        stopFreeLook();
    }


}