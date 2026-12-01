package cr7.mentality.kitty.module.impl.utility;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.client.Options;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

public class Zoom extends Module {
    public static Zoom instance;
    public final BindSetting zoomKey =bind("Кнопка зума", KeyUtil.UNBOUND);
    public final SliderSetting multiplier = slider("Кратность",1,1.5f,10,0.5f);
    public final SliderSetting smooth = slider("Плавность",0.5f,0,1,0.05f);
    public final CheckBox lowerSensitivity = checkbox("Меньше чувствительность",false);
    public float current;
    public long lastNanos;
    public boolean sensApplied;
    public double savedSensitivity;

    public Zoom() {
        super("Zoom","ss", Category.UTILITY);instance = this;sub("Misc");
    }


    @Override
    public void onDisable() {
        super.onDisable();
        if (this.current <= 0.001F) {
            this.restoreSensitivity();
        }
    }

    public static float fovFactor() {
        Zoom self = instance;
        return self == null ? 1.0F : self.tickFactor();
    }

    public float tickFactor() {
        long now = System.nanoTime();
        float dt = this.lastNanos == 0L ? 0.0F : Math.min(0.1F, (float)(now - this.lastNanos) / 1.0E9F);
        this.lastNanos = now;
        float target = this.isEnabled() && this.zoomHeld() ? 1.0F : 0.0F;
        float rate = Mth.lerp(this.smooth.getValue(), 34.0F, 4.5F);
        float ease = dt <= 0.0F ? 1.0F : 1.0F - (float)Math.exp(-rate * dt);
        this.current = this.current + (target - this.current) * ease;
        if (this.current < 6.0E-4F) {
            this.current = 0.0F;
        }

        float ratio = this.ratio();
        this.updateSensitivity(ratio);
        return ratio;
    }

    public float ratio() {
        float mult = Math.max(1.0F, this.multiplier.getValue());
        return Mth.lerp(this.current, 1.0F, 1.0F / mult);
    }

    public static boolean handleScroll(double scrollY) {
        Zoom self = instance;
        if (self != null && scrollY != 0.0 && self.isEnabled() && self.zoomHeld()) {
            float step = self.multiplier.get();
            float value = self.multiplier.getValue() + (scrollY > 0.0 ? step : -step);
            self.multiplier.setValue(Mth.clamp(value, self.multiplier.getMin(), self.multiplier.getMax()));
            return true;
        } else {
            return false;
        }
    }

    public boolean zoomHeld() {
        if (mc.gui.screen() != null) {
            return false;
        } else {
            int key = this.zoomKey.get(0);
            Window window = mc.getWindow();
            if (key == -1 || window == null) {
                return false;
            } else {
                return key >= 0 && key <= 7 ? GLFW.glfwGetMouseButton(window.handle(), key) == 1 : InputConstants.isKeyDown(window, key);
            }
        }
    }

    public void updateSensitivity(float ratio) {
        Options opts = mc.options;
        if (opts != null) {
            if (this.lowerSensitivity.getValue() && this.current > 0.001F) {
                if (!this.sensApplied) {
                    this.savedSensitivity = (Double)opts.sensitivity().get();
                    this.sensApplied = true;
                }

                opts.sensitivity().set(this.savedSensitivity * ratio);
            } else if (this.sensApplied) {
                this.restoreSensitivity();
            }
        }
    }

    public void restoreSensitivity() {
        Options opts = mc.options;
        if (this.sensApplied && opts != null) {
            opts.sensitivity().set(this.savedSensitivity);
        }

        this.sensApplied = false;
    }
}
