package cr7.mentality.kitty.module.impl.utility;

import com.mojang.blaze3d.textures.FilterMode;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.player.InventorySwaps;
import cr7.mentality.auxiliary.player.InventoryUtil;
import cr7.mentality.auxiliary.player.SwapManager;
import cr7.mentality.auxiliary.player.TaskUtil;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.KeyboardInputEvent;
import cr7.mentality.enjoy.event.list.MouseInputEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.function.Predicate;

public final class AutoSwap extends Module {

    private static final int OFFHAND_SLOT = 45;
    private static final Identifier VANILLA_INVENTORY = Identifier.parse("minecraft:textures/gui/container/inventory.png");

    public final ModeSetting swapType = mode("Type", "Radial", "Classic", "Radial");
    public final BindSetting key = bind("Key", GLFW.GLFW_KEY_UNKNOWN);

    public final ModeSetting item1 = mode("Item 1", "Totem", "Totem", "Enchanted Totem", "Player Head", "Golden Apple").visible(() -> swapType.is("Classic"));
    public final ModeSetting item2 = mode("Item 2", "Golden Apple", "Totem", "Enchanted Totem", "Player Head", "Golden Apple").visible(() -> swapType.is("Classic"));

    private final Item[] radialItems = new Item[]{Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.END_CRYSTAL};

    private boolean radialOpen = false;
    private boolean pickerOpen = false;
    private int editingSector = -1;
    private int hoveredSector = -1;
    private final Animation radialAnim = new Animation(0.0F, 0.22F);
    private final Animation pickerAnim = new Animation(0.0F, 0.22F);

    public AutoSwap() {
        super("AutoSwap", "Быстрый свап предметов", Category.UTILITY);
        sub("Equip");
    }

    @Override
    protected void onDisable() {
        closeRadial();
        SwapManager.INSTANCE.reset();
    }

    private void openRadial() {
        this.radialOpen = true;
        this.pickerOpen = false;
        this.editingSector = -1;
        this.radialAnim.setTarget(1.0F);
        mc.mouseHandler.releaseMouse();
    }

    private void closeRadial() {
        if (!this.radialOpen && !this.pickerOpen) return;
        this.radialOpen = false;
        this.pickerOpen = false;
        this.editingSector = -1;
        this.hoveredSector = -1;
        this.radialAnim.setTarget(0.0F);
        this.pickerAnim.setTarget(0.0F);
        if (screen() == null) {
            mc.mouseHandler.grabMouse();
        }
    }

    @EventTarget
    public void onKeyboardInput(KeyboardInputEvent event) {
        if (mc.gui.screen() != null || PanelRefractions.isOpen()) return;

        if (swapType.is("Radial")) {
            if (key.matches(event.getKey())) {
                if (event.getAction() == GLFW.GLFW_PRESS) {
                    if (!radialOpen && !SwapManager.INSTANCE.waitSwapping) {
                        openRadial();
                    }
                } else if (event.getAction() == GLFW.GLFW_RELEASE) {
                    if (radialOpen && !pickerOpen) {
                        if (hoveredSector != -1) {
                            Item item = radialItems[hoveredSector];
                            if (item != null) {
                                executeItemSwap(stack -> stack.is(item));
                                closeRadial();
                            } else {
                                openPicker(hoveredSector);
                            }
                        } else {
                            closeRadial();
                        }
                    }
                }
            } else if (event.getAction() == GLFW.GLFW_PRESS && event.getKey() == GLFW.GLFW_KEY_ESCAPE) {
                if (pickerOpen) {
                    pickerOpen = false;
                    pickerAnim.setTarget(0.0F);
                } else if (radialOpen) {
                    closeRadial();
                }
            }
            return;
        }

        if (event.getAction() == GLFW.GLFW_PRESS && key.matches(event.getKey()) && !SwapManager.INSTANCE.waitSwapping) {
            toggleClassicSwap();
        }
    }

    @EventTarget
    public void onMouseInput(MouseInputEvent event) {
        if (mc.gui.screen() != null || PanelRefractions.isOpen()) return;

        if (key.matchesMouse(event.getButton())) {
            if (swapType.is("Radial")) {
                if (event.getAction() == GLFW.GLFW_PRESS) {
                    if (!radialOpen && !SwapManager.INSTANCE.waitSwapping) {
                        openRadial();
                    }
                } else if (event.getAction() == GLFW.GLFW_RELEASE) {
                    if (radialOpen && !pickerOpen) {
                        if (hoveredSector != -1 && radialItems[hoveredSector] != null) {
                            executeItemSwap(stack -> stack.is(radialItems[hoveredSector]));
                            closeRadial();
                        } else if (hoveredSector != -1 && radialItems[hoveredSector] == null) {
                            openPicker(hoveredSector);
                        } else {
                            closeRadial();
                        }
                    }
                }
                event.cancel();
                return;
            } else if (event.getAction() == GLFW.GLFW_PRESS && !SwapManager.INSTANCE.waitSwapping) {
                toggleClassicSwap();
                event.cancel();
                return;
            }
        }

        if (radialOpen && event.getAction() == GLFW.GLFW_PRESS) {
            double mx = mc.mouseHandler.xpos() * (double) mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
            double my = mc.mouseHandler.ypos() * (double) mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();

            if (pickerOpen) {
                if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    handleVanillaInventoryClick(mx, my);
                } else if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                    pickerOpen = false;
                    pickerAnim.setTarget(0.0F);
                }
                event.cancel();
                return;
            }

            if (hoveredSector != -1) {
                if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    Item target = radialItems[hoveredSector];
                    if (target != null) {
                        executeItemSwap(stack -> stack.is(target));
                        closeRadial();
                    } else {
                        openPicker(hoveredSector);
                    }
                } else if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                    radialItems[hoveredSector] = null;
                }
                event.cancel();
            }
        }
    }

    private void openPicker(int sector) {
        this.editingSector = sector;
        this.pickerOpen = true;
        this.pickerAnim.setValue(0.0F);
        this.pickerAnim.setTarget(1.0F);
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        radialAnim.update();
        pickerAnim.update();

        float rAlpha = radialAnim.getValue();
        if (rAlpha <= 0.01F) return;

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();
        float cx = screenW / 2.0F;
        float cy = screenH / 2.0F;

        double mouseX = mc.mouseHandler.xpos() * (double) screenW / mc.getWindow().getScreenWidth();
        double mouseY = mc.mouseHandler.ypos() * (double) screenH / mc.getWindow().getScreenHeight();

        double dx = mouseX - cx;
        double dy = mouseY - cy;
        double dist = Math.hypot(dx, dy);

        if (!pickerOpen) {
            if (dist > 8.0 && dist < 120.0) {
                double deg = Math.toDegrees(Math.atan2(dy, dx));
                if (deg >= -150.0 && deg < -30.0) {
                    hoveredSector = 0;
                } else if (deg >= -30.0 && deg < 90.0) {
                    hoveredSector = 1;
                } else {
                    hoveredSector = 2;
                }
            } else {
                hoveredSector = -1;
            }
        }

        int accent = Theme.getAccentColor();

        Render2D.drawBlur(cx - 95.0F, cy - 95.0F, 190.0F, 190.0F, 95.0F, ColorUtil.multiplyAlpha(0x60000000, rAlpha), rAlpha);
        Render2D.drawCircle(cx, cy, 90.0F, ColorUtil.multiplyAlpha(0x35000000, rAlpha));

        float wheelRadius = 66.0F;
        Render2D.drawCircle(cx, cy, wheelRadius, ColorUtil.multiplyAlpha(0xEA161824, rAlpha));

        float[] startAngles = new float[]{-148.0F, -28.0F, 92.0F};
        if (!pickerOpen && hoveredSector != -1) {
            int hoverCol = ColorUtil.multiplyAlpha(ColorUtil.lerp(0x22FFFFFF, accent, 0.35F), rAlpha);
            Render2D.drawArc(cx, cy, wheelRadius * 0.5F, wheelRadius, startAngles[hoveredSector], 116.0F, hoverCol);
        }

        for (float ang : new float[]{-30.0F, 90.0F, 210.0F}) {
            Render2D.drawArc(cx, cy, wheelRadius * 0.5F, wheelRadius, ang - 1.0F, 2.0F, ColorUtil.multiplyAlpha(0xFF10111A, rAlpha));
        }

        float[][] slotPositions = new float[][]{
                {cx, cy - 42.0F},
                {cx + 38.0F, cy + 24.0F},
                {cx - 38.0F, cy + 24.0F}
        };

        for (int i = 0; i < 3; i++) {
            float sx = slotPositions[i][0];
            float sy = slotPositions[i][1];
            boolean isHovered = (!pickerOpen && hoveredSector == i);

            Render2D.drawCircle(sx, sy, 16.0F, ColorUtil.multiplyAlpha(0xFF10121C, rAlpha));

            if (isHovered) {
                Render2D.drawRoundedOutline(sx - 11.0F, sy - 11.0F, 22.0F, 22.0F, 3.0F, 1.2F, ColorUtil.multiplyAlpha(0xFFFFFFFF, rAlpha));
            }
        }

        Render2DUtil.flush();

        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor != null) {
            for (int i = 0; i < 3; i++) {
                Item item = radialItems[i];
                if (item != null) {
                    float sx = slotPositions[i][0];
                    float sy = slotPositions[i][1];
                    extractor.item(new ItemStack(item), (int) (sx - 8.0F), (int) (sy - 8.0F));
                }
            }
        }

        for (int i = 0; i < 3; i++) {
            float sx = slotPositions[i][0];
            float sy = slotPositions[i][1];
            Item item = radialItems[i];

            if (item == null) {
                int addColor = (hoveredSector == i) ? 0xFFFFFFFF : Theme.TEXT_MUTED;
                Fonts.drawIcon(IconUse.ADD, sx - 5.0F, sy - 5.0F, 10.0F, ColorUtil.multiplyAlpha(addColor, rAlpha));
            } else if (player() != null) {
                int count = countItem(player(), item);
                String cStr = String.valueOf(count);
                int countCol = count > 0 ? 0xFFFFFFFF : 0xFFEF4444;
                Fonts.drawString(Fonts.SF_MEDIUM, cStr, sx + 2.5F, sy + 3.0F, 7.5F, ColorUtil.multiplyAlpha(countCol, rAlpha));
            }
        }

        if (pickerOpen) {
            renderVanillaInventoryScreen(cx, cy, pickerAnim.getValue(), (float) mouseX, (float) mouseY);
        }

        Render2DUtil.flush();
    }

    private void renderVanillaInventoryScreen(float cx, float cy, float alpha, float mx, float my) {
        if (player() == null || alpha <= 0.01F) return;

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();

        Render2D.drawRect(0, 0, screenW, screenH, ColorUtil.multiplyAlpha(0x88000000, alpha));

        float invW = 176.0F;
        float invH = 166.0F;
        float invX = (screenW - invW) / 2.0F;
        float invY = (screenH - invH) / 2.0F;

        Render2D.drawTexture(
                VANILLA_INVENTORY,
                invX, invY, invW, invH,
                0.0F, 0.0F, invW / 256.0F, invH / 256.0F,
                0.0F, ColorUtil.multiplyAlpha(0xFFFFFFFF, alpha),
                FilterMode.NEAREST
        );

        ItemStack hoveredStack = null;

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = 9 + row * 9 + col;
                float slotX = invX + 8.0F + col * 18.0F;
                float slotY = invY + 84.0F + row * 18.0F;

                if (mx >= slotX && mx < slotX + 16.0F && my >= slotY && my < slotY + 16.0F) {
                    Render2D.drawRect(slotX, slotY, 16.0F, 16.0F, ColorUtil.multiplyAlpha(0x80FFFFFF, alpha));
                    hoveredStack = player().getInventory().getItem(slotIndex);
                }
            }
        }

        for (int col = 0; col < 9; col++) {
            float slotX = invX + 8.0F + col * 18.0F;
            float slotY = invY + 142.0F;

            if (mx >= slotX && mx < slotX + 16.0F && my >= slotY && my < slotY + 16.0F) {
                Render2D.drawRect(slotX, slotY, 16.0F, 16.0F, ColorUtil.multiplyAlpha(0x80FFFFFF, alpha));
                hoveredStack = player().getInventory().getItem(col);
            }
        }

        Render2DUtil.flush();

        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor != null) {
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 9; col++) {
                    int slotIndex = 9 + row * 9 + col;
                    ItemStack stack = player().getInventory().getItem(slotIndex);
                    if (!stack.isEmpty()) {
                        float slotX = invX + 8.0F + col * 18.0F;
                        float slotY = invY + 84.0F + row * 18.0F;
                        extractor.item(stack, (int) slotX, (int) slotY);
                    }
                }
            }

            for (int col = 0; col < 9; col++) {
                ItemStack stack = player().getInventory().getItem(col);
                if (!stack.isEmpty()) {
                    float slotX = invX + 8.0F + col * 18.0F;
                    float slotY = invY + 142.0F;
                    extractor.item(stack, (int) slotX, (int) slotY);
                }
            }
        }

        if (hoveredStack != null && !hoveredStack.isEmpty()) {
            String name = hoveredStack.getHoverName().getString();
            float tw = Fonts.SF_MEDIUM.getWidth(name, 8.0F) + 8.0F;
            float th = 14.0F;
            float tx = mx + 10.0F;
            float ty = my - 12.0F;

            Render2D.drawRoundedRect(tx, ty, tw, th, 3.0F, ColorUtil.multiplyAlpha(0xF010121A, alpha));
            Fonts.drawString(Fonts.SF_MEDIUM, name, tx + 4.0F, ty + 3.5F, 8.0F, ColorUtil.multiplyAlpha(0xFFFFFFFF, alpha));
        }
    }

    private void handleVanillaInventoryClick(double mx, double my) {
        if (player() == null) return;

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();
        float invW = 176.0F;
        float invH = 166.0F;
        float invX = (screenW - invW) / 2.0F;
        float invY = (screenH - invH) / 2.0F;

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = 9 + row * 9 + col;
                float slotX = invX + 8.0F + col * 18.0F;
                float slotY = invY + 84.0F + row * 18.0F;

                if (mx >= slotX && mx < slotX + 16.0F && my >= slotY && my < slotY + 16.0F) {
                    ItemStack stack = player().getInventory().getItem(slotIndex);
                    if (!stack.isEmpty() && editingSector >= 0 && editingSector < 3) {
                        radialItems[editingSector] = stack.getItem();
                    }
                    pickerOpen = false;
                    pickerAnim.setTarget(0.0F);
                    editingSector = -1;
                    return;
                }
            }
        }

        for (int col = 0; col < 9; col++) {
            float slotX = invX + 8.0F + col * 18.0F;
            float slotY = invY + 142.0F;

            if (mx >= slotX && mx < slotX + 16.0F && my >= slotY && my < slotY + 16.0F) {
                ItemStack stack = player().getInventory().getItem(col);
                if (!stack.isEmpty() && editingSector >= 0 && editingSector < 3) {
                    radialItems[editingSector] = stack.getItem();
                }
                pickerOpen = false;
                pickerAnim.setTarget(0.0F);
                editingSector = -1;
                return;
            }
        }

        if (mx < invX || mx > invX + invW || my < invY || my > invY + invH) {
            pickerOpen = false;
            pickerAnim.setTarget(0.0F);
            editingSector = -1;
        }
    }

    private int countItem(LocalPlayer player, Item item) {
        int count = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) count += s.getCount();
        }
        if (player.getOffhandItem().is(item)) count += player.getOffhandItem().getCount();
        return count;
    }

    private void executeItemSwap(Predicate<ItemStack> targetPred) {
        if (!inGame() || player() == null || mc.gameMode == null || targetPred == null) return;
        if (SwapManager.INSTANCE.waitSwapping || TaskUtil.hasTasks()) return;

        LocalPlayer player = player();
        if (targetPred.test(player.getOffhandItem())) return;

        int targetSlot = findAnySlot(player, targetPred);
        if (targetSlot == -1) return;

        SwapManager.INSTANCE.executeSafe(() -> {
            LocalPlayer p = player();
            if (p == null || mc.gameMode == null) return;
            int slot = findAnySlot(p, targetPred);
            if (slot != -1) {
                InventorySwaps.executeContainerSwap(p, slot, OFFHAND_SLOT);
            }
        });
    }

    private void toggleClassicSwap() {
        if (!inGame() || player() == null) return;
        LocalPlayer player = player();
        ItemStack offhand = player.getOffhandItem();

        Predicate<ItemStack> pred1 = getPredicate(item1.getValue());
        Predicate<ItemStack> pred2 = getPredicate(item2.getValue());

        Predicate<ItemStack> targetPred = (pred1 != null && pred1.test(offhand)) ? pred2 : pred1;
        executeItemSwap(targetPred);
    }

    private Predicate<ItemStack> getPredicate(String type) {
        if (type == null) return null;
        return switch (type) {
            case "Totem" -> stack -> stack.is(Items.TOTEM_OF_UNDYING);
            case "Enchanted Totem" -> stack -> stack.is(Items.TOTEM_OF_UNDYING) && stack.isEnchanted();
            case "Player Head" -> stack -> stack.is(Items.PLAYER_HEAD);
            case "Golden Apple" -> stack -> stack.is(Items.GOLDEN_APPLE);
            default -> null;
        };
    }

    private int findAnySlot(LocalPlayer player, Predicate<ItemStack> predicate) {
        return InventoryUtil.findPlayerMenuSlot(player, predicate);
    }
}