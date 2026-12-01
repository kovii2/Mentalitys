package cr7.mentality.kitty.module.impl.utility;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;

import java.util.HashMap;
import java.util.Map;

public class PhysicSound extends Module {
    public static PhysicSound INSTANCE;

    public final CheckBox airAbsorption = checkbox("Воздух ", true);
    public final CheckBox headShadow = checkbox("Тень головы ", true);
    public final CheckBox surround = checkbox("Объемный звук", true);
    public final CheckBox non3D = checkbox("Объем не-3D", true);
    public final CheckBox caveEcho = checkbox("Эхо пещер", true);
    public final CheckBox underwater = checkbox("Вода", true);
    public final CheckBox occlusion = checkbox("За стеной", true);

    private boolean initialized = false;
    private boolean efxSupported = false;
    private long lastContext = 0L;
    private int slotSurround = 0;
    private int slotTunnel = 0;
    private int slotCave = 0;
    private int filterUnderwater = 0;
    private final Map<Integer, Integer> dynamicSourceFilters = new HashMap<>();

    public PhysicSound() {
        super("PhysicSound", "Реалистичная физика и кинематографичный 3D звук", Category.UTILITY);
        sub("World");
        INSTANCE = this;
    }

    public void invalidate() {
        this.initialized = false;
        this.efxSupported = false;
        this.lastContext = 0L;
        this.slotSurround = 0;
        this.slotTunnel = 0;
        this.slotCave = 0;
        this.filterUnderwater = 0;
        this.dynamicSourceFilters.clear();
    }

    private void initEfx() {
        long context = ALC10.alcGetCurrentContext();
        if (context == 0L) {
            this.initialized = false;
            return;
        }

        if (context != this.lastContext) {
            this.initialized = false;
            this.lastContext = context;
        }

        if (this.initialized) return;
        this.initialized = true;

        try {
            long device = ALC10.alcGetContextsDevice(context);
            if (!ALC10.alcIsExtensionPresent(device, "ALC_EXT_EFX")) {
                this.efxSupported = false;
                return;
            }

            while (AL10.alGetError() != AL10.AL_NO_ERROR) {}

            this.filterUnderwater = EXTEfx.alGenFilters();
            EXTEfx.alFilteri(this.filterUnderwater, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
            EXTEfx.alFilterf(this.filterUnderwater, EXTEfx.AL_LOWPASS_GAIN, 0.70F);
            EXTEfx.alFilterf(this.filterUnderwater, EXTEfx.AL_LOWPASS_GAINHF, 0.04F);

            int effectSurround = EXTEfx.alGenEffects();
            EXTEfx.alEffecti(effectSurround, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_REVERB);
            EXTEfx.alEffectf(effectSurround, EXTEfx.AL_REVERB_DENSITY, 0.95F);
            EXTEfx.alEffectf(effectSurround, EXTEfx.AL_REVERB_DIFFUSION, 1.0F);
            EXTEfx.alEffectf(effectSurround, EXTEfx.AL_REVERB_GAIN, 0.38F);
            EXTEfx.alEffectf(effectSurround, EXTEfx.AL_REVERB_GAINHF, 0.90F);
            EXTEfx.alEffectf(effectSurround, EXTEfx.AL_REVERB_DECAY_TIME, 0.55F);
            EXTEfx.alEffectf(effectSurround, EXTEfx.AL_REVERB_DECAY_HFRATIO, 0.80F);
            EXTEfx.alEffectf(effectSurround, EXTEfx.AL_REVERB_REFLECTIONS_GAIN, 0.75F);
            EXTEfx.alEffectf(effectSurround, EXTEfx.AL_REVERB_LATE_REVERB_GAIN, 0.45F);

            this.slotSurround = EXTEfx.alGenAuxiliaryEffectSlots();
            EXTEfx.alAuxiliaryEffectSloti(this.slotSurround, EXTEfx.AL_EFFECTSLOT_EFFECT, effectSurround);

            int effectTunnel = EXTEfx.alGenEffects();
            EXTEfx.alEffecti(effectTunnel, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_REVERB);
            EXTEfx.alEffectf(effectTunnel, EXTEfx.AL_REVERB_DENSITY, 0.90F);
            EXTEfx.alEffectf(effectTunnel, EXTEfx.AL_REVERB_DIFFUSION, 0.85F);
            EXTEfx.alEffectf(effectTunnel, EXTEfx.AL_REVERB_GAIN, 0.42F);
            EXTEfx.alEffectf(effectTunnel, EXTEfx.AL_REVERB_GAINHF, 0.82F);
            EXTEfx.alEffectf(effectTunnel, EXTEfx.AL_REVERB_DECAY_TIME, 1.35F);
            EXTEfx.alEffectf(effectTunnel, EXTEfx.AL_REVERB_DECAY_HFRATIO, 0.70F);
            EXTEfx.alEffectf(effectTunnel, EXTEfx.AL_REVERB_REFLECTIONS_GAIN, 0.70F);
            EXTEfx.alEffectf(effectTunnel, EXTEfx.AL_REVERB_LATE_REVERB_GAIN, 0.85F);

            this.slotTunnel = EXTEfx.alGenAuxiliaryEffectSlots();
            EXTEfx.alAuxiliaryEffectSloti(this.slotTunnel, EXTEfx.AL_EFFECTSLOT_EFFECT, effectTunnel);

            int effectCave = EXTEfx.alGenEffects();
            EXTEfx.alEffecti(effectCave, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_REVERB);
            EXTEfx.alEffectf(effectCave, EXTEfx.AL_REVERB_DENSITY, 1.0F);
            EXTEfx.alEffectf(effectCave, EXTEfx.AL_REVERB_DIFFUSION, 0.98F);
            EXTEfx.alEffectf(effectCave, EXTEfx.AL_REVERB_GAIN, 0.52F);
            EXTEfx.alEffectf(effectCave, EXTEfx.AL_REVERB_GAINHF, 0.75F);
            EXTEfx.alEffectf(effectCave, EXTEfx.AL_REVERB_DECAY_TIME, 2.9F);
            EXTEfx.alEffectf(effectCave, EXTEfx.AL_REVERB_DECAY_HFRATIO, 0.60F);
            EXTEfx.alEffectf(effectCave, EXTEfx.AL_REVERB_REFLECTIONS_GAIN, 0.60F);
            EXTEfx.alEffectf(effectCave, EXTEfx.AL_REVERB_LATE_REVERB_GAIN, 1.25F);

            this.slotCave = EXTEfx.alGenAuxiliaryEffectSlots();
            EXTEfx.alAuxiliaryEffectSloti(this.slotCave, EXTEfx.AL_EFFECTSLOT_EFFECT, effectCave);

            this.efxSupported = (AL10.alGetError() == AL10.AL_NO_ERROR);
        } catch (Throwable t) {
            this.efxSupported = false;
        }
    }

    private int getOrCreateFilter(int sourceId) {
        return dynamicSourceFilters.computeIfAbsent(sourceId, id -> {
            int filter = EXTEfx.alGenFilters();
            EXTEfx.alFilteri(filter, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
            return filter;
        });
    }

    public void processAcoustics(int sourceId, SoundInstance sound) {
        if (sourceId <= 0) return;
        initEfx();
        if (!this.efxSupported) return;

        if (mc.player == null || mc.level == null || isForbidden(sound)) {
            reset(sourceId);
            return;
        }

        Vec3 playerEyes = mc.player.getEyePosition();
        boolean isRelative = sound.isRelative();
        Vec3 soundPos = isRelative ? playerEyes : new Vec3(sound.getX(), sound.getY(), sound.getZ());
        BlockPos soundBlock = BlockPos.containing(soundPos);

        double distanceSq = playerEyes.distanceToSqr(soundPos);

        if (isRelative || distanceSq < 0.7) {
            if (this.non3D.getValue() && this.surround.getValue()) {
                int filter = getOrCreateFilter(sourceId);
                EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, 1.0F);
                EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, 0.92F);
                AL10.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, filter);
                AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, this.slotSurround, 0, EXTEfx.AL_FILTER_NULL);
            } else {
                reset(sourceId);
            }
            return;
        }

        boolean inWater = mc.player.isUnderWater() || mc.level.getFluidState(soundBlock).isSource();

        float directGain = 1.0F;
        float directGainHF = 1.0F;

        if (inWater && this.underwater.getValue()) {
            AL10.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, this.filterUnderwater);
        } else {
            double distance = Math.sqrt(distanceSq);

            if (this.airAbsorption.getValue()) {
                float distRatio = (float) Mth.clamp(distance / 42.0, 0.0, 1.0);
                directGainHF *= (1.0F - (distRatio * 0.58F));
            }

            if (this.headShadow.getValue() && distance > 1.2) {
                Vec3 lookVec = mc.player.getViewVector(1.0F).normalize();
                Vec3 soundDir = soundPos.subtract(playerEyes).normalize();
                double dot = lookVec.dot(soundDir);

                if (dot < 0.2) {
                    float backFactor = (float) Mth.clamp((0.2 - dot) / 1.2, 0.0, 1.0);
                    directGainHF *= (1.0F - (backFactor * 0.28F));
                    directGain *= (1.0F - (backFactor * 0.08F));
                }
            }

            if (this.occlusion.getValue() && isBehindSolidWall(mc, playerEyes, soundPos, soundBlock)) {
                directGain *= 0.68F;
                directGainHF *= 0.22F;
            }

            directGain = Mth.clamp(directGain, 0.05F, 1.0F);
            directGainHF = Mth.clamp(directGainHF, 0.04F, 1.0F);

            int filter = getOrCreateFilter(sourceId);
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, directGain);
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, directGainHF);
            AL10.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, filter);
        }

        if (!inWater) {
            BlockPos acousticOrigin = mc.level.getBlockState(soundBlock).isSolidRender()
                    ? mc.player.blockPosition()
                    : soundBlock;

            int caveType = this.caveEcho.getValue() ? getCaveType(mc, acousticOrigin) : 0;

            if (caveType == 1) {
                AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, this.slotTunnel, 0, EXTEfx.AL_FILTER_NULL);
            } else if (caveType == 2) {
                AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, this.slotCave, 0, EXTEfx.AL_FILTER_NULL);
            } else if (this.surround.getValue()) {
                AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, this.slotSurround, 0, EXTEfx.AL_FILTER_NULL);
            } else {
                AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, EXTEfx.AL_EFFECTSLOT_NULL, 0, EXTEfx.AL_FILTER_NULL);
            }
        } else {
            AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, EXTEfx.AL_EFFECTSLOT_NULL, 0, EXTEfx.AL_FILTER_NULL);
        }
    }

    private boolean isBehindSolidWall(Minecraft mc, Vec3 eyes, Vec3 soundPos, BlockPos targetBlock) {
        if (eyes.distanceToSqr(soundPos) < 2.25) return false;

        BlockHitResult hit = mc.level.clip(new ClipContext(
                eyes, soundPos,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                mc.player
        ));

        if (hit.getType() == HitResult.Type.BLOCK) {
            return !hit.getBlockPos().equals(targetBlock);
        }

        return false;
    }

    private int getCaveType(Minecraft mc, BlockPos center) {
        if (mc.level.canSeeSky(center) || mc.level.canSeeSky(mc.player.blockPosition())) {
            return 0;
        }
        if (mc.level.getBrightness(LightLayer.SKY, center) > 7) {
            return 0;
        }

        BlockPos.MutableBlockPos mPos = center.mutable();
        int ceilingHeight = 0;
        boolean solidCeiling = false;

        for (int y = 1; y <= 24; y++) {
            mPos.setY(center.getY() + y);
            var state = mc.level.getBlockState(mPos);
            if (state.isAir()) continue;

            if (state.is(BlockTags.LEAVES)) {
                return 0;
            }

            if (state.isSolidRender()) {
                ceilingHeight = y;
                solidCeiling = true;
                break;
            }
        }

        if (!solidCeiling || ceilingHeight < 1) return 0;

        int totalDist = 0;
        int walls = 0;

        for (Direction dir : Direction.Plane.HORIZONTAL) {
            mPos.set(center);
            for (int step = 1; step <= 16; step++) {
                mPos.move(dir);
                if (mc.level.getBlockState(mPos).isSolidRender()) {
                    totalDist += step;
                    walls++;
                    break;
                }
            }
        }

        if (walls < 2) return 0;

        int avgDist = totalDist / walls;
        if (ceilingHeight >= 5 && avgDist >= 4) {
            return 2;
        }

        return 1;
    }

    public void reset(int sourceId) {
        if (sourceId <= 0 || !this.efxSupported) return;
        AL10.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
        AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, EXTEfx.AL_EFFECTSLOT_NULL, 0, EXTEfx.AL_FILTER_NULL);
    }

    private boolean isForbidden(SoundInstance sound) {
        if (sound == null) return true;
        SoundSource src = sound.getSource();
        return src == SoundSource.UI || src == SoundSource.MUSIC;
    }
}