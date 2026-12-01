package cr7.mentality.kitty.module.impl.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.lang.reflect.Field;
import java.util.*;


public final class Structures extends Module {

    public static Structures INSTANCE;

    public final SliderSetting scaleSetting = slider("Размер", 1.0F, 0.5F, 1.5F, 0.05F);
    public final SliderSetting distance = slider("Дистанция", 48.0F, 8.0F, 96.0F, 2.0F);
    public final CheckBox showBossBar = checkbox("Боссбар внутри структуры", true);

    private static final int BG_COLOR = ColorUtil.rgba(14, 14, 18, 220);
    private static final int SHADOW_COLOR = ColorUtil.rgba(0, 0, 0, 150);

    private static final Set<Block> ALLOWED_BLOCKS = new HashSet<>();

    static {
        registerAllowed(
                "quartz_block", "dead_tube_coral_block", "infested_mossy_stone_bricks",
                "purpur_pillar", "end_stone_bricks", "nether_bricks", "gilded_blackstone",
                "prismarine_bricks", "ice", "nether_wart_block", "respawn_anchor",
                "netherite_block", "white_stained_glass", "black_concrete", "polished_basalt"
        );
    }

    private static void registerAllowed(String... names) {
        for (String name : names) {
            Block block = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
            if (block != Blocks.AIR) {
                ALLOWED_BLOCKS.add(block);
            }
        }
    }

    private final List<TrackedStructure> activeStructures = new ArrayList<>();
    private final Set<BlockPos> pendingPositions = new HashSet<>();
    private int processTicks = 0;

    public Structures() {
        super("Structures", "Отображает время до исчезновения структур", Category.RENDER);sub("World");
        INSTANCE = this;
    }

    @Override
    protected void onDisable() {
        clearAll();
    }

    private void clearAll() {
        for (TrackedStructure s : activeStructures) {
            s.cleanup(mc);
        }
        activeStructures.clear();
        pendingPositions.clear();
        processTicks = 0;
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (event.getPacket() instanceof ClientboundBlockUpdatePacket packet) {
            handleBlockChange(packet.getPos(), packet.getBlockState());
        } else if (event.getPacket() instanceof ClientboundSectionBlocksUpdatePacket packet) {
            packet.runUpdates(this::handleBlockChange);
        }
    }

    private void handleBlockChange(BlockPos pos, BlockState state) {
        if (ALLOWED_BLOCKS.contains(state.getBlock())) {
            pendingPositions.add(pos.immutable());
            processTicks = 2;
        }
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;
        if (mc.player == null || mc.level == null) return;

        activeStructures.removeIf(structure -> {
            if (structure.isExpired()) {
                structure.cleanup(mc);
                return true;
            }
            return false;
        });

        BlockPos playerPos = mc.player.blockPosition();

        for (TrackedStructure structure : activeStructures) {
            float remaining = structure.getRemainingSeconds();
            boolean playerInside = structure.contains(playerPos);

            structure.scaleAnim.setTarget(remaining > 0 ? 1.0F : 0.0F);
            structure.scaleAnim.update();

            if (showBossBar.getValue() && playerInside && remaining > 0) {
                float progress = remaining / (structure.type.durationMs / 1000.0f);
                structure.updateBossBar(mc, progress, remaining);
            } else {
                structure.removeBossBar(mc);
            }
        }

        if (processTicks > 0) {
            processTicks--;
            if (processTicks == 0 && !pendingPositions.isEmpty()) {
                BoundingBox box = computeBoundingBox(pendingPositions);
                if (box != null) {
                    for (StructureType type : StructureType.values()) {
                        if (type.matches(box, pendingPositions)) {
                            activeStructures.add(new TrackedStructure(type, box));
                            break;
                        }
                    }
                }
                pendingPositions.clear();
            }
        }
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        Minecraft client = event.getClient();
        if (client == null || client.level == null || client.player == null || activeStructures.isEmpty()) return;

        var extractor = event.getGuiGraphicsExtractor();
        float guiScale = (float) client.getWindow().getGuiScale();
        float unit = this.scaleSetting.getValue() / (guiScale > 0 ? guiScale : 1.0F);
        double maxDistSq = distance.getValue() * distance.getValue();

        List<RenderEntry> toRender = new ArrayList<>();

        for (TrackedStructure structure : activeStructures) {
            float animScale = structure.scaleAnim.getValue();
            if (animScale <= 0.01F) continue;

            Vec3 worldCenter = structure.getCenter();
            if (client.player.distanceToSqr(worldCenter) > maxDistSq) continue;

            Render3DUtil.ScreenPoint anchor = Render3DUtil.projectToScreen(client, worldCenter);
            if (anchor == null) continue;

            float remaining = structure.getRemainingSeconds();
            String timeText = String.format(Locale.US, "%.1fс", Math.max(0.0F, remaining));
            float progress = remaining / (structure.type.durationMs / 1000.0f);

            toRender.add(new RenderEntry(
                    anchor.x(), anchor.y(),
                    timeText, progress,
                    animScale * unit,
                    structure.type.iconStack
            ));
        }

        if (toRender.isEmpty()) return;

        for (RenderEntry e : toRender) {
            renderBadge(e.cx, e.cy, e.scale, e.progress);
        }

        Render2DUtil.flush();

        if (extractor != null) {
            Matrix3x2fStack pose = extractor.pose();
            float baseItemSize = 16.0F;

            for (RenderEntry e : toRender) {
                float itemDisplaySize = 12.0F * e.scale;
                float itemScale = itemDisplaySize / baseItemSize;
                float itemX = (e.cx - (28.0F * e.scale)) + (4.0F * e.scale);
                float itemY = e.cy - (itemDisplaySize / 2.0F);

                pose.pushMatrix();
                pose.translate(itemX, itemY);
                pose.scale(itemScale, itemScale);
                extractor.item(e.iconStack, 0, 0);
                pose.popMatrix();
            }
        }

        for (RenderEntry e : toRender) {
            int textAlpha = (int) (255 * Math.min(1.0F, e.scale));
            int textColor = ColorUtil.rgba(255, 255, 255, textAlpha);
            float textX = e.cx - (6.0F * e.scale);
            float textY = e.cy - (3.5F * e.scale);

            Fonts.drawString(Fonts.SF_MEDIUM, e.timeText, textX, textY, 7.5F * e.scale, textColor);
        }
    }

    private void renderBadge(float cx, float cy, float scale, float progress) {
        float width = 56.0F * scale;
        float height = 20.0F * scale;
        float radius = 5.0F * scale;
        float x = cx - (width / 2.0F);
        float y = cy - (height / 2.0F);

        int accent = Theme.getAccentColor();
        float alpha = Math.min(1.0F, scale);

        Render2D.drawShadow(x, y, width, height, 5.0F * scale, 8.0F * scale, ColorUtil.multiplyAlpha(SHADOW_COLOR, alpha));
        Render2D.drawBlur(x, y, width, height, radius, 1, ColorUtil.multiplyAlpha(BG_COLOR, alpha), alpha);
        Render2D.drawRoundedRect(x, y, width, height, radius, ColorUtil.multiplyAlpha(BG_COLOR, alpha));

        float iconCenterX = x + (10.0F * scale);
        float ringRadius = 7.5F * scale;
        drawProgressRing(iconCenterX, cy, ringRadius, 1.5F * scale, progress, alpha, accent);
    }

    private void drawProgressRing(float cx, float cy, float radius, float thickness, float progress, float alpha, int accent) {
        int trackColor = ColorUtil.rgba(255, 255, 255, (int) (32 * alpha));
        drawArcPoints(cx, cy, radius, thickness, 0.0F, 360.0F, trackColor);

        if (progress > 0.01F) {
            int fillCol = progress <= 0.25F
                    ? ColorUtil.rgba(235, 90, 90, (int) (255 * alpha))
                    : ColorUtil.withAlpha(accent, (int) (240 * alpha));
            drawArcPoints(cx, cy, radius, thickness, -90.0F, progress * 360.0F, fillCol);
        }
    }

    private void drawArcPoints(float cx, float cy, float radius, float thickness, float startAngle, float sweepAngle, int color) {
        int steps = (int) Math.max(16, Math.abs(sweepAngle) / 4.0F);
        float stepAngle = sweepAngle / (float) steps;

        for (int i = 0; i <= steps; i++) {
            float angle = (float) Math.toRadians(startAngle + (i * stepAngle));
            float px = cx + (float) Math.cos(angle) * radius;
            float py = cy + (float) Math.sin(angle) * radius;
            Render2D.drawCircle(px, py, thickness / 2.0F, color);
        }
    }

    private static BoundingBox computeBoundingBox(Set<BlockPos> positions) {
        if (positions.isEmpty()) return null;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        for (BlockPos p : positions) {
            minX = Math.min(minX, p.getX());
            minY = Math.min(minY, p.getY());
            minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX());
            maxY = Math.max(maxY, p.getY());
            maxZ = Math.max(maxZ, p.getZ());
        }
        return new BoundingBox(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private record RenderEntry(float cx, float cy, String timeText, float progress, float scale, ItemStack iconStack) {}

    public enum StructureType {
        DRAGON_TRAPKA("Драконья трапка", new int[][]{{7, 7, 7}, {7, 7, 6}}, true, 30000, Items.NETHERITE_SCRAP),
        TRAPKA("Трапка", new int[][]{{5, 5, 5}, {5, 5, 4}, {5, 6, 5}, {5, 6, 4}}, true, 15000, Items.NETHERITE_SCRAP),
        DRAGON_PLAST("Драконий пласт", new int[][]{{7, 7, 2}, {7, 7, 1}}, true, 20000, Items.DRIED_KELP),
        PLAST("Пласт", new int[][]{{5, 5, 2}, {5, 5, 1}}, true, 20000, Items.DRIED_KELP),
        GARMOSHKA("Гармошка", new int[][]{{5, 5, 5}, {5, 6, 5}}, false, 20000, Items.DRIED_KELP);

        public final String displayName;
        public final int[][] dimensions;
        public final boolean hollow;
        public final long durationMs;
        public final ItemStack iconStack;

        StructureType(String displayName, int[][] dimensions, boolean hollow, long durationMs, Item iconItem) {
            this.displayName = displayName;
            this.dimensions = dimensions;
            this.hollow = hollow;
            this.durationMs = durationMs;
            this.iconStack = new ItemStack(iconItem);
        }

        public boolean matches(BoundingBox box, Set<BlockPos> positions) {
            int[] size = {box.getXSpan(), box.getYSpan(), box.getZSpan()};
            Arrays.sort(size);

            for (int[] dim : this.dimensions) {
                int[] sorted = dim.clone();
                Arrays.sort(sorted);
                if (Arrays.equals(size, sorted)) {
                    if (!this.hollow) return true;

                    return positions.stream().noneMatch(pos ->
                            pos.getX() > box.minX() && pos.getX() < box.maxX() &&
                                    pos.getY() > box.minY() && pos.getY() < box.maxY() &&
                                    pos.getZ() > box.minZ() && pos.getZ() < box.maxZ()
                    );
                }
            }
            return false;
        }
    }

    private static class TrackedStructure {
        public final StructureType type;
        public final BoundingBox box;
        public final long startTime = System.currentTimeMillis();
        public final Animation scaleAnim = new Animation(0.0F, 0.22F);
        private LerpingBossEvent bossBar;

        public TrackedStructure(StructureType type, BoundingBox box) {
            this.type = type;
            this.box = box;
        }

        public float getRemainingSeconds() {
            long elapsed = System.currentTimeMillis() - startTime;
            return Math.max(0.0F, (type.durationMs - elapsed) / 1000.0F);
        }

        public boolean isExpired() {
            return (System.currentTimeMillis() - startTime) >= type.durationMs + 1000;
        }

        public boolean contains(BlockPos p) {
            return p.getX() >= box.minX() && p.getX() <= box.maxX()
                    && p.getY() >= box.minY() && p.getY() <= box.maxY()
                    && p.getZ() >= box.minZ() && p.getZ() <= box.maxZ();
        }

        public Vec3 getCenter() {
            return new Vec3(
                    (box.minX() + box.maxX() + 1) / 2.0D,
                    (box.minY() + box.maxY() + 1) / 2.0D,
                    (box.minZ() + box.maxZ() + 1) / 2.0D
            );
        }

        public void updateBossBar(Minecraft mc, float progress, float remainingSec) {
            Map<UUID, LerpingBossEvent> map = getBossBarsMap(mc);
            if (map == null) return;

            Component title = Component.literal(String.format(Locale.US, "%s — %.1f сек", type.displayName, remainingSec));

            if (this.bossBar == null) {
                this.bossBar = new LerpingBossEvent(
                        UUID.randomUUID(), title, progress,
                        BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS,
                        false, false, false
                );
                map.put(this.bossBar.getId(), this.bossBar);
            } else {
                this.bossBar.setName(title);
                this.bossBar.setProgress(progress);
            }
        }

        public void removeBossBar(Minecraft mc) {
            if (this.bossBar != null) {
                Map<UUID, LerpingBossEvent> map = getBossBarsMap(mc);
                if (map != null) {
                    map.remove(this.bossBar.getId());
                }
                this.bossBar = null;
            }
        }

        public void cleanup(Minecraft mc) {
            removeBossBar(mc);
        }

        private static Field BOSS_OVERLAY_FIELD = null;
        private static Field EVENTS_FIELD = null;

        @SuppressWarnings("unchecked")
        private static Map<UUID, LerpingBossEvent> getBossBarsMap(Minecraft mc) {
            if (mc == null || mc.gui == null) return null;
            try {
                if (BOSS_OVERLAY_FIELD == null) {
                    for (Field f : mc.gui.getClass().getDeclaredFields()) {
                        if (BossHealthOverlay.class.isAssignableFrom(f.getType())) {
                            f.setAccessible(true);
                            BOSS_OVERLAY_FIELD = f;
                            break;
                        }
                    }
                }
                if (BOSS_OVERLAY_FIELD != null) {
                    BossHealthOverlay overlay = (BossHealthOverlay) BOSS_OVERLAY_FIELD.get(mc.gui);
                    if (overlay != null) {
                        if (EVENTS_FIELD == null) {
                            for (Field f : BossHealthOverlay.class.getDeclaredFields()) {
                                if (Map.class.isAssignableFrom(f.getType())) {
                                    f.setAccessible(true);
                                    EVENTS_FIELD = f;
                                    break;
                                }
                            }
                        }
                        if (EVENTS_FIELD != null) {
                            return (Map<UUID, LerpingBossEvent>) EVENTS_FIELD.get(overlay);
                        }
                    }
                }
            } catch (Exception ignored) {}
            return null;
        }
    }
}