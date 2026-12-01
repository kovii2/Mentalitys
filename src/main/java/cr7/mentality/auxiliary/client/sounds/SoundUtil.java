package cr7.mentality.auxiliary.client.sounds;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

import static cr7.mentality.IMinecraft.mc;


public class SoundUtil {

    public static void playSound(SoundEvent sound, float volume, float pitch) {
        if (sound == null || mc.getSoundManager() == null || volume <= 0.0F) return;
        if (volume <= 1.0F) {mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));return;}
        while (volume > 1.0F) {mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 1.0F));volume -= 1.0F;}
        if (volume > 0.05F) {mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));}
    }
}