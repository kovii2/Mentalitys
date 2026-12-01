package cr7.mentality.kitty.module.impl.utility;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.render.Render3D;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.awt.Color;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;


@Getter
public class AncientXray extends Module {
    public static AncientXray INSTANCE;

    private final SliderSetting maxDistance = slider("Max Distance", 80.0f, 16.0f, 160.0f, 4.0f);
    private final CheckBox notifyChat = checkbox("Chat Notify", true);

    private final List<BlockPos> positions = new CopyOnWriteArrayList<>();
    private long lastFoundTime = 0L;
    private boolean pendingNotify = false;

    private final Color fillColor = new Color(255, 140, 0, 45);
    private final Color outlineColor = new Color(255, 170, 0, 220);

    public AncientXray() {
        super("AncientXray", "Чтобы фармить обломки в аду через тиер вити", Category.UTILITY);sub("World");
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        this.positions.clear();
        this.pendingNotify = false;
        this.lastFoundTime = 0L;
    }

    @Override
    public void onDisable() {
        this.positions.clear();
        this.pendingNotify = false;
        this.lastFoundTime = 0L;
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (!inGame() || mc.level == null) return;

        if (event.getPacket() instanceof ClientboundSectionBlocksUpdatePacket packet) {
            packet.runUpdates((pos, state) -> {
                if (state.is(Blocks.ANCIENT_DEBRIS)) {
                    addPosition(pos);
                }
            });
        }
        else if (event.getPacket() instanceof ClientboundBlockUpdatePacket packet) {
            if (packet.getBlockState().is(Blocks.ANCIENT_DEBRIS)) {
                addPosition(packet.getPos());
            }
        }
    }

    private void addPosition(BlockPos pos) {
        BlockPos immutablePos = pos.immutable();
        if (!positions.contains(immutablePos)) {
            positions.add(immutablePos);
            pendingNotify = true;
            lastFoundTime = System.currentTimeMillis();
        }
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (!inGame() || player() == null || mc.level == null) return;
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;

        if (notifyChat.getValue() && pendingNotify && (System.currentTimeMillis() - lastFoundTime > 300L)) {
            ChatUtil.success("Обнаружено древних обломков: " + positions.size());
            pendingNotify = false;
        }
    }

    @EventTarget
    public void onRender3D(LevelRenderEvent event) {
        if (this.positions.isEmpty() || mc.level == null || player() == null) return;

        float maxDist = maxDistance.getValue();
        double maxDistSq = maxDist * maxDist;

        this.positions.removeIf(pos ->
                !mc.level.hasChunkAt(pos) ||
                        !mc.level.getBlockState(pos).is(Blocks.ANCIENT_DEBRIS) ||
                        player().distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) >= maxDistSq
        );

        if (this.positions.isEmpty()) return;

        Vec3 eyePos = player().getEyePosition();

        for (BlockPos pos : this.positions) {
            Render3D.drawBox(pos, fillColor, outlineColor, true, true, true);
        }
    }
}