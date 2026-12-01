package cr7.mentality.kitty.display.mainmenu.title;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Skins;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.client.sounds.MenuNoiseManager;
import cr7.mentality.auxiliary.client.sounds.MySoundEvents;
import cr7.mentality.auxiliary.client.sounds.SoundUtil;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.math.anim.EaseAnimation;
import cr7.mentality.auxiliary.render.MenuBackgroundShader;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.kitty.sosiski.account.AccountManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;

public class CustomTitleScreen extends Screen {

    private static boolean firstLaunch = true;

    private static final float BTN_W = 180.0F;
    private static final float BTN_H = 30.0F;
    private static final float BTN_SPACING = 7.0F;
    private static final String[] BUTTON_TITLES = {"Single Player", "Multi Player", "Alt Manager", "Settings", "Quit"};
    public static int backgroundStyle = 0;
    private int previousBackgroundStyle = backgroundStyle;
    private final EaseAnimation backgroundEase = new EaseAnimation(350L, EaseAnimation.Easing.EASE_OUT_CUBIC);
    private boolean shaderPickerOpen = false;
    private final Animation shaderPickerAnim = new Animation(0.0F, 0.20F);

    private Screen pendingScreen = null;
    private boolean isTransitioningOut = false;
    private final EaseAnimation screenTransition = new EaseAnimation(280L, EaseAnimation.Easing.EASE_OUT_CUBIC);
    private final Animation logoAnim = new Animation(0.0F, 0.08F);
    private final Animation[] buttonAnims = new Animation[BUTTON_TITLES.length];
    private final Animation shaderBtnAnim = new Animation(0.0F, 0.18F);
    private final AccountBarabashki accountBarabashki = new AccountBarabashki();

    public CustomTitleScreen() {
        super(Component.literal("Main Menu"));
        for (int i = 0; i < buttonAnims.length; i++) {
            buttonAnims[i] = new Animation(0.0F, 0.18F);
        }
    }

    @Override
    protected void init() {
        super.init();
        AccountManager.getInstance().applyActiveSession();
        this.previousBackgroundStyle = backgroundStyle;
        this.logoAnim.setValue(0.0F);
        this.logoAnim.setTarget(1.0F);

        this.screenTransition.animate(0.0F, 1.0F, 280L, EaseAnimation.Easing.EASE_OUT_CUBIC);
        this.isTransitioningOut = false;
        this.pendingScreen = null;

        if (firstLaunch) {
            SoundUtil.playSound(MySoundEvents.MAIN_INIT, 1.0F, 1.0F);
            firstLaunch = false;
        }
        MenuNoiseManager.play();
    }

    @Override
    public void removed() {
        super.removed();
        MenuNoiseManager.fadeOut();
    }

    private void switchScreen(Screen target) {
        if (this.isTransitioningOut) return;
        this.pendingScreen = target;
        this.isTransitioningOut = true;
        this.screenTransition.animate(this.screenTransition.getValue(), 0.0F, 200L, EaseAnimation.Easing.EASE_IN_QUAD);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick) {
    }

    public void renderBackground(int width, int height) {
        int accent = Theme.getAccentColor();
        if (accent == 0) accent = 0xFF5B7EFF;

        float shade = this.accountBarabashki.getAnimValue() * 0.55F;

        MenuBackgroundShader.render(
                width, height,
                this.backgroundStyle,
                this.previousBackgroundStyle,
                this.backgroundEase.getValue(),
                shade,
                0xFF101628,
                accent,
                accent
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick) {
        if (this.isTransitioningOut && this.screenTransition.isFinished() && this.pendingScreen != null) {
            this.minecraft.gui.setScreen(this.pendingScreen);
            return;
        }

        int screenWidth = this.width;
        int screenHeight = this.height;
        float alpha = this.screenTransition.getValue();

        RenderExtend.enter2D(null, extractor, null);
        try {
            Render2DUtil.beginFrame();

            this.logoAnim.update();
            this.shaderPickerAnim.setTarget(this.shaderPickerOpen ? 1.0F : 0.0F);
            this.shaderPickerAnim.update();

            renderMainInterface(screenWidth, screenHeight, mouseX, mouseY, alpha);
            renderTopLeftAccount(alpha);

            if (this.shaderPickerAnim.getValue() > 0.005F) {
                renderShaderPicker(screenWidth, screenHeight, mouseX, mouseY, this.shaderPickerAnim.getValue() * alpha);
            }

            this.accountBarabashki.render(screenWidth, screenHeight, mouseX, mouseY, alpha);

            Render2DUtil.flush();
        } finally {
            RenderExtend.exit2D();
        }
    }

    private void renderMainInterface(int screenWidth, int screenHeight, int mouseX, int mouseY, float globalAlpha) {
        float lAnim = this.logoAnim.getValue() * globalAlpha;
        float startX = (screenWidth - BTN_W) / 2.0F;
        float totalBtnsH = (BUTTON_TITLES.length * BTN_H) + ((BUTTON_TITLES.length - 1) * BTN_SPACING);
        float startY = (screenHeight - totalBtnsH) / 2.0F + 10.0F;
        int themeAccent = Theme.getAccentColor();

        String greeting = getGreeting() + ", " + this.minecraft.getUser().getName();
        float titleY = startY - 36.0F + (1.0F - lAnim) * 16.0F;
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, greeting, screenWidth / 2.0F, titleY, 13.0F, ColorUtil.rgba(255, 255, 255, (int) (lAnim * 255)));

        for (int i = 0; i < BUTTON_TITLES.length; i++) {
            Animation anim = buttonAnims[i];
            float y = startY + i * (BTN_H + BTN_SPACING);
            boolean hovered = !accountBarabashki.isOpen() && !shaderPickerOpen && mouseX >= startX && mouseX <= startX + BTN_W && mouseY >= y && mouseY <= y + BTN_H;

            anim.setTarget(hovered ? 1.0F : 0.0F);
            anim.update();
            float hAnim = anim.getValue();

            int normalBg = ColorUtil.interpolateColor(Theme.VAS, themeAccent, 0.12F);
            int hoveredBg = ColorUtil.interpolateColor(Theme.BG_COLOR, themeAccent, 0.32F);
            int finalBg = ColorUtil.multiplyAlpha(ColorUtil.lerp(normalBg, hoveredBg, hAnim), globalAlpha);

            Render2D.drawRoundedRect(startX, y, BTN_W, BTN_H, 6.0F, finalBg);

            int normalBorder = ColorUtil.multiplyAlpha(themeAccent, 0.12F * globalAlpha);
            int hoveredBorder = ColorUtil.multiplyAlpha(themeAccent, 0.50F * globalAlpha);
            Render2D.drawRoundedOutline(startX, y, BTN_W, BTN_H, 6.0F, 0.1F, ColorUtil.lerp(normalBorder, hoveredBorder, hAnim));

            String localizedTitle = Localization.get(BUTTON_TITLES[i]);
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, localizedTitle, screenWidth / 2.0F, y + (BTN_H - 10.0F) / 2.0F + 1.0F, 10.0F,
                    ColorUtil.multiplyAlpha(ColorUtil.lerp(Theme.TEXT_MAIN, ColorUtil.WHITE, hAnim), globalAlpha));
        }

        float shaderBtnY = startY + BUTTON_TITLES.length * (BTN_H + BTN_SPACING) + 4.0F;
        float shaderBtnH = 22.0F;
        boolean shaderHovered = !accountBarabashki.isOpen() && mouseX >= startX && mouseX <= startX + BTN_W && mouseY >= shaderBtnY && mouseY <= shaderBtnY + shaderBtnH;

        shaderBtnAnim.setTarget(shaderHovered || shaderPickerOpen ? 1.0F : 0.0F);
        shaderBtnAnim.update();
        float sbAnim = shaderBtnAnim.getValue();

        int sBg = ColorUtil.multiplyAlpha(ColorUtil.interpolateColor(Theme.VAS, themeAccent, 0.18F * sbAnim), globalAlpha);
        Render2D.drawRoundedRect(startX, shaderBtnY, BTN_W, shaderBtnH, 5.0F, sBg);
        Render2D.drawRoundedOutline(startX, shaderBtnY, BTN_W, shaderBtnH, 5.0F, 0.2F, ColorUtil.multiplyAlpha(themeAccent, (0.15F + sbAnim * 0.35F) * globalAlpha));

        String curStyleName = backgroundStyle == 0 ? "ДЫмок" : (backgroundStyle == 1 ? "Аврора" : "Волны");
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, "Фон: " + curStyleName, screenWidth / 2.0F, shaderBtnY + 6.5F, 8.5F,
                ColorUtil.multiplyAlpha(ColorUtil.lerp(Theme.TEXT_MUTED, ColorUtil.WHITE, sbAnim), globalAlpha));
    }

    private void renderShaderPicker(int screenWidth, int screenHeight, int mouseX, int mouseY, float alpha) {
        float panelW = 340.0F;
        float panelH = 92.0F;
        float panelX = (screenWidth - panelW) / 2.0F;
        float totalBtnsH = (BUTTON_TITLES.length * BTN_H) + ((BUTTON_TITLES.length - 1) * BTN_SPACING);
        float panelY = (screenHeight - totalBtnsH) / 2.0F + totalBtnsH + 42.0F;

        int themeAccent = Theme.getAccentColor();
        Render2D.drawShadow(panelX, panelY, panelW, panelH, 8.0F, 14.0F, ColorUtil.multiplyAlpha(themeAccent, 0.15F * alpha));
        Render2D.drawRoundedRect(panelX, panelY, panelW, panelH, 8.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, alpha));

        Fonts.drawString(Fonts.SF_MEDIUM, "Выберите шейдер фона", panelX + 12.0F, panelY + 9.0F, 9.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

        String[] styleNames = {"1. ДЫмок", "2. Аврора", "3. Волны"};
        int[][] styleGradients = {
                {0xFF101628, themeAccent},
                {0xFF0B1B26, 0xFF38EF7D},
                {0xFF1B0E2A, 0xFFFF007F}
        };

        float cardW = 98.0F;
        float cardH = 54.0F;
        float cardSpacing = 8.0F;
        float startCardX = panelX + 12.0F;
        float cardY = panelY + 26.0F;

        for (int i = 0; i < 3; i++) {
            float cx = startCardX + i * (cardW + cardSpacing);
            boolean isCur = this.backgroundStyle == i;
            boolean hovered = mouseX >= cx && mouseX <= cx + cardW && mouseY >= cardY && mouseY <= cardY + cardH;

            Render2D.drawGradientRound(cx, cardY, cardW, cardH - 16.0F, 5.0F,
                    ColorUtil.multiplyAlpha(styleGradients[i][0], alpha),
                    ColorUtil.multiplyAlpha(styleGradients[i][1], alpha),
                    ColorUtil.multiplyAlpha(styleGradients[i][0], alpha),
                    ColorUtil.multiplyAlpha(styleGradients[i][1], alpha));

            Render2D.drawRoundedRect(cx, cardY + cardH - 16.0F, cardW, 16.0F, 3.0F, ColorUtil.multiplyAlpha(0xCC0D0F17, alpha));

            int borderCol = isCur ? themeAccent : (hovered ? Theme.VAS : Theme.BG_COLOR);
            Render2D.drawRoundedOutline(cx, cardY, cardW, cardH, 5.0F, isCur ? 0.5F : 0.3F, ColorUtil.multiplyAlpha(borderCol, alpha));

            Fonts.drawCenteredString(Fonts.SF_MEDIUM, styleNames[i], cx + cardW / 2.0F, cardY + cardH - 12.0F, 7.5F,
                    ColorUtil.multiplyAlpha(isCur ? themeAccent : ColorUtil.WHITE, alpha));
        }
    }

    private void renderTopLeftAccount(float alpha) {
        String curUser = this.minecraft.getUser().getName();
        float fontSize = 9.5F;
        float textW = Fonts.SF_MEDIUM.getWidth(curUser, fontSize);
        float iconSize = 14.0F;
        float paddingX = 8.0F;
        float paddingY = 4.5F;
        float totalW = iconSize + 6.0F + textW + (paddingX * 2);
        float totalH = iconSize + (paddingY * 2);

        float x = 12.0F;
        float y = 12.0F;

        int bgCol = ColorUtil.multiplyAlpha(ColorUtil.interpolateColor(0xCC0E1017, Theme.getAccentColor(), 0.14F), alpha);
        Render2D.drawRoundedRect(x, y, totalW, totalH, 6.0F, bgCol);

        Identifier skin = Skins.getSkin(curUser);
        Render2D.drawHead(skin, x + paddingX, y + paddingY, iconSize, 2.0F);

        Fonts.drawString(Fonts.SF_MEDIUM, curUser, x + paddingX + iconSize + 6.0F, y + paddingY + 2.5F, fontSize, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(event, bl);

        double mx = event.x();
        double my = event.y();

        if (this.accountBarabashki.mouseClicked(mx, my, event.button())) {
            return true;
        }

        if (this.shaderPickerOpen) {
            float panelW = 340.0F;
            float panelH = 92.0F;
            float panelX = (this.width - panelW) / 2.0F;
            float totalBtnsH = (BUTTON_TITLES.length * BTN_H) + ((BUTTON_TITLES.length - 1) * BTN_SPACING);
            float panelY = (this.height - totalBtnsH) / 2.0F + totalBtnsH + 42.0F;

            if (mx >= panelX && mx <= panelX + panelW && my >= panelY && my <= panelY + panelH) {
                float cardW = 98.0F;
                float cardH = 54.0F;
                float cardSpacing = 8.0F;
                float startCardX = panelX + 12.0F;
                float cardY = panelY + 26.0F;

                for (int i = 0; i < 3; i++) {
                    float cx = startCardX + i * (cardW + cardSpacing);
                    if (mx >= cx && mx <= cx + cardW && my >= cardY && my <= cardY + cardH) {
                        this.previousBackgroundStyle = this.backgroundStyle;
                        this.backgroundStyle = i;
                        this.backgroundEase.animate(0.0F, 1.0F, 350L, EaseAnimation.Easing.EASE_OUT_CUBIC);
                        this.shaderPickerOpen = false;
                        return true;
                    }
                }
                return true;
            } else {
                this.shaderPickerOpen = false;
            }
        }

        float startX = (this.width - BTN_W) / 2.0F;
        float totalBtnsH = (BUTTON_TITLES.length * BTN_H) + ((BUTTON_TITLES.length - 1) * BTN_SPACING);
        float startY = (this.height - totalBtnsH) / 2.0F + 10.0F;

        for (int i = 0; i < BUTTON_TITLES.length; i++) {
            float y = startY + i * (BTN_H + BTN_SPACING);
            if (mx >= startX && mx <= startX + BTN_W && my >= y && my <= y + BTN_H) {
                switch (i) {
                    case 0 -> switchScreen(new SelectWorldScreen(this));
                    case 1 -> switchScreen(new JoinMultiplayerScreen(this));
                    case 2 -> this.accountBarabashki.open();
                    case 3 -> switchScreen(new OptionsScreen(this, this.minecraft.options, false));
                    case 4 -> switchScreen(new ConfirmScreen(c -> { if (c) this.minecraft.stop(); else this.minecraft.gui.setScreen(this); }, Component.literal("Quit"), Component.literal("Are you sure?")));
                }
                return true;
            }
        }

        float shaderBtnY = startY + BUTTON_TITLES.length * (BTN_H + BTN_SPACING) + 4.0F;
        if (mx >= startX && mx <= startX + BTN_W && my >= shaderBtnY && my <= shaderBtnY + 22.0F) {
            this.shaderPickerOpen = !this.shaderPickerOpen;
            return true;
        }

        return super.mouseClicked(event, bl);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.accountBarabashki.mouseScrolled(mouseX, mouseY, verticalAmount)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.accountBarabashki.keyPressed(event)) {
            return true;
        }
        if (this.shaderPickerOpen && event.key() == GLFW.GLFW_KEY_ESCAPE) {
            this.shaderPickerOpen = false;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (this.accountBarabashki.onChar(event.codepoint())) {
            return true;
        }
        return super.charTyped(event);
    }

    private String getGreeting() {
        int hour = LocalTime.now().getHour();
        if (hour >= 5 && hour < 12) return "Доброе утро";
        if (hour >= 12 && hour < 17) return "Добрый день";
        if (hour >= 17 && hour < 22) return "Добрый вечер";
        return "Доброй ночи";
    }
}