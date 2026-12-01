package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.world.module.s.PearlBlockWaveRenderer;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class PearlUpdater extends Module {
    public static PearlUpdater instance;

    public final ModeSetting colorMode = mode("Цвет", "Theme", "Theme", "Custom");
    public final ColorSetting customColor = color("Свой цвет", ColorUtil.rgba(0, 220, 255, 255)).visible(() -> colorMode.is("Custom"));
    public final SliderSetting radius = slider("Радиус", 16.0F, 5.0F, 40.0F, 1.0F);
    public final SliderSetting thickness = slider("Толщина линий", 1.2F, 0.5F, 3.0F, 0.1F);
    public final CheckBox glow = checkbox("Свечение", true);
    public final CheckBox fill = checkbox("Заливка блоков", true);
    public final CheckBox ownOnly = checkbox("Только свои", false);

    private final Map<Integer, Vec3> trackedPearls = new ConcurrentHashMap<>();

    public PearlUpdater() {
        super("PearlUpdater", "Волна поднимающихся от перки", Category.RENDER);
        sub("World");
        instance = this;
    }

    public int getColor() {
        return this.colorMode.is("Custom") ? this.customColor.getValue() : Theme.getAccentColor();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.trackedPearls.clear();
        PearlBlockWaveRenderer.clear();
    }

    @EventTarget
    public void onWorldRenderPost(LevelRenderPostEvent event) {
        if (!isEnabled() || mc.player == null || mc.level == null) return;

        trackEnderPearls();

        if (PearlBlockWaveRenderer.hasWaves()) {
            PearlBlockWaveRenderer.render(this, event.getCameraPos());
        }
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof LevelRenderPostEvent e) {
            onWorldRenderPost(e);
            return;
        }

        if (event instanceof PacketEvent e && e.getType() == PacketEvent.Type.RECEIVE) {
            if (e.getPacket() instanceof ClientboundSoundPacket soundPacket) {
                if (soundPacket.getSound().value() == SoundEvents.PLAYER_TELEPORT) {
                    Vec3 soundPos = new Vec3(soundPacket.getX(), soundPacket.getY(), soundPacket.getZ());
                    if (!this.ownOnly.getValue() || (mc.player != null && mc.player.position().distanceToSqr(soundPos) < 25.0)) {
                        PearlBlockWaveRenderer.addWave(soundPos);
                    }
                }
            }
        }
    }

    private void trackEnderPearls() {
        if (mc.level == null) return;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof ThrownEnderpearl pearl) {
                if (this.ownOnly.getValue() && pearl.getOwner() != mc.player) {
                    continue;
                }
                this.trackedPearls.put(pearl.getId(), pearl.position());
            }
        }

        this.trackedPearls.entrySet().removeIf(entry -> {
            Entity ent = mc.level.getEntity(entry.getKey());
            if (ent == null || ent.isRemoved()) {
                PearlBlockWaveRenderer.addWave(entry.getValue());
                return true;
            }
            return false;
        });
    }
}