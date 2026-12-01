package cr7.mentality.enjoy.mixin.client;

import cr7.mentality.auxiliary.client.persiki.AHUtils;
import cr7.mentality.kitty.module.impl.utility.AHHelper;
import cr7.mentality.kitty.module.impl.utility.ItemScroller;
import cr7.mentality.kitty.module.impl.utility.BetterMinecraft;
import cr7.mentality.kitty.module.impl.utility.ShulkerPreview;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin extends Screen {

    @Shadow @Nullable protected Slot hoveredSlot;
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;

    @Shadow private @Nullable Slot getHoveredSlot(final double x, final double y) { return null; }

    @Unique private boolean mentality$isDroppingInv = false;
    @Unique private boolean mentality$isLootingChest = false;
    @Unique private boolean mentality$isStoringChest = false;
    @Unique private boolean mentality$isDroppingChest = false;

    @Unique private Button mentality$dropInvBtn;
    @Unique private Button mentality$lootChestBtn;
    @Unique private Button mentality$storeChestBtn;
    @Unique private Button mentality$dropChestBtn;

    @Unique private boolean mentality$isAuction = false;
    @Unique private Slot mentality$cheapSlot = null;
    @Unique private Slot mentality$goodSlot = null;
    @Unique private long mentality$lastAhScan = 0L;
    @Unique private boolean mentality$invPushed = false;

    protected AbstractContainerScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void mentality$onInitAnimation(CallbackInfo ci) {
        if (BetterMinecraft.INSTANCE != null && BetterMinecraft.INSTANCE.isInvAnimation()) {
            BetterMinecraft.INSTANCE.resetInvAnimation();
        }
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void mentality$initButtons(CallbackInfo ci) {
        if ((Object) this instanceof CreativeModeInventoryScreen) return;

        boolean isPlayerInv = (Object) this instanceof InventoryScreen;
        int btnY = this.topPos - 22;

        if (isPlayerInv) {
            int btnWidth = 100;
            int btnX = this.leftPos + (this.imageWidth - btnWidth) / 2;
            this.mentality$dropInvBtn = Button.builder(Component.literal("Выбросить все"), b -> {
                this.mentality$isDroppingInv = !this.mentality$isDroppingInv;
                this.mentality$updateButtonLabels();
            }).bounds(btnX, btnY, btnWidth, 18).build();
            this.addRenderableWidget(this.mentality$dropInvBtn);
        } else {
            int btnWidth = 56;
            int gap = 3;
            int totalWidth = btnWidth * 3 + gap * 2;
            int startX = this.leftPos + (this.imageWidth - totalWidth) / 2;

            this.mentality$lootChestBtn = Button.builder(Component.literal("Забрать"), b -> {
                this.mentality$isLootingChest = !this.mentality$isLootingChest;
                this.mentality$isStoringChest = false;
                this.mentality$isDroppingChest = false;
                this.mentality$updateButtonLabels();
            }).bounds(startX, btnY, btnWidth, 18).build();

            this.mentality$storeChestBtn = Button.builder(Component.literal("Сложить"), b -> {
                this.mentality$isStoringChest = !this.mentality$isStoringChest;
                this.mentality$isLootingChest = false;
                this.mentality$isDroppingChest = false;
                this.mentality$updateButtonLabels();
            }).bounds(startX + btnWidth + gap, btnY, btnWidth, 18).build();

            this.mentality$dropChestBtn = Button.builder(Component.literal("Выкинуть"), b -> {
                this.mentality$isDroppingChest = !this.mentality$isDroppingChest;
                this.mentality$isLootingChest = false;
                this.mentality$isStoringChest = false;
                this.mentality$updateButtonLabels();
            }).bounds(startX + (btnWidth + gap) * 2, btnY, btnWidth, 18).build();

            this.addRenderableWidget(this.mentality$lootChestBtn);
            this.addRenderableWidget(this.mentality$storeChestBtn);
            this.addRenderableWidget(this.mentality$dropChestBtn);
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void mentality$onPreExtractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (BetterMinecraft.INSTANCE != null && BetterMinecraft.INSTANCE.isInvAnimation()) {
            float scale = BetterMinecraft.INSTANCE.getInvScale();
            if (scale < 0.999F) {
                float centerX = this.width / 2.0F;
                float centerY = this.height / 2.0F;
                graphics.pose().pushMatrix();
                graphics.pose().translate(centerX, centerY);
                graphics.pose().scale(scale, scale);
                graphics.pose().translate(-centerX, -centerY);
                this.mentality$invPushed = true;
            }
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void mentality$onPostExtractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (this.mentality$invPushed) {
            graphics.pose().popMatrix();
            this.mentality$invPushed = false;
        }
    }

    @Inject(method = "containerTick", at = @At("HEAD"))
    private void mentality$onContainerTick(CallbackInfo ci) {
        if (this.minecraft.player == null || this.minecraft.gameMode == null) return;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;

        int itemsPerTick = 1;
        int processed = 0;

        if (this.mentality$isDroppingInv) {
            boolean hasMore = false;
            for (Slot slot : screen.getMenu().slots) {
                if (slot.hasItem() && !slot.getItem().isEmpty()) {
                    this.minecraft.gameMode.handleContainerInput(screen.getMenu().containerId, slot.index, 1, ContainerInput.THROW, this.minecraft.player);
                    hasMore = true;
                    if (++processed >= itemsPerTick) break;
                }
            }
            if (!hasMore) { this.mentality$isDroppingInv = false; this.mentality$updateButtonLabels(); }
        } else if (this.mentality$isLootingChest) {
            boolean hasMore = false;
            for (Slot slot : screen.getMenu().slots) {
                if (mentality$isContainerSlot(slot) && slot.hasItem() && !slot.getItem().isEmpty()) {
                    this.minecraft.gameMode.handleContainerInput(screen.getMenu().containerId, slot.index, 0, ContainerInput.QUICK_MOVE, this.minecraft.player);
                    hasMore = true;
                    if (++processed >= itemsPerTick) break;
                }
            }
            if (!hasMore) { this.mentality$isLootingChest = false; this.mentality$updateButtonLabels(); }
        } else if (this.mentality$isStoringChest) {
            boolean hasMore = false;
            for (Slot slot : screen.getMenu().slots) {
                if (!mentality$isContainerSlot(slot) && slot.hasItem() && !slot.getItem().isEmpty()) {
                    this.minecraft.gameMode.handleContainerInput(screen.getMenu().containerId, slot.index, 0, ContainerInput.QUICK_MOVE, this.minecraft.player);
                    hasMore = true;
                    if (++processed >= itemsPerTick) break;
                }
            }
            if (!hasMore) { this.mentality$isStoringChest = false; this.mentality$updateButtonLabels(); }
        } else if (this.mentality$isDroppingChest) {
            boolean hasMore = false;
            for (Slot slot : screen.getMenu().slots) {
                if (mentality$isContainerSlot(slot) && slot.hasItem() && !slot.getItem().isEmpty()) {
                    this.minecraft.gameMode.handleContainerInput(screen.getMenu().containerId, slot.index, 1, ContainerInput.THROW, this.minecraft.player);
                    hasMore = true;
                    if (++processed >= itemsPerTick) break;
                }
            }
            if (!hasMore) { this.mentality$isDroppingChest = false; this.mentality$updateButtonLabels(); }
        }

        if (AHHelper.INSTANCE != null && AHHelper.INSTANCE.isEnabled()) {
            this.mentality$isAuction = AHUtils.isAuction(screen.getMenu(), this.title);
            long now = System.currentTimeMillis();
            if (this.mentality$isAuction && now - this.mentality$lastAhScan > 100L) {
                this.mentality$lastAhScan = now;
                mentality$scanAuctionSlots(screen);
            }
        } else {
            this.mentality$cheapSlot = null;
            this.mentality$goodSlot = null;
        }
    }

    @Unique
    private void mentality$scanAuctionSlots(AbstractContainerScreen<?> screen) {
        List<Slot> validSlots = new ArrayList<>();
        int maxSlots = Math.min(45, screen.getMenu().slots.size());

        for (int i = 0; i < maxSlots; i++) {
            Slot slot = screen.getMenu().slots.get(i);
            ItemStack stack = slot.getItem();
            if (AHHelper.INSTANCE.shouldIgnore(stack)) continue;

            long price = AHUtils.getPrice(stack);
            if (price > 0 && price != Long.MAX_VALUE) {
                validSlots.add(slot);
            }
        }

        Slot green = null;
        Slot yellow = null;

        if (!validSlots.isEmpty()) {
            long lowestTotal = Long.MAX_VALUE;
            int bestGreenScore = -1;

            for (Slot slot : validSlots) {
                ItemStack stack = slot.getItem();
                long price = AHUtils.getPrice(stack);
                int score = AHHelper.INSTANCE.getEnchantPriorityScore(stack);

                if (score > bestGreenScore || (score == bestGreenScore && price < lowestTotal)) {
                    bestGreenScore = score;
                    lowestTotal = price;
                    green = slot;
                }
            }

            if (validSlots.size() > 1) {
                long lowestUnit = Long.MAX_VALUE;
                int bestYellowScore = -1;

                for (Slot slot : validSlots) {
                    if (slot == green) continue;
                    ItemStack stack = slot.getItem();
                    long price = AHUtils.getPrice(stack);
                    int count = Math.max(1, stack.getCount());
                    long unitPrice = price / count;
                    int score = AHHelper.INSTANCE.getEnchantPriorityScore(stack);

                    if (score > bestYellowScore || (score == bestYellowScore && unitPrice < lowestUnit)) {
                        bestYellowScore = score;
                        lowestUnit = unitPrice;
                        yellow = slot;
                    }
                }
            }
        }

        this.mentality$cheapSlot = green;
        this.mentality$goodSlot = yellow;
    }

    @Inject(method = "extractSlots", at = @At("TAIL"))
    private void mentality$drawAhHighlights(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (AHHelper.INSTANCE == null || !AHHelper.INSTANCE.isEnabled() || !this.mentality$isAuction) return;

        if (this.mentality$cheapSlot != null) {
            int sx = this.mentality$cheapSlot.x;
            int sy = this.mentality$cheapSlot.y;
            graphics.fill(sx, sy, sx + 16, sy + 16, AHHelper.INSTANCE.cheapSlotColor.getValue());
        }

        if (this.mentality$goodSlot != null) {
            int sx = this.mentality$goodSlot.x;
            int sy = this.mentality$goodSlot.y;
            graphics.fill(sx, sy, sx + 16, sy + 16, AHHelper.INSTANCE.goodSlotColor.getValue());
        }
    }

    @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
    private void mentality$onExtractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
            AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
            if (screen.getMenu().getCarried().isEmpty()) {
                if (ShulkerPreview.render(graphics, this.hoveredSlot.getItem(), mouseX, mouseY)) {
                    ci.cancel();
                }
            }
        }
    }

    @Inject(method = "getTooltipFromContainerItem", at = @At("RETURN"), cancellable = true)
    private void mentality$addUnitPriceToTooltip(ItemStack stack, CallbackInfoReturnable<List<Component>> cir) {
        if (AHHelper.INSTANCE == null || !AHHelper.INSTANCE.isEnabled() || !AHHelper.INSTANCE.showPricePerUnit.get() || !this.mentality$isAuction) return;
        if (stack.isEmpty() || stack.getCount() <= 1) return;

        long totalPrice = AHUtils.getPrice(stack);
        if (totalPrice == Long.MAX_VALUE || totalPrice <= 0) return;

        long unitPrice = totalPrice / stack.getCount();
        List<Component> original = new ArrayList<>(cir.getReturnValue());

        Component unitText = Component.literal("§7Цена за шт: §a$" + formatPrice(unitPrice));
        original.add(unitText);
        cir.setReturnValue(original);
    }

    @Unique
    private String formatPrice(long price) {
        if (price >= 1_000_000) return String.format("%.1fM", price / 1_000_000.0);
        if (price >= 1_000) return String.format("%.1fK", price / 1_000.0);
        return String.valueOf(price);
    }

    @Unique
    private boolean mentality$isContainerSlot(Slot slot) {
        if (this.minecraft.player == null) return false;
        return slot.container != this.minecraft.player.getInventory();
    }

    @Unique
    private void mentality$updateButtonLabels() {
        if (this.mentality$dropInvBtn != null) this.mentality$dropInvBtn.setMessage(Component.literal(this.mentality$isDroppingInv ? "§cСтоп..." : "Выбросить все"));
        if (this.mentality$lootChestBtn != null) this.mentality$lootChestBtn.setMessage(Component.literal(this.mentality$isLootingChest ? "§cСтоп..." : "Забрать"));
        if (this.mentality$storeChestBtn != null) this.mentality$storeChestBtn.setMessage(Component.literal(this.mentality$isStoringChest ? "§cСтоп..." : "Сложить"));
        if (this.mentality$dropChestBtn != null) this.mentality$dropChestBtn.setMessage(Component.literal(this.mentality$isDroppingChest ? "§cСтоп..." : "Выкинуть"));
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void mentality$onRemoved(CallbackInfo ci) {
        this.mentality$isDroppingInv = false;
        this.mentality$isLootingChest = false;
        this.mentality$isStoringChest = false;
        this.mentality$dropChestBtn = null;
        this.mentality$cheapSlot = null;
        this.mentality$goodSlot = null;
        if (BetterMinecraft.INSTANCE != null) {
            BetterMinecraft.INSTANCE.resetInvAnimation();
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void onItemScrollerMouseDragged(MouseButtonEvent event, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        if (ItemScroller.INSTANCE != null && ItemScroller.INSTANCE.isEnabled()) {
            Slot slot = this.getHoveredSlot(event.x(), event.y());
            if (ItemScroller.INSTANCE.onMouseDragged((AbstractContainerScreen<?>) (Object) this, slot, event)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void onItemScrollerMouseClicked(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (ItemScroller.INSTANCE != null && ItemScroller.INSTANCE.isEnabled()) {
            Slot slot = this.getHoveredSlot(event.x(), event.y());
            ItemScroller.INSTANCE.onMouseClicked(slot);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"))
    private void onItemScrollerMouseReleased(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (ItemScroller.INSTANCE != null) {
            ItemScroller.INSTANCE.onMouseReleased();
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void onItemScrollerKeyPressed(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (ItemScroller.INSTANCE != null && ItemScroller.INSTANCE.isEnabled()) {
            if (ItemScroller.INSTANCE.onKeyPressed((AbstractContainerScreen<?>) (Object) this, this.hoveredSlot, event)) {
                cir.setReturnValue(true);
            }
        }
    }
}