package cr7.mentality.kitty.module.impl.render;

import lombok.Getter;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.world.module.PopEffectRenderer;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;


public final class PopEffect extends Module {

    public static PopEffect INSTANCE;

    public final CheckBox onlyPlayers = checkbox("Только игроки", true);

    public final ModeSetting totemEffect = mode("Эффект тотема", "Beam", "Beam", "Взрыв",  "Выкл");
    public final ModeSetting killEffect = mode("Эффект убийства", "Beam", "Beam", "Взрыв",  "Выкл");

    public final CheckBox themeColor = checkbox("Цвет от темы", true);
    public final ColorSetting customColor = color("Свой цвет", ColorUtil.rgba(255, 60, 60, 255)).visible(() -> !themeColor.getValue());

    public final SliderSetting count = slider("Количество частиц", 60.0F, 15.0F, 150.0F, 5.0F);
    public final SliderSetting size = slider("Размер частиц", 0.4F, 0.1F, 1.2F, 0.05F);
    public final SliderSetting lifetime = slider("Время жизни", 1.2F, 0.4F, 3.0F, 0.1F);
    public final SliderSetting speed = slider("Скорость", 1.0F, 0.2F, 3.0F, 0.1F);
    public final SliderSetting brightness = slider("Яркость свечения", 3.0F, 0.5F, 6.0F, 0.2F);
    public final CheckBox throughWalls = checkbox("Сквозь стены", true);

    @Getter
    private final PopEffectRenderer renderer = new PopEffectRenderer();

    public PopEffect() {
        super("PopEffect", "Эффекты при ударах, тотемах и убийствах", Category.RENDER);sub("World");
        INSTANCE = this;
    }

    public int getEffectColor() {
        return this.themeColor.getValue() ? Theme.getAccentColor() : this.customColor.getValue();
    }

    public boolean hasActiveEffects() {
        return this.renderer.hasActive();
    }

    @EventTarget
    public void onLevelRender(LevelRenderEvent event) {
        if (!isEnabled()) return;
        this.renderer.render(this, event.getPartialTicks());
    }


    @EventTarget
    public void onPacket(PacketEvent event) {
        if (mc.level == null) return;

        if (event.getPacket() instanceof ClientboundEntityEventPacket packet) {
            if (packet.getEventId() == 35) {
                Entity entity = packet.getEntity(mc.level);
                if (entity != null) {
                    onTotemPop(entity);
                }
            }
        }
    }

    public void onTotemPop(Entity entity) {
        if (entity == null) return;
        if (this.onlyPlayers.getValue() && !(entity instanceof Player)) return;

        String mode = this.totemEffect.getValue();
        if ("Взрыв".equalsIgnoreCase(mode)) {
            this.renderer.spawnTotemExplosion(entity, this);
        } else if ("Beam".equalsIgnoreCase(mode)) {
            this.renderer.spawnTotemBeam(entity, this);
        }
    }

    public void onEntityKill(Entity entity) {
        if (entity == null) return;
        if (this.onlyPlayers.getValue() && !(entity instanceof Player)) return;

        String mode = this.killEffect.getValue();

        if ("Взрыв".equalsIgnoreCase(mode)) {
            Vec3 pos = entity.position().add(0, entity.getBbHeight() * 0.5, 0);
            this.renderer.spawnKillExplosion(pos, this);
        } else if ("Beam".equalsIgnoreCase(mode)) {
            this.renderer.spawnKillBeam(entity.position(), this);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.renderer.clear();
    }
}