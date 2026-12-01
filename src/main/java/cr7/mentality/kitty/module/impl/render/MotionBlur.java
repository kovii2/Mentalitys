package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

// в пизду хуй знает че делать под Vulcan я тупи тупи манки
public final class MotionBlur extends Module {

    private final SliderSetting strength = slider("Сила", 0.55f, 0.0f, 0.9f, 0.05f);
    private final CheckBox dynamicBlur = checkbox("Динамический", true);
    private final CheckBox onDamage = checkbox("Больше при уроне", true);
    private final SliderSetting damageBoost = slider("Буст при уроне", 0.35f, 0.0f, 0.6f, 0.05f).visible(onDamage::getValue);

    private float lastYaw;
    private float lastPitch;
    private boolean hasAngles;
    private float smoothedMotion = 0.0f;
    private long lastFrameTime = System.nanoTime();

    public MotionBlur() {
        super("MotionBlur", "Плавное размытие экрана", Category.RENDER);
        sub("Display");
    }

    public record Frame(float strength, float motionX, float motionY) { }

    public Frame frame() {
        if (mc.player == null || mc.options == null) return new Frame(0.0f, 0.0f, 0.0f);

        long now = System.nanoTime();
        float delta = (now - lastFrameTime) / 1_000_000_000.0f;
        lastFrameTime = now;
        delta = Math.max(0.0001f, Math.min(delta, 0.1f));

        float yaw = mc.player.getYRot();
        float pitch = mc.player.getXRot();
        if (!hasAngles) {
            lastYaw = yaw;
            lastPitch = pitch;
            hasAngles = true;
        }

        float deltaYaw = wrapDegrees(yaw - lastYaw);
        float deltaPitch = pitch - lastPitch;
        lastYaw = yaw;
        lastPitch = pitch;

        double fov = mc.options.fov().get();
        double tanHalfV = Math.max(0.0001, Math.tan(Math.toRadians(fov) * 0.5));
        double aspect = (double) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        double tanHalfH = Math.max(0.0001, tanHalfV * aspect);

        float motionX = (float) (Math.toRadians(deltaYaw) / (2.0 * tanHalfH));
        float motionY = (float) (Math.toRadians(deltaPitch) / (2.0 * tanHalfV));

        float length = (float) Math.sqrt(motionX * motionX + motionY * motionY);
        if (length > 0.12f) {
            float scale = 0.12f / length;
            motionX *= scale;
            motionY *= scale;
        }

        float baseStrength = strength.getValue();

        if (dynamicBlur.getValue()) {
            float angularSpeed = (Math.abs(deltaYaw) + Math.abs(deltaPitch)) / delta;
            float target = Math.min(angularSpeed / 500.0f, 1.0f);
            float rise = 1.0f - (float) Math.exp(-delta * 20.0f);
            float fall = 1.0f - (float) Math.exp(-delta * 7.0f);
            smoothedMotion += (target - smoothedMotion) * (target > smoothedMotion ? rise : fall);
            baseStrength *= 0.25f + 0.75f * smoothedMotion;
        }

        if (onDamage.getValue() && mc.player.hurtTime > 0) {
            baseStrength += damageBoost.getValue() * (mc.player.hurtTime / 10.0f);
        }

        float normalized = 1.0f - (float) Math.pow(1.0 - Math.clamp(baseStrength, 0.0f, 0.92f), delta * 60.0);
        return new Frame(Math.clamp(normalized, 0.0f, 0.92f), motionX, motionY);
    }

    private static float wrapDegrees(float degrees) {
        float result = degrees % 360.0f;
        if (result >= 180.0f) result -= 360.0f;
        if (result < -180.0f) result += 360.0f;
        return result;
    }

    @Override
    protected void onDisable() {
        hasAngles = false;
        smoothedMotion = 0.0f;
        lastFrameTime = System.nanoTime();
    }
}
