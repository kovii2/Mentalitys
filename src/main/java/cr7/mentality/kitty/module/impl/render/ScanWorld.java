package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.world.module.s.WorldUpdateRenderer;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public class ScanWorld extends Module {
    public static ScanWorld instance;
    public static final byte DEATH_STATUS = 3;
    public static final byte TOTEM_STATUS = 35;
    public static final long KILL_WINDOW_MS = 6500L;

    public final ModeSetting colorMode = mode("Цвет", "Theme", "Theme", "Custom");
    public final ColorSetting customColor = color("Свой цвет", ColorUtil.WHITE).visible(() -> colorMode.is("Custom"));
    public final CheckBox onTotem = checkbox("При тотеме", true);
    public final CheckBox onKill = checkbox("При убийстве", true);
    public final CheckBox onlyPlayers = checkbox("Только игроки", true);
    public final CheckBox ignoreNaked = checkbox("Игнорировать голых", false).visible(onlyPlayers::get);
    public final SliderSetting duration = slider("Длительность", 2.5F, 0.5F, 8.0F, 0.1F);
    public final SliderSetting width = slider("Ширина", 10.0F, 1.0F, 32.0F, 1.0F);
    public final SliderSetting maxRadius = slider("Радиус", 80.0F, 10.0F, 256.0F, 2.0F);

    public int lastTargetId = -1;
    public long lastAttackTime;

    public ScanWorld() {
        super("ScanWorld", "a", Category.RENDER);sub("World");
        instance = this;
    }

    public int getColor() {
        return this.colorMode.is("Custom") ? this.customColor.getValue() : Theme.getAccentColor();
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.lastTargetId = -1;
        if (mc.player != null) {
            WorldUpdateRenderer.startScan(mc.player.position());
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        WorldUpdateRenderer.stopScan();
    }

    @EventTarget
    public void onWorldRenderPost(LevelRenderPostEvent event) {
        if (!isEnabled() || mc.player == null || mc.level == null) return;
        if (!WorldUpdateRenderer.hasScans()) return;

        WorldUpdateRenderer.render3D(this, event.getCameraPos());
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof LevelRenderPostEvent e) {
            onWorldRenderPost(e);
            return;
        }

        if (mc.player != null && mc.level != null) {
            if (event instanceof AttackEvent e) {
                if (e.getTarget() instanceof LivingEntity living && living != mc.player) {
                    if (this.isKillEligible(living)) {
                        this.lastTargetId = living.getId();
                        this.lastAttackTime = System.currentTimeMillis();
                    }
                }
            } else if (event instanceof PacketEvent e && e.getType() == PacketEvent.Type.RECEIVE && e.getPacket() instanceof ClientboundEntityEventPacket packet) {
                if (packet.getEventId() == TOTEM_STATUS && this.onTotem.getValue()) {
                    if (packet.getEntity(mc.level) instanceof Player player && this.isKillEligible(player)) {
                        WorldUpdateRenderer.startScan(player.position());
                    }
                } else if (packet.getEventId() == DEATH_STATUS && this.onKill.getValue()) {
                    if (!(packet.getEntity(mc.level) instanceof LivingEntity living)) {
                        return;
                    }
                    if (living.getId() != this.lastTargetId) {
                        return;
                    }
                    if (System.currentTimeMillis() - this.lastAttackTime > KILL_WINDOW_MS) {
                        return;
                    }
                    if (!this.isKillEligible(living)) {
                        return;
                    }
                    this.lastTargetId = -1;
                    WorldUpdateRenderer.startScan(living.position());
                }
            }
        }
    }

    public boolean isKillEligible(LivingEntity living) {
        return this.onlyPlayers.getValue() && !(living instanceof Player)
                ? false
                : !(this.ignoreNaked.getValue() && living instanceof Player player) || hasArmor(player);
    }

    public static boolean hasArmor(Player p) {
        return !p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                || !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                || !p.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                || !p.getItemBySlot(EquipmentSlot.FEET).isEmpty();
    }

}