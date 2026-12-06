package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.kidscry2day.SettingsScreen;

import java.lang.reflect.Field;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;


@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {

    @Shadow @Nullable private Button disconnectButton;

    @Unique
    private static final Identifier TG_ICON = Identifier.fromNamespaceAndPath("mentality", "images/ui/soc/tg.png");
    @Unique
    private static final Identifier DS_ICON = Identifier.fromNamespaceAndPath("mentality", "images/ui/soc/ds.png");

    @Unique private static final String TG_LINK = "https://t.me/mentality_dlc";
    @Unique private static final String DS_LINK = "https://discord.gg/UuxthXeEwg";

    @Unique private Button tgButton;
    @Unique private Button dsButton;
    @Unique private Button settingsButton;

    @Unique private float screenAlpha = 0.0F;
    @Unique private boolean closing = false;
    @Unique private boolean readyToClose = false;
    @Unique private Runnable pendingAction = null;
    @Unique private final Map<AbstractWidget, Animation> hoverAnims = new HashMap<>();

    protected PauseScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void aaa(CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void onInitTail(CallbackInfo ci) {
        this.screenAlpha = 0.0F;
        this.closing = false;
        this.readyToClose = false;
        this.pendingAction = null;
        this.hoverAnims.clear();
        String optionsLabel = Component.translatable("menu.options").getString();
        for (GuiEventListener child : this.children()) {
            if (child instanceof Button button && button != this.disconnectButton
                    && button.getMessage().getString().equals(optionsLabel)) {
                button.setMessage(Component.literal("Настройки"));
            }
        }

        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;

        for (GuiEventListener child : this.children()) {
            if (child instanceof AbstractWidget w && !(w instanceof StringWidget)) {
                minY = Math.min(minY, w.getY());
                maxY = Math.max(maxY, w.getY() + w.getHeight());
            }
        }

        int socBlockH = 34;
        int totalContentH = (maxY - minY) + socBlockH;
        int targetMinY = (this.height - totalContentH) / 2;
        int shiftY = targetMinY - minY;

        if (shiftY != 0) {
            for (GuiEventListener child : this.children()) {
                if (child instanceof AbstractWidget w) {
                    w.setY(w.getY() + shiftY);
                }
            }
        }

        if (this.disconnectButton != null) {
            int discX = this.disconnectButton.getX();
            int discY = this.disconnectButton.getY();
            int discW = this.disconnectButton.getWidth();
            int discH = this.disconnectButton.getHeight();

            int socSize = 22;
            int gap = 8;
            int totalSocW = (socSize * 3) + (gap * 2);

            int startSocX = discX + (discW - totalSocW) / 2;
            int startSocY = discY + discH + 8;

            this.tgButton = Button.builder(Component.literal("TG"), b -> openUrlSafe(TG_LINK))
                    .bounds(startSocX, startSocY, socSize, socSize)
                    .build();

            this.dsButton = Button.builder(Component.literal("DS"), b -> openUrlSafe(DS_LINK))
                    .bounds(startSocX + socSize + gap, startSocY, socSize, socSize)
                    .build();

            this.settingsButton = Button.builder(Component.literal("Настройки"), b -> {
                this.closing = true;
                this.pendingAction = () -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreenAndShow(new SettingsScreen(this, this.minecraft.options));
                    }
                };
            }).bounds(startSocX + (socSize + gap) * 2, startSocY, socSize, socSize).build();

            this.addRenderableWidget(this.tgButton);
            this.addRenderableWidget(this.dsButton);
            this.addRenderableWidget(this.settingsButton);
        }

        wrapButtonActions();
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void onExtractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        ci.cancel();

        if (this.closing) {
            this.screenAlpha = Math.max(0.0F, this.screenAlpha - 0.12F);
            if (this.screenAlpha <= 0.01F) {
                if (this.pendingAction != null) {
                    Runnable action = this.pendingAction;
                    this.pendingAction = null;
                    new Thread(() -> {
                        try {
                            Thread.sleep(15);
                        } catch (InterruptedException ignored) {}
                        if (this.minecraft != null) {
                            this.minecraft.execute(action);
                        }
                    }, "mentality-Deferred-Action").start();
                }
                return;
            }
        } else {
            this.screenAlpha = Math.min(1.0F, this.screenAlpha + 0.10F);
        }

        int screenWidth = this.width;
        int screenHeight = this.height;

        RenderExtend.enter2D(null, graphics, null);
        try {
            Render2DUtil.beginFrame();

            int overlayColor = ColorUtil.rgba(8, 10, 15, (int) (45 * this.screenAlpha));
            if (Theme.getBackgroundMode().equalsIgnoreCase("Blur")) {
                Render2D.drawBlur(0, 0, screenWidth, screenHeight, 8.0F, overlayColor, this.screenAlpha);
            } else {
                Render2D.drawRect(0, 0, screenWidth, screenHeight, overlayColor);
            }

            int accent = Theme.getAccentColor();

            int topButtonY = screenHeight;
            for (GuiEventListener child : this.children()) {
                if (child instanceof AbstractWidget w && w != this.tgButton && w != this.dsButton
                        && w != this.settingsButton && !(w instanceof StringWidget)) {
                    topButtonY = Math.min(topButtonY, w.getY());
                }
            }
            float titleY = Math.max(16.0F, topButtonY - 18.0F);
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, Localization.get(this.title.getString()), screenWidth / 2.0F, titleY, 11.5F,
                    ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, this.screenAlpha));

            for (GuiEventListener child : this.children()) {
                if (child instanceof AbstractWidget widget && widget.visible) {
                    if (widget instanceof StringWidget) continue;

                    int wx = widget.getX();
                    int wy = widget.getY();
                    int ww = widget.getWidth();
                    int wh = widget.getHeight();

                    boolean hovered = !closing && widget.isHovered();
                    boolean active = widget.active;

                    Animation anim = hoverAnims.computeIfAbsent(widget, w -> new Animation(0.0F, 0.22F));
                    anim.setTarget(hovered && active ? 1.0F : 0.0F);
                    anim.update();
                    float hProgress = anim.getValue();

                    int baseBg = active ? 0x5012141D : 0x2A101118;
                    int bgCol = ColorUtil.lerp(baseBg, Theme.getAccentWithAlpha(65), hProgress);
                    Render2D.drawRoundedRect(wx, wy, ww, wh, 4.5F, ColorUtil.multiplyAlpha(bgCol, this.screenAlpha));

                    if (hProgress > 0.01F) {
                        Render2D.drawRoundedOutline(wx, wy, ww, wh, 4.5F, 0.8F, ColorUtil.multiplyAlpha(accent, this.screenAlpha * 0.65F * hProgress));
                    }
                    if (widget == this.tgButton) {
                        if (hProgress > 0.01F) {
                            Render2D.drawRoundedOutline(wx, wy, ww, wh, 4.5F, 0.8F, ColorUtil.multiplyAlpha(0xFF229ED9, this.screenAlpha * hProgress));
                        }
                        Render2D.drawTexture(TG_ICON, wx + 4.5F, wy + 4.5F, 13.0F, 13.0F, ColorUtil.multiplyAlpha(0xFFFFFFFF, this.screenAlpha));
                        continue;
                    }

                    if (widget == this.dsButton) {
                        if (hProgress > 0.01F) {
                            Render2D.drawRoundedOutline(wx, wy, ww, wh, 4.5F, 0.8F, ColorUtil.multiplyAlpha(0xFF5865F2, this.screenAlpha * hProgress));
                        }
                        Render2D.drawTexture(DS_ICON, wx + 4.5F, wy + 4.5F, 13.0F, 13.0F, ColorUtil.multiplyAlpha(0xFFFFFFFF, this.screenAlpha));
                        continue;
                    }

                    if (widget == this.settingsButton) {
                        if (hProgress > 0.01F) {
                            Render2D.drawRoundedOutline(wx, wy, ww, wh, 4.5F, 0.8F, ColorUtil.multiplyAlpha(accent, this.screenAlpha * hProgress));
                        }
                        Fonts.drawIcon(IconUse.GEAR, wx + 4.5F, wy + 4.5F, 13.0F,
                                ColorUtil.multiplyAlpha(ColorUtil.lerp(Theme.TEXT_MAIN, accent, hProgress), this.screenAlpha));
                        continue;
                    }

                    if (ww > 28) {
                        int textCol = !active ? 0xFF656778 : ColorUtil.lerp(Theme.TEXT_MAIN, ColorUtil.WHITE, hProgress);
                        String text = Localization.get(widget.getMessage().getString());
                        Fonts.drawCenteredString(Fonts.SF_MEDIUM, text, wx + (ww / 2.0F), wy + (wh - 9.0F) / 2.0F + 0.5F, 9.0F,
                                ColorUtil.multiplyAlpha(textCol, this.screenAlpha));
                    }
                }
            }

            Render2DUtil.flush();
        } finally {
            RenderExtend.exit2D();
        }

        for (GuiEventListener child : this.children()) {
            if (child instanceof AbstractWidget widget && widget.visible && widget.getWidth() <= 28) {
                if (widget != this.tgButton && widget != this.dsButton && widget != this.settingsButton) {
                    widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
                }
            }
        }
    }

    @Inject(method = "onClose", at = @At("HEAD"), cancellable = true)
    private void onOnClose(CallbackInfo ci) {
        if (!this.readyToClose) {
            ci.cancel();
            if (!this.closing) {
                this.closing = true;
                this.pendingAction = () -> {
                    this.readyToClose = true;
                    this.onClose();
                };
            }
        }
    }

    @Unique
    private void wrapButtonActions() {
        for (GuiEventListener child : this.children()) {
            if (child instanceof Button button && button != this.tgButton && button != this.dsButton
                    && button != this.settingsButton && button != this.disconnectButton) {
                try {
                    for (Field f : Button.class.getDeclaredFields()) {
                        if (Button.OnPress.class.isAssignableFrom(f.getType())) {
                            f.setAccessible(true);
                            Button.OnPress original = (Button.OnPress) f.get(button);
                            if (original != null) {
                                f.set(button, (Button.OnPress) b -> {
                                    if (this.closing) return;
                                    this.closing = true;
                                    this.pendingAction = () -> original.onPress(b);
                                });
                            }
                            break;
                        }
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    @Unique
    private static void openUrlSafe(String url) {
        try {
            Util.getPlatform().openUri(new URI(url));
        } catch (Exception e) {
            try {
                if (java.awt.Desktop.isDesktopSupported()) {
                    java.awt.Desktop.getDesktop().browse(new URI(url));
                }
            } catch (Exception ignored) {}
        }
    }
}