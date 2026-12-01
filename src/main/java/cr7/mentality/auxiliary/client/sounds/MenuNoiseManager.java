package cr7.mentality.auxiliary.client.sounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import static cr7.mentality.IMinecraft.mc;


public class MenuNoiseManager {
    private static NoiseSound currentSound = null;

    public static void play() {
        if (mc.getSoundManager() == null) return;

        if (currentSound != null && !currentSound.isStopped() && mc.getSoundManager().isActive(currentSound)) {
            currentSound.fadeIn();
            return;
        }

        if (currentSound != null) {
            currentSound.forceStop();
            mc.getSoundManager().stop(currentSound);
            currentSound = null;
        }

        if (MySoundEvents.MAIN_NOISE != null) {
            currentSound = new NoiseSound(MySoundEvents.MAIN_NOISE);
            mc.getSoundManager().play(currentSound);
        }
    }

    public static void fadeOut() {
        if (currentSound != null && !currentSound.isStopped()) {
            currentSound.fadeOut();
        }
    }

    private static class NoiseSound extends AbstractTickableSoundInstance {
        private boolean fadingOut = false;
        private final float maxVolume = 0.75F;

        protected NoiseSound(SoundEvent soundEvent) {
            super(soundEvent, SoundSource.MASTER, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.05F;
            this.pitch = 1.0F;
            this.relative = true;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (this.fadingOut) {
                this.volume = Math.max(0.0F, this.volume - 0.05F);
                if (this.volume <= 0.01F) {
                    this.stop();
                }
            } else {
                if (this.volume < this.maxVolume) {
                    this.volume = Math.min(this.maxVolume, this.volume + 0.04F);
                }
            }
        }

        public void fadeOut() {
            this.fadingOut = true;
        }

        public void fadeIn() {
            this.fadingOut = false;
        }

        public void forceStop() {
            this.stop();
        }
    }
}