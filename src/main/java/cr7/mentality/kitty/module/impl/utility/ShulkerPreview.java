package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.auxiliary.render.util.Render3DUtil;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public class ShulkerPreview extends Module {

    public static ShulkerPreview INSTANCE;

    private static final Identifier SHULKER_CONTAINER_TEXTURE =
            Identifier.parse("minecraft:textures/gui/container/shulker_box.png");

    public final CheckBox altOnly = checkbox("Только с Alt", false);
    public final CheckBox worldPreview = checkbox("Показ в мире", true);

    public ShulkerPreview() {
        super("ShulkerPreview", "Показывает содержимое шалкеров в инвентаре и на земле", Category.UTILITY);
        sub("Misc");
        INSTANCE = this;
    }


    @EventTarget
    public void onRender2D(Render2DEvent event) {
        if (!isEnabled() || !worldPreview.getValue() || mc.player == null || mc.level == null || screen() != null) {
            return;
        }

        GuiGraphicsExtractor g = event.getGuiGraphicsExtractor();
        if (g == null) {
            g = RenderExtend.currentGuiGraphicsExtractor();
            if (g == null) return;
        }

        float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 camPos = mc.player.getEyePosition(tickDelta);
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity drop) || drop.distanceToSqr(camPos) > 144.0) {
                continue;
            }

            NonNullList<ItemStack> slots = unpack(drop.getItem());
            if (slots == null) {
                continue;
            }

            Vec3 dropPos = Render3DUtil.interpolatedPosition(drop, tickDelta);
            double nameLift = mc.player.getEyePosition(tickDelta).distanceTo(drop.getBoundingBox().getCenter()) / 20.0;
            Render3DUtil.ScreenPoint screenPos = Render3DUtil.projectToScreen(mc, dropPos.add(0.0, drop.getBbHeight() + nameLift + 0.35, 0.0));

            if (screenPos == null || screenPos.x() < -180.0F || screenPos.x() > screenW + 180 || screenPos.y() < -90.0F || screenPos.y() > screenH + 90) {
                continue;
            }

            int w = 176;
            int h = 77;
            int x = (int) (screenPos.x() - w / 2.0F);
            int y = (int) (screenPos.y() - h);

            renderVanillaShulkerGui(g, drop.getItem(), slots, x, y);
        }
    }


    public static boolean render(GuiGraphicsExtractor g, ItemStack stack, int mouseX, int mouseY) {
        ShulkerPreview self = INSTANCE;
        if (self == null || !self.isEnabled()) {
            return false;
        }

        long window = mc.getWindow().handle();
        if (self.altOnly.getValue()
                && GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_ALT) != GLFW.GLFW_PRESS
                && GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_ALT) != GLFW.GLFW_PRESS) {
            return false;
        }

        NonNullList<ItemStack> slots = unpack(stack);
        if (slots == null) {
            return false;
        }

        int w = 176;
        int h = 77;
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        int x = mouseX + 12;
        if (x + w > screenW - 4) {
            x = mouseX - w - 12;
        }

        x = Mth.clamp(x, 4, Math.max(4, screenW - w - 4));
        int y = Mth.clamp(mouseY - 12, 4, Math.max(4, screenH - h - 4));

        g.nextStratum();
        renderVanillaShulkerGui(g, stack, slots, x, y);
        return true;
    }


    private static void renderVanillaShulkerGui(GuiGraphicsExtractor g, ItemStack shulkerStack, NonNullList<ItemStack> slots, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, SHULKER_CONTAINER_TEXTURE, x, y, 0.0F, 0.0F, 176, 71, 256, 256);

        g.blit(RenderPipelines.GUI_TEXTURED, SHULKER_CONTAINER_TEXTURE, x, y + 71, 0.0F, 160.0F, 176, 6, 256, 256);

        g.text(mc.font, shulkerStack.getHoverName(), x + 8, y + 6, 0x404040, false);

        for (int i = 0; i < 27; i++) {
            ItemStack item = slots.get(i);
            if (!item.isEmpty()) {
                int sx = x + 8 + (i % 9) * 18;
                int sy = y + 18 + (i / 9) * 18;
                g.item(item, sx, sy);
                g.itemDecorations(mc.font, item, sx, sy);
            }
        }
    }


    public static NonNullList<ItemStack> unpack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        if (!(stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock)) {
            return null;
        }

        NonNullList<ItemStack> slots = NonNullList.withSize(27, ItemStack.EMPTY);

        ItemContainerContents container = stack.get(DataComponents.CONTAINER);
        if (container != null) {
            container.copyInto(slots);
            if (slots.stream().anyMatch(item -> !item.isEmpty())) {
                return slots;
            }
        }

        TypedEntityData<?> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data != null && mc.level != null) {
            CompoundTag tag = data.getUnsafe();
            ListTag entries = tag.getListOrEmpty("Items");
            RegistryOps<Tag> ops = mc.level.registryAccess().createSerializationContext(NbtOps.INSTANCE);

            for (int i = 0; i < entries.size(); i++) {
                CompoundTag entry = entries.getCompound(i).orElse(null);
                if (entry != null) {
                    int slot = entry.getByte("Slot")
                            .map(b -> b & 255)
                            .orElse(entry.getInt("Slot").orElse(i));

                    if (slot >= 0 && slot < slots.size()) {
                        ItemStack item = ItemStack.CODEC.parse(ops, entry).result().orElse(ItemStack.EMPTY);
                        slots.set(slot, item);
                    }
                }
            }
            if (slots.stream().anyMatch(item -> !item.isEmpty())) {
                return slots;
            }
        }

        return null;
    }
}