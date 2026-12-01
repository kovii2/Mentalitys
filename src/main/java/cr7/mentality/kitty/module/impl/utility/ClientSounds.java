package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.auxiliary.client.sounds.MySoundEvents;
import cr7.mentality.auxiliary.client.sounds.SoundUtil;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;


public class ClientSounds extends Module {
    public static ClientSounds INSTANCE;

    public final CheckBox moduleSound = checkbox("Module Sound", true);
    public final ModeSetting soundPack = mode("Sound Pack", "Default",
            "Default", "Nurik", "Pop", "Pop 2", "Thunder", "Catlean",
            "Basic", "VL", "Ori", "Tone", "Speech","Vk"
    );
    public final SliderSetting volume = slider("Volume", 0.6f, 0.1f, 1.5f, 0.05f);
    public final SliderSetting pitch = slider("Pitch", 1.0f, 0.5f, 2.0f, 0.1f);

    public ClientSounds() {
        super("ClientSounds", "Саунд", Category.UTILITY);sub("Misc");
        INSTANCE = this;
    }
    public static void playToggleSound(boolean enabled) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || !INSTANCE.moduleSound.getValue()) {
            return;
        }
        INSTANCE.play(enabled);
    }

    private void play(boolean enabled) {
        float currentVolume = volume.getValue();
        float currentPitch = pitch.getValue();
        String mode = soundPack.getValue();
        switch (mode) {
            case "Default" -> SoundUtil.playSound(enabled ? MySoundEvents.MODULE_ON : MySoundEvents.MODULE_OFF, currentVolume, currentPitch);
            case "Nurik"   -> SoundUtil.playSound(enabled ? MySoundEvents.MODULE_ENABLE : MySoundEvents.MODULE_DISABLE, currentVolume, currentPitch);
            case "Pop"     -> SoundUtil.playSound(enabled ? MySoundEvents.MODULE_ENABLE1 : MySoundEvents.MODULE_DISABLE1, currentVolume, currentPitch);
            case "Pop 2"   -> SoundUtil.playSound(enabled ? MySoundEvents.MODULE_ENABLE2 : MySoundEvents.MODULE_DISABLE2, currentVolume, currentPitch);
            case "Thunder" -> SoundUtil.playSound(enabled ? MySoundEvents.ENABLE : MySoundEvents.DISABLE, currentVolume, currentPitch);
            case "Catlean" -> SoundUtil.playSound(enabled ? MySoundEvents.MODULE_ON1 : MySoundEvents.MODULE_OFF1, currentVolume, currentPitch);
            case "Basic"   -> SoundUtil.playSound(enabled ? MySoundEvents.ENABLE_BASIC : MySoundEvents.DISABLE_BASIC, currentVolume, currentPitch);
            case "VL"      -> SoundUtil.playSound(enabled ? MySoundEvents.ENABLE_VL : MySoundEvents.DISABLE_VL, currentVolume, currentPitch);
            case "Ori"     -> SoundUtil.playSound(enabled ? MySoundEvents.ENABLE_ORI : MySoundEvents.DISABLE_ORI, currentVolume, currentPitch);
            case "Tone"    -> SoundUtil.playSound(enabled ? MySoundEvents.ENABLE_TONE : MySoundEvents.DISABLE_TONE, currentVolume, currentPitch);
            case "Speech"  -> SoundUtil.playSound(enabled ? MySoundEvents.ENABLE_SPEECH : MySoundEvents.DISABLE_SPEECH, currentVolume, currentPitch);
            case "Vk"->SoundUtil.playSound(enabled? MySoundEvents.ENABLEV:MySoundEvents.DISABLEV,currentVolume,currentPitch);
        }
    }
}