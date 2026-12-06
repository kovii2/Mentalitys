package cr7.mentality.kitty.display.kidscry2day;

import com.mojang.blaze3d.platform.NativeImage;
import cr7.mentality.kitty.display.mainmenu.PanelPalette;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

public class SettingsScreen extends Screen {
    private static final String[] TAB_LABELS = {"Главные", "Звуки", "Графика", "Управление", "Язык", "Чат", "Ресурспаки", "Возможности"};
    private  IconUse[] TAB_ICONS = {IconUse.BADGE_V2, IconUse.LIST_V2, IconUse.WINDOW_V2, IconUse.KEYBOARD, IconUse.NETWORK_V2, IconUse.CUBE_V2, IconUse.GEAR_V2, IconUse.HEART_V2};
    private static final int TAB_LANG = 4;
    private static final int TAB_PACKS = 6;
    private static final int COLOR_CHECK = 0xFF4EFA8A;
    private static final int COLOR_CROSS = 0xFFFA4E4E;
    private static final float PAD = 12;
    private static final float TITLE_H = 22;
    private static final float TABS_H = 34;
    private static final float ROW_H = 21;
    private static final float HEADER_H = 19;
    private static final float COL_GAP = 9;
    private static final float FOOTER_H = 34;
    private static final float LIST_ROW = 18;
    private static final float PACK_ROW = 26;
    private static final float SEARCH_H = 19;
    private interface Item {}
    private record Section(String title) implements Item {}
    private record Opt(OptionInstance<?> option) implements Item {}
    private record ToggleItem(String label, BooleanSupplier state, Runnable toggle) implements Item {}
    private record Action(String label, Runnable run) implements Item {}
    private record SectionPos(String title, float y) {}
    private record TogglePos(String label, BooleanSupplier state, Runnable toggle, float x, float y, float w, float h) {}
    private record ActionPos(String label, Runnable run, float x, float y, float w, float h) {}
    private record WidgetPos(AbstractWidget widget, int x, int y) {}
    private record LangEntry(String code, String name) {}
    private static final Map<String, Identifier> PACK_ICONS = new HashMap<>();
    private static final Set<String> PACK_ICONS_FAILED = new HashSet<>();
    private final Screen parent;
    private final Options options;
    private int tab;
    private final Animation openAnim = new Animation(0.0F, 0.20F);
    private final Animation tabAnim = new Animation(1.0F, 0.26F);
    private float cardX;
    private float cardY;
    private float cardW;
    private float cardH;
    private float contentX;
    private float contentY;
    private float contentW;
    private float tabsY;
    private float doneX;
    private float doneY;
    private float listTop;
    private float listH;
    private float listLeftX;
    private float listRightX;
    private float listColW;
    private float leftTop;
    private float leftH;
    private float rightTop;
    private float rightH;
    private float searchX;
    private float searchY;
    private float searchW;
    private double scrollA;
    private double scrollB;
    private double scrollContent;
    private double maxScrollContent;
    private int draggingIndex = -1;
    private double dragStartY = 0.0D;
    private double currentDragY = 0.0D;
    private boolean isDragging = false;
    private int dropTargetIndex = -1;
    private final List<SectionPos> sections = new ArrayList<>();
    private final List<TogglePos> toggles = new ArrayList<>();
    private final List<ActionPos> actions = new ArrayList<>();
    private final List<WidgetPos> widgets = new ArrayList<>();
    private List<LangEntry> languages = List.of();
    private List<Pack> availablePacks = new ArrayList<>();
    private List<Pack> selectedPacks = new ArrayList<>();
    private EditBox packSearch;
    private String packQuery = "";

    public SettingsScreen(Screen parent, Options options) {
        super(Component.translatable("options.title"));
        this.parent = parent;
        this.options = options;
    }

    @Override
    public void init() {
        super.init();
        Fallings.screenActive = true;
        PACK_ICONS.clear();
        PACK_ICONS_FAILED.clear();
        this.openAnim.setValue(0.0F);
        this.openAnim.setTarget(1.0F);
        this.tabAnim.setValue(0.0F);
        this.tabAnim.setTarget(1.0F);
        this.draggingIndex = -1;
        this.isDragging = false;
        rebuild();
    }

    private void rebuild() {
        this.clearWidgets();
        this.sections.clear();
        this.toggles.clear();
        this.actions.clear();
        this.widgets.clear();
        this.packSearch = null;
        this.scrollA = 0.0D;
        this.scrollB = 0.0D;
        this.scrollContent = 0.0D;
        this.maxScrollContent = 0.0D;
        this.draggingIndex = -1;
        this.isDragging = false;

        this.cardW = Math.min(this.width - 28.0F, 480.0F);
        this.contentW = this.cardW - PAD * 2.0F;

        float titleY = PAD + 2.0F;
        this.tabsY = titleY + TITLE_H + 4.0F;
        float contentTop = this.tabsY + TABS_H + 8.0F;

        if (isListTab()) {
            this.cardH = Math.max(260.0F, Math.min(this.height - 24.0F, 460.0F));
            this.cardX = (this.width - this.cardW) / 2.0F;
            this.cardY = Math.max(12.0F, (this.height - this.cardH) / 2.0F);
            this.contentX = this.cardX + PAD;
            this.contentY = this.cardY + contentTop;
            this.doneX = this.cardX + this.cardW - PAD - 80.0F;
            this.doneY = this.cardY + this.cardH - 28.0F;

            if (this.tab == TAB_LANG) {
                this.listTop = this.contentY;
                this.listH = this.cardY + this.cardH - FOOTER_H - this.listTop;
                buildLanguages();
            } else {
                buildPacks();
            }
            return;
        }

        List<Item> items = this.itemsFor(this.tab);
        float colW = (this.contentW - COL_GAP) / 2.0F;

        List<float[]> positions = new ArrayList<>();
        List<Item> laidOut = new ArrayList<>();
        float y = 0.0F;
        int col = 0;

        for (Item item : items) {
            if (item instanceof Section section) {
                if (col != 0) {
                    y += ROW_H;
                    col = 0;
                }
                laidOut.add(section);
                positions.add(new float[]{0.0F, y});
                y += HEADER_H;
            } else if (item instanceof Opt || item instanceof ToggleItem) {
                float x = col == 0 ? 0.0F : colW + COL_GAP;
                laidOut.add(item);
                positions.add(new float[]{x, y});
                if (col == 1) y += ROW_H;
                col = (col + 1) % 2;
            } else if (item instanceof Action action) {
                if (col != 0) {
                    y += ROW_H;
                    col = 0;
                }
                laidOut.add(action);
                positions.add(new float[]{0.0F, y});
                y += ROW_H;
            }
        }
        if (col != 0) y += ROW_H;

        float totalContentH = Math.max(y, ROW_H);
        this.cardH = Math.min(contentTop + totalContentH + FOOTER_H, this.height - 24.0F);
        this.cardX = (this.width - this.cardW) / 2.0F;
        this.cardY = Math.max(12.0F, (this.height - this.cardH) / 2.0F);
        this.contentX = this.cardX + PAD;
        this.contentY = this.cardY + contentTop;
        this.listTop = this.contentY;
        this.listH = this.cardY + this.cardH - FOOTER_H - this.contentY;

        this.maxScrollContent = Math.max(0.0D, totalContentH - this.listH);
        this.doneX = this.cardX + this.cardW - PAD - 80.0F;
        this.doneY = this.cardY + this.cardH - 28.0F;

        for (int i = 0; i < laidOut.size(); i++) {
            Item item = laidOut.get(i);
            float px = positions.get(i)[0];
            float py = positions.get(i)[1];
            float x = this.contentX + px;
            float yy = this.contentY + py;

            if (item instanceof Section section) {
                this.sections.add(new SectionPos(section.title(), yy));
            } else if (item instanceof Opt opt) {
                try {
                    AbstractWidget widget = opt.option().createButton(this.options);
                    widget.setWidth(Math.round(colW));
                    widget.setHeight(19);
                    widget.setX(Math.round(x));
                    widget.setY(Math.round(yy + 1.0F));
                    this.addRenderableWidget(widget);
                    this.widgets.add(new WidgetPos(widget, Math.round(x), Math.round(yy + 1.0F)));
                } catch (Throwable ignored) {
                }
            } else if (item instanceof ToggleItem toggle) {
                this.toggles.add(new TogglePos(toggle.label(), toggle.state(), toggle.toggle(),
                        x, yy + 1.0F, colW, 19.0F));
            } else if (item instanceof Action action) {
                this.actions.add(new ActionPos(action.label(), action.run(), x, yy + 1.0F, this.contentW, 19.0F));
            }
        }
    }

    private boolean isListTab() {
        return this.tab == TAB_LANG || this.tab == TAB_PACKS;
    }

    private void buildLanguages() {
        LanguageManager manager = this.minecraft.getLanguageManager();
        List<LangEntry> entries = new ArrayList<>();
        manager.getLanguages().forEach((code, info) -> entries.add(new LangEntry(code, info.name())));
        entries.sort(Comparator.comparing(LangEntry::name, String.CASE_INSENSITIVE_ORDER));
        this.languages = entries;
    }

    private void buildPacks() {
        this.listLeftX = this.contentX;
        this.listColW = (this.contentW - COL_GAP) / 2.0F;
        this.listRightX = this.contentX + this.listColW + COL_GAP;

        this.searchX = this.listLeftX;
        this.searchY = this.contentY + 2.0F;
        this.searchW = this.listColW;

        this.packSearch = new EditBox(this.font, Math.round(this.searchX + 22.0F), Math.round(this.searchY + 3.0F),
                Math.round(this.searchW - 40.0F), 14, Component.literal(""));
        this.packSearch.setMaxLength(64);
        this.packSearch.setValue(this.packQuery);
        this.packSearch.setVisible(false);
        this.packSearch.setResponder(query -> {
            this.packQuery = query == null ? "" : query;
            this.scrollA = 0.0D;
            refreshPackLists();
        });
        this.addWidget(this.packSearch);

        this.leftTop = this.searchY + SEARCH_H + 18.0F;
        this.leftH = this.cardY + this.cardH - FOOTER_H - this.leftTop;
        this.rightTop = this.leftTop;
        this.rightH = this.leftH;

        refreshPackLists();
    }


    private boolean isDisplayable(Pack pack) {
        if (pack == null) return false;
        try {
            if (pack.isFixedPosition() || pack.isRequired()) return false;
        } catch (Throwable ignored) {}

        String id = pack.getId().toLowerCase();
        if (id.startsWith("fabric-") || id.startsWith("fabric/") ||
                id.startsWith("com_viaversion") || id.startsWith("viafabric") ||
                id.startsWith("quilt_") || id.startsWith("mod:")) {
            return false;
        }

        String title = pack.getTitle().getString().toLowerCase();
        return !title.startsWith("fabric mod \"fabric") && !title.startsWith("fabric mod \"via");
    }

    private void refreshPackLists() {
        PackRepository repository = this.minecraft.getResourcePackRepository();
        Set<String> chosen = new HashSet<>(repository.getSelectedIds());
        String query = this.packQuery == null ? "" : this.packQuery.trim().toLowerCase();

        List<Pack> available = new ArrayList<>();
        for (Pack pack : repository.getAvailablePacks()) {
            if (!isDisplayable(pack)) continue;
            if (chosen.contains(pack.getId())) continue;
            if (!query.isEmpty() && !pack.getTitle().getString().toLowerCase().contains(query)) continue;
            available.add(pack);
        }
        available.sort(Comparator.comparing(pack -> pack.getTitle().getString(), String.CASE_INSENSITIVE_ORDER));
        this.availablePacks = available;

        List<Pack> selected = new ArrayList<>();
        for (Pack pack : repository.getSelectedPacks()) {
            if (!isDisplayable(pack)) continue;
            selected.add(pack);
        }
        java.util.Collections.reverse(selected);
        this.selectedPacks = selected;
    }

    private List<Item> itemsFor(int tab) {
        List<Item> items = new ArrayList<>();
        switch (tab) {
            case 0 -> {
                items.add(new Section("Основное"));
                items.add(new Opt(this.options.fov()));
                items.add(new Opt(this.options.gamma()));
                items.add(new Opt(this.options.guiScale()));
                items.add(new Opt(this.options.fullscreen()));
                items.add(new Section("Поведение"));
                items.add(new Opt(this.options.autoJump()));
                items.add(new Opt(this.options.bobView()));
                items.add(new Opt(this.options.narrator()));
                items.add(new Opt(this.options.showSubtitles()));
                items.add(new Section("Скин"));
                for (PlayerModelPart part : PlayerModelPart.values()) {
                    items.add(new ToggleItem(part.getName().getString(),
                            () -> this.options.isModelPartEnabled(part),
                            () -> this.options.setModelPart(part, !this.options.isModelPartEnabled(part))));
                }
                items.add(new Section("Интерфейс"));
                items.add(new ToggleItem("Свой экран настроек",
                        () -> !Fallings.useVanilla,
                        () -> Fallings.useVanilla = !Fallings.useVanilla));
                items.add(new Opt(this.options.mainHand()));
            }
            case 1 -> {
                items.add(new Section("Громкость"));
                for (SoundSource source : SoundSource.values()) {
                    OptionInstance<?> instance = this.options.getSoundSourceOptionInstance(source);
                    if (instance != null) items.add(new Opt(instance));
                }
                items.add(new Section("Звук"));
                items.add(new Opt(this.options.musicFrequency()));
                items.add(new Opt(this.options.directionalAudio()));
                items.add(new Opt(this.options.soundDevice()));
                items.add(new Opt(this.options.showSubtitles()));
            }
            case 2 -> {
                items.add(new Section("Мир"));
                items.add(new Opt(this.options.renderDistance()));
                items.add(new Opt(this.options.simulationDistance()));
                items.add(new Opt(this.options.entityDistanceScaling()));
                items.add(new Opt(this.options.cloudStatus()));
                items.add(new Opt(this.options.cloudRange()));
                items.add(new Section("Качество"));
                items.add(new Opt(this.options.graphicsPreset()));
                items.add(new Opt(this.options.particles()));
                items.add(new Opt(this.options.ambientOcclusion()));
                items.add(new Opt(this.options.entityShadows()));
                items.add(new Opt(this.options.mipmapLevels()));
                items.add(new Opt(this.options.textureFiltering()));
                items.add(new Opt(this.options.biomeBlendRadius()));
                items.add(new Opt(this.options.cutoutLeaves()));
                items.add(new Opt(this.options.improvedTransparency()));
                items.add(new Opt(this.options.vignette()));
                items.add(new Section("Производительность"));
                items.add(new Opt(this.options.enableVsync()));
                items.add(new Opt(this.options.framerateLimit()));
                items.add(new Opt(this.options.prioritizeChunkUpdates()));
                items.add(new Opt(this.options.chunkSectionFadeInTime()));
            }
            case 3 -> {
                items.add(new Section("Мышь"));
                items.add(new Opt(this.options.sensitivity()));
                items.add(new Opt(this.options.invertMouseX()));
                items.add(new Opt(this.options.invertMouseY()));
                items.add(new Opt(this.options.mouseWheelSensitivity()));
                items.add(new Opt(this.options.rawMouseInput()));
                items.add(new Opt(this.options.discreteMouseScroll()));
                items.add(new Opt(this.options.allowCursorChanges()));
                items.add(new Section("Управление"));
                items.add(new Opt(this.options.toggleSprint()));
                items.add(new Opt(this.options.toggleCrouch()));
                items.add(new Opt(this.options.toggleAttack()));
                items.add(new Opt(this.options.toggleUse()));
                items.add(new Opt(this.options.attackIndicator()));
                items.add(new Action("Клавиши…", () -> {
                    Fallings.screenActive = false;
                    this.minecraft.setScreenAndShow(new KeyBindsScreen(this, this.options));
                }));
            }
            case 5 -> {
                items.add(new Section("Чат"));
                items.add(new Opt(this.options.chatVisibility()));
                items.add(new Opt(this.options.chatOpacity()));
                items.add(new Opt(this.options.chatScale()));
                items.add(new Opt(this.options.chatWidth()));
                items.add(new Opt(this.options.chatLineSpacing()));
                items.add(new Opt(this.options.chatHeightFocused()));
                items.add(new Opt(this.options.chatDelay()));
                items.add(new Opt(this.options.textBackgroundOpacity()));
                items.add(new Opt(this.options.backgroundForChatOnly()));
                items.add(new Section("Прочее"));
                items.add(new Opt(this.options.chatColors()));
                items.add(new Opt(this.options.chatLinks()));
                items.add(new Opt(this.options.chatLinksPrompt()));
                items.add(new Opt(this.options.autoSuggestions()));
                items.add(new Opt(this.options.onlyShowSecureChat()));
                items.add(new Opt(this.options.saveChatDrafts()));
            }
            default -> {
                items.add(new Section("Доступность"));
                items.add(new Opt(this.options.narrator()));
                items.add(new Opt(this.options.showSubtitles()));
                items.add(new Opt(this.options.highContrast()));
                items.add(new Opt(this.options.highContrastBlockOutline()));
                items.add(new Opt(this.options.notificationDisplayTime()));
                items.add(new Section("Эффекты"));
                items.add(new Opt(this.options.fovEffectScale()));
                items.add(new Opt(this.options.screenEffectScale()));
                items.add(new Opt(this.options.darknessEffectScale()));
                items.add(new Opt(this.options.damageTiltStrength()));
                items.add(new Opt(this.options.glintSpeed()));
                items.add(new Opt(this.options.glintStrength()));
                items.add(new Opt(this.options.hideLightningFlash()));
                items.add(new Opt(this.options.panoramaSpeed()));
            }
        }
        return items;
    }


    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Fallings.drawBackdrop(graphics, this.width, this.height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.openAnim.update();
        this.tabAnim.update();
        float shift = contentShift();
        applyWidgetShift(shift);

        if (this.draggingIndex >= 0) {
            this.currentDragY = mouseY;
            if (!this.isDragging && Math.abs(mouseY - this.dragStartY) > 3.0D) {
                this.isDragging = true;
            }
            if (this.isDragging) {
                float relY = (float) (mouseY - (this.rightTop + shift - (float) this.scrollB));
                int target = (int) (relY / PACK_ROW);
                int maxTarget = Math.max(0, this.selectedPacks.size() - 1);
                if (!this.selectedPacks.isEmpty()) {
                    Pack last = this.selectedPacks.get(this.selectedPacks.size() - 1);
                    if (last.isRequired() || last.isFixedPosition()) {
                        maxTarget = Math.max(0, this.selectedPacks.size() - 2);
                    }
                }
                this.dropTargetIndex = Math.max(0, Math.min(maxTarget, target));
            }
            if (GLFW.glfwGetMouseButton(this.minecraft.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS) {
                finishDrag();
            }
        }

        this.drawCard(graphics, mouseX, mouseY, shift);

        Render2D.pushScissor(this.contentX, this.listTop, this.contentW, this.listH);
        Fallings.rendering = true;
        try {
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        } finally {
            Fallings.rendering = false;
            Render2D.popScissor();
        }

        this.drawChrome(graphics, mouseX, mouseY);
    }

    private float contentShift() {
        float open = 1.0F - this.openAnim.getValue();
        float swap = 1.0F - this.tabAnim.getValue();
        return open * 6.0F + swap * 8.0F;
    }

    private float contentAlpha() {
        float open = this.openAnim.getValue();
        float swap = this.tabAnim.getValue();
        return Math.max(0.0F, Math.min(1.0F, open * (0.35F + 0.65F * swap)));
    }

    private void applyWidgetShift(float shift) {
        int dy = Math.round(shift - (float) this.scrollContent);
        for (WidgetPos pos : this.widgets) {
            int wy = pos.y() + dy;
            pos.widget().setY(wy);
            pos.widget().visible = (wy + pos.widget().getHeight() >= this.listTop - 2 && wy <= this.listTop + this.listH + 2);
        }
    }

    private void drawCard(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float shift) {
        int accent = Theme.getAccentColor();
        float alpha = this.openAnim.getValue();
        float content = contentAlpha();

        Fallings.begin(graphics);
        try {
            Render2D.drawRoundedRect(this.cardX, this.cardY + 3.0F, this.cardW, this.cardH, 6.0F,
                    fade(PanelPalette.CARD_SHADOW, alpha));
            Render2D.drawRoundedRect(this.cardX, this.cardY, this.cardW, this.cardH, 6.0F,
                    fade(PanelPalette.CARD_BG, alpha));

            Fonts.drawString(Fonts.SF_MEDIUM, "Настройки", this.contentX, this.cardY + PAD + 1.0F, 12.0F,
                    fade(PanelPalette.TEXT_MAIN, alpha));

            float tabW = this.contentW / TAB_LABELS.length;
            float tabY = this.cardY + this.tabsY;

            for (int i = 0; i < TAB_LABELS.length; i++) {
                float tx = this.contentX + i * tabW;
                boolean active = i == this.tab;
                boolean hovered = this.isInside(mouseX, mouseY, tx, tabY, tabW, TABS_H);
                float hover = Fallings.hoverProgress(TAB_LABELS[i], hovered);

                if (active) {
                    Render2D.drawRoundedRect(tx + 1.5F, tabY, tabW - 3.0F, TABS_H - 3.0F, 4.0F,
                            fade(ColorUtil.multiplyAlpha(0xFFFFFFFF, 0.05F), alpha));
                } else if (hover > 0.02F) {
                    Render2D.drawRoundedRect(tx + 1.5F, tabY, tabW - 3.0F, TABS_H - 3.0F, 4.0F,
                            fade(ColorUtil.multiplyAlpha(0xFFFFFFFF, 0.03F * hover), alpha));
                }

                int iconColor = active ? ColorUtil.lerp(accent, 0xFFFFFFFF, 0.20F) : PanelPalette.TEXT_MUTED;
                Fonts.drawCenteredIcon(TAB_ICONS[i], tx + tabW / 2.0F, tabY + 4.5F, 8.5F,
                        fade(iconColor, alpha));
                Fonts.drawCenteredString(Fonts.SF_MEDIUM, TAB_LABELS[i], tx + tabW / 2.0F, tabY + 17.0F, 6.8F,
                        fade(active ? PanelPalette.TEXT_MAIN : PanelPalette.TEXT_MUTED, alpha));

                if (active) {
                    Render2D.drawRoundedRect(tx + tabW / 2.0F - 8.0F, tabY + TABS_H - 4.5F, 16.0F, 1.6F, 0.8F,
                            fade(accent, alpha));
                }
            }

            float dividerY = tabY + TABS_H + 3.0F;
            Render2D.drawRect(this.cardX + PAD, dividerY, this.cardW - PAD * 2, 0.5F,
                    fade(Theme.DIVIDER_COLOR, alpha));

            if (this.tab == TAB_LANG) {
                drawLanguages(graphics, mouseX, mouseY, shift, content);
            } else if (this.tab == TAB_PACKS) {
                drawPacks(graphics, mouseX, mouseY, content);
            } else {
                Render2D.pushScissor(this.contentX, this.listTop, this.contentW, this.listH);
                try {
                    float scrollDy = (float) this.scrollContent;
                    for (SectionPos section : this.sections) {
                        float sy = section.y() + shift - scrollDy;
                        if (sy + HEADER_H >= this.listTop && sy <= this.listTop + this.listH) {
                            Fonts.drawString(Fonts.SF_MEDIUM, section.title(), this.contentX, sy + 3.0F, 7.5F,
                                    fade(PanelPalette.SECTION_HEADER, content));
                        }
                    }

                    for (TogglePos toggle : this.toggles) {
                        float ty = toggle.y() + shift - scrollDy;
                        if (ty + toggle.h() < this.listTop || ty > this.listTop + this.listH) continue;

                        boolean hovered = this.isInside(mouseX, mouseY, toggle.x(), ty, toggle.w(), toggle.h());
                        float hover = Fallings.hoverProgress(toggle, hovered);
                        Fallings.drawPill(toggle.x(), ty, toggle.w(), toggle.h(), hover, true);
                        String label = Fonts.SF_MEDIUM.trimToWidth(toggle.label(), toggle.w() - 30.0F, 8.5F);
                        Fonts.drawString(Fonts.SF_MEDIUM, label, toggle.x() + 7.0F, ty + 5.5F, 8.5F,
                                fade(ColorUtil.lerp(PanelPalette.TEXT_MAIN, accent, hover * 0.35F), content));
                        boolean on = toggle.state().getAsBoolean();
                        Fallings.drawCheckbox(toggle.x() + toggle.w() - 7.0F - 10.5F,
                                ty + (toggle.h() - 10.5F) / 2.0F, on, hover);
                    }

                    for (ActionPos action : this.actions) {
                        float ay = action.y() + shift - scrollDy;
                        if (ay + action.h() < this.listTop || ay > this.listTop + this.listH) continue;

                        boolean hovered = this.isInside(mouseX, mouseY, action.x(), ay, action.w(), action.h());
                        float hover = Fallings.hoverProgress(action, hovered);
                        Fallings.drawPill(action.x(), ay, action.w(), action.h(), hover, true);
                        Fonts.drawString(Fonts.SF_MEDIUM, action.label(), action.x() + 7.0F, ay + 5.5F, 8.5F,
                                fade(ColorUtil.lerp(PanelPalette.TEXT_MAIN, accent, hover * 0.4F), content));
                        Fonts.drawCenteredString(Fonts.SF_MEDIUM, "›", action.x() + action.w() - 10.0F,
                                ay + 4.0F, 11.0F, fade(PanelPalette.TEXT_MUTED, content));
                    }
                } finally {
                    Render2D.popScissor();
                }
            }
        } finally {
            Fallings.end();
        }
    }

    private void drawLanguages(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float shift, float alpha) {
        String selected = this.minecraft.getLanguageManager().getSelected();
        float top = this.listTop + shift;
        float bottom = top + this.listH;

        Render2D.pushScissor(this.contentX, this.listTop, this.contentW, this.listH);
        try {
            for (int i = 0; i < this.languages.size(); i++) {
                LangEntry entry = this.languages.get(i);
                float y = top + i * LIST_ROW - (float) this.scrollA;
                if (y + LIST_ROW < top || y > bottom) continue;

                boolean active = entry.code().equals(selected);
                boolean hovered = this.isInside(mouseX, mouseY, this.contentX, y, this.contentW, LIST_ROW - 1.0F);
                float hover = Fallings.hoverProgress(entry.code(), hovered);
                Render2D.drawRoundedRect(this.contentX, y, this.contentW, LIST_ROW - 1.0F, 3.0F,
                        fade(active ? PanelPalette.TRACK_ACTIVE : ColorUtil.multiplyAlpha(PanelPalette.ROW_BG, 0.4F + hover * 0.6F), alpha));

                Fonts.drawString(Fonts.SF_MEDIUM, entry.name(), this.contentX + 7.0F, y + 4.2F, 8.0F,
                        fade(active ? PanelPalette.TEXT_MAIN : PanelPalette.TEXT_MUTED, alpha));
                if (active) {
                    Fonts.drawIcon(IconUse.CHECK_V2, this.contentX + this.contentW - 16.0F, y + 4.0F, 8.5F,
                            fade(Theme.getAccentColor(), alpha));
                }
            }
        } finally {
            Render2D.popScissor();
        }
    }

    private void drawPacks(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float alpha) {
        float shift = contentShift();

        drawSearchBar(mouseX, mouseY, alpha, shift);

        drawPackColumn(mouseX, mouseY, alpha, shift, this.listLeftX, this.listColW, this.leftTop, this.leftH,
                "Доступные", this.availablePacks, this.scrollA, true);
        drawPackColumn(mouseX, mouseY, alpha, shift, this.listRightX, this.listColW, this.rightTop, this.rightH,
                "Выбранные", this.selectedPacks, this.scrollB, false);

        if (this.isDragging && this.draggingIndex >= 0 && this.draggingIndex < this.selectedPacks.size()) {
            Pack pack = this.selectedPacks.get(this.draggingIndex);
            float fx = this.listRightX;
            float fy = (float) this.currentDragY - (PACK_ROW - 2.0F) / 2.0F;
            float fw = this.listColW;
            float fh = PACK_ROW - 2.0F;

            Render2D.drawRoundedRect(fx, fy + 2.5F, fw, fh, 4.0F, fade(0x60000000, alpha));
            Render2D.drawRoundedRect(fx, fy, fw, fh, 4.0F, fade(PanelPalette.CARD_BG, alpha * 0.98F));
            Render2D.drawRoundedOutline(fx, fy, fw, fh, 4.0F, 1.0F, fade(Theme.getAccentColor(), alpha));

            Identifier icon = packIcon(pack);
            if (icon != null) {
                Render2D.drawTexture(icon, fx + 3.0F, fy + 2.5F, 18.0F, 18.0F, 3.0F, fade(0xFFFFFFFF, alpha));
            } else {
                Render2D.drawRoundedRect(fx + 3.0F, fy + 2.5F, 18.0F, 18.0F, 3.0F, fade(0x1FFFFFFF, alpha));
            }

            float textW = fw - 30.0F;
            String name = Fonts.SF_MEDIUM.trimToWidth(pack.getTitle().getString(), textW, 8.0F);
            Fonts.drawString(Fonts.SF_MEDIUM, name, fx + 24.0F, fy + 3.5F, 8.0F, fade(PanelPalette.TEXT_MAIN, alpha));

            String description = Fonts.SF_MEDIUM.trimToWidth(pack.getDescription().getString(), textW, 6.8F);
            Fonts.drawString(Fonts.SF_MEDIUM, description, fx + 24.0F, fy + 13.0F, 6.8F, fade(PanelPalette.TEXT_MUTED, alpha));
        }
    }

    private void drawSearchBar(int mouseX, int mouseY, float alpha, float shift) {
        float y = this.searchY + shift;
        boolean focused = this.packSearch != null && this.packSearch.isFocused();
        boolean hovered = this.isInside(mouseX, mouseY, this.searchX, y, this.searchW, SEARCH_H);

        int bg = fade(PanelPalette.SEARCH_BG, alpha);
        int border = fade(focused ? Theme.getAccentColor() : (hovered ? PanelPalette.SEARCH_BORDER_FOCUSED : PanelPalette.SEARCH_BORDER), alpha);

        Render2D.drawRoundedRect(this.searchX, y, this.searchW, SEARCH_H, 4.0F, bg);
        Render2D.drawRoundedOutline(this.searchX, y, this.searchW, SEARCH_H, 4.0F, 0.8F, border);

        Fonts.drawString(Fonts.SF_MEDIUM, "⌕", this.searchX + 6.0F, y + 4.0F, 9.5F,
                fade(focused ? Theme.getAccentColor() : PanelPalette.SEARCH_ICON, alpha));

        float textX = this.searchX + 19.0F;
        float textW = this.searchW - 36.0F;

        if (this.packQuery.isEmpty()) {
            if (!focused) {
                Fonts.drawString(Fonts.SF_MEDIUM, "Поиск ресурспаков…", textX, y + 4.8F, 7.8F,
                        fade(PanelPalette.TEXT_MUTED, alpha * 0.75F));
            }
        } else {
            String visibleText = Fonts.SF_MEDIUM.trimToWidth(this.packQuery, textW, 8.0F);
            Fonts.drawString(Fonts.SF_MEDIUM, visibleText, textX, y + 4.6F, 8.0F,
                    fade(PanelPalette.TEXT_MAIN, alpha));
        }

        if (focused && (System.currentTimeMillis() / 450L) % 2L == 0L) {
            float cursorX = textX + (this.packQuery.isEmpty() ? 0.0F : Fonts.SF_MEDIUM.getWidth(this.packQuery, 8.0F));
            if (cursorX < this.searchX + this.searchW - 16.0F) {
                Render2D.drawRect(cursorX + 1.0F, y + 4.0F, 1.0F, 10.0F, fade(Theme.getAccentColor(), alpha));
            }
        }

        if (!this.packQuery.isEmpty()) {
            float clearX = this.searchX + this.searchW - 15.0F;
            float clearY = y + 3.5F;
            boolean clearHovered = this.isInside(mouseX, mouseY, clearX - 2.0F, clearY - 1.0F, 14.0F, 14.0F);
            if (clearHovered) {
                Render2D.drawRoundedRect(clearX - 2.0F, clearY - 1.0F, 13.0F, 13.0F, 3.0F,
                        fade(PanelPalette.SEARCH_CLEAR_HOVER, alpha));
            }
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, "×", clearX + 4.5F, clearY + 2.0F, 9.0F,
                    fade(clearHovered ? Theme.getAccentColor() : PanelPalette.TEXT_MUTED, alpha));
        }
    }

    private void drawPackColumn(int mouseX, int mouseY, float alpha, float shift, float x, float w,
                                float top, float h, String title, List<Pack> packs, double scroll, boolean available) {
        Fonts.drawString(Fonts.SF_MEDIUM, title, x, top - 13.0F + shift, 7.5F,
                fade(PanelPalette.SECTION_HEADER, alpha));

        if (packs.isEmpty()) {
            String empty = available ? "Ничего не найдено" : "Пока пусто";
            Fonts.drawString(Fonts.SF_MEDIUM, empty, x + 2.0F, top + 6.0F + shift, 7.8F,
                    fade(PanelPalette.TEXT_MUTED_TRANSPARENT, alpha));
            return;
        }

        Render2D.pushScissor(x - 2.0F, top - 2.0F, w + 4.0F, h + 2.0F);
        try {
            int accent = Theme.getAccentColor();

            for (int i = 0; i < packs.size(); i++) {
                Pack pack = packs.get(i);
                float y = top + i * PACK_ROW - (float) scroll + shift;
                if (y + PACK_ROW < top || y > top + h) continue;

                if (!available && this.isDragging && i == this.draggingIndex) {
                    Render2D.drawRoundedOutline(x, y, w, PACK_ROW - 2.0F, 3.5F, 1.0F,
                            fade(ColorUtil.multiplyAlpha(accent, 0.35F), alpha));
                    continue;
                }

                if (!available && this.isDragging && this.dropTargetIndex == i) {
                    float lineY = (this.dropTargetIndex >= this.draggingIndex) ? y + PACK_ROW - 2.0F : y;
                    Render2D.drawRoundedRect(x + 2.0F, lineY - 1.0F, w - 4.0F, 2.0F, 1.0F, fade(accent, alpha));
                }

                boolean hovered = this.isInside(mouseX, mouseY, x, y, w, PACK_ROW - 2.0F);
                float hover = Fallings.hoverProgress(pack, hovered);

                Render2D.drawRoundedRect(x, y, w, PACK_ROW - 2.0F, 3.5F,
                        fade(ColorUtil.multiplyAlpha(PanelPalette.ROW_BG, 0.35F + hover * 0.65F), alpha));

                Identifier icon = packIcon(pack);
                if (icon != null) {
                    Render2D.drawTexture(icon, x + 3.0F, y + 2.5F, 18.0F, 18.0F, 3.0F, fade(0xFFFFFFFF, alpha));
                } else {
                    Render2D.drawRoundedRect(x + 3.0F, y + 2.5F, 18.0F, 18.0F, 3.0F, fade(0x1FFFFFFF, alpha));
                }

                boolean fixed = pack.isRequired() || pack.isFixedPosition();
                float textW = w - 34.0F;

                String name = Fonts.SF_MEDIUM.trimToWidth(pack.getTitle().getString(), textW, 8.0F);
                Fonts.drawString(Fonts.SF_MEDIUM, name, x + 24.0F, y + 3.5F, 8.0F,
                        fade(fixed && !available ? PanelPalette.TEXT_MUTED_TRANSPARENT : PanelPalette.TEXT_MAIN, alpha));

                String description = Fonts.SF_MEDIUM.trimToWidth(pack.getDescription().getString(), textW, 6.8F);
                Fonts.drawString(Fonts.SF_MEDIUM, description, x + 24.0F, y + 13.0F, 6.8F,
                        fade(PanelPalette.TEXT_MUTED, alpha));

                float btnSize = 15.0F;
                float btnX = x + w - btnSize - 4.0F;
                float btnY = y + (PACK_ROW - 2.0F - btnSize) / 2.0F;
                boolean btnHovered = this.isInside(mouseX, mouseY, btnX, btnY, btnSize, btnSize);

                if (available) {
                    if (hovered) {
                        int badgeBg = btnHovered ? 0x404EFA8A : 0x224EFA8A;
                        Render2D.drawRoundedRect(btnX, btnY, btnSize, btnSize, 3.0F, fade(badgeBg, alpha));
                        Fonts.drawCenteredIcon(IconUse.CHECK_V2, btnX + btnSize / 2.0F, btnY + 3.5F, 8.0F, fade(COLOR_CHECK, alpha));
                    }
                } else {
                    if (fixed) {
                        Fonts.drawCenteredIcon(IconUse.CHECK_V2, btnX + btnSize / 2.0F, btnY + 3.5F, 8.0F,
                                fade(PanelPalette.TEXT_MUTED, alpha * 0.65F));
                    } else if (hovered) {
                        int badgeBg = btnHovered ? 0x45FA4E4E : 0x22FA4E4E;
                        Render2D.drawRoundedRect(btnX, btnY, btnSize, btnSize, 3.0F, fade(badgeBg, alpha));
                        Fonts.drawCenteredIcon(IconUse.CROSS_V2, btnX + btnSize / 1.8f, btnY + 3.5F, 7.5F, fade(COLOR_CROSS, alpha));
                    } else {
                        Fonts.drawCenteredIcon(IconUse.CHECK_V2, btnX + btnSize / 2.0F, btnY + 3.5F, 8.0F, fade(COLOR_CHECK, alpha));
                    }
                }
            }
        } finally {
            Render2D.popScissor();
        }
    }

    private Identifier packIcon(Pack pack) {
        String id = pack.getId();
        Identifier cached = PACK_ICONS.get(id);
        if (cached != null) return cached;
        if (PACK_ICONS_FAILED.contains(id)) return null;

        try (PackResources resources = pack.open()) {
            IoSupplier<InputStream> supplier = resources.getRootResource("pack.png");
            if (supplier == null) {
                PACK_ICONS_FAILED.add(id);
                return null;
            }
            NativeImage image;
            try (InputStream stream = supplier.get()) {
                image = NativeImage.read(stream);
            }
            DynamicTexture texture = new DynamicTexture(() -> "mentality pack icon", image);
            Identifier location = Identifier.fromNamespaceAndPath("mentality",
                    "dynamic/packicon_" + Integer.toHexString(id.hashCode() & 0x7FFFFFFF));
            this.minecraft.getTextureManager().register(location, texture);
            PACK_ICONS.put(id, location);
            return location;
        } catch (Throwable ignored) {
            PACK_ICONS_FAILED.add(id);
            return null;
        }
    }

    private void drawChrome(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int accent = Theme.getAccentColor();
        float alpha = this.openAnim.getValue();

        Fallings.begin(graphics);
        try {
            Fonts.drawString(Fonts.SF_MEDIUM, "Esc — назад", this.contentX, this.doneY + 5.0F, 7.5F,
                    fade(PanelPalette.TEXT_MUTED, alpha));

            float doneHover = Fallings.hoverProgress("done",
                    this.isInside(mouseX, mouseY, this.doneX, this.doneY, 80.0F, 19.0F));
            Render2D.drawRoundedRect(this.doneX, this.doneY, 80.0F, 19.0F, 3.5F,
                    fade(ColorUtil.lerp(PanelPalette.DONE_BTN_BG, ColorUtil.withAlpha(accent, 165), doneHover), alpha));
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, "Готово", this.doneX + 40.0F, this.doneY + 5.0F, 8.0F,
                    fade(PanelPalette.TEXT_MAIN, alpha));
        } finally {
            Fallings.end();
        }
    }


    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.packSearch != null && this.packSearch.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                this.packSearch.setFocused(false);
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                this.packSearch.setFocused(false);
                return true;
            }
        }

        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();

        if (event.button() != 0) return super.mouseClicked(event, doubleClick);

        if (this.isInside(mx, my, this.doneX, this.doneY, 80.0F, 19.0F)) {
            this.onClose();
            return true;
        }

        float tabW = this.contentW / TAB_LABELS.length;
        float tabY = this.cardY + this.tabsY;
        if (my >= tabY && my <= tabY + TABS_H && mx >= this.contentX) {
            int index = (int) ((mx - this.contentX) / tabW);
            if (index >= 0 && index < TAB_LABELS.length) {
                if (this.tab != index) {
                    this.tab = index;
                    this.tabAnim.setValue(0.0F);
                    this.tabAnim.setTarget(1.0F);
                    this.rebuild();
                    this.clampScroll();
                }
                return true;
            }
        }

        float shift = contentShift();

        if (this.tab == TAB_LANG) {
            int index = listIndexAt(mx, my, this.contentX, this.contentW, this.listTop + shift, this.listH,
                    this.scrollA, LIST_ROW, this.languages.size());
            if (index >= 0) {
                selectLanguage(this.languages.get(index).code());
                return true;
            }
        } else if (this.tab == TAB_PACKS) {
            float sy = this.searchY + shift;
            if (!this.packQuery.isEmpty() && isInside(mx, my, this.searchX + this.searchW - 17.0F, sy + 2.0F, 16.0F, 16.0F)) {
                this.packSearch.setValue("");
                return true;
            }
            if (isInside(mx, my, this.searchX, sy, this.searchW, SEARCH_H)) {
                this.packSearch.setFocused(true);
                return true;
            } else if (this.packSearch.isFocused()) {
                this.packSearch.setFocused(false);
            }

            int indexLeft = listIndexAt(mx, my, this.listLeftX, this.listColW, this.leftTop + shift, this.leftH,
                    this.scrollA, PACK_ROW, this.availablePacks.size());
            if (indexLeft >= 0) {
                togglePack(this.availablePacks.get(indexLeft));
                return true;
            }

            int indexRight = listIndexAt(mx, my, this.listRightX, this.listColW, this.rightTop + shift, this.rightH,
                    this.scrollB, PACK_ROW, this.selectedPacks.size());
            if (indexRight >= 0) {
                Pack pack = this.selectedPacks.get(indexRight);
                boolean fixed = pack.isRequired() || pack.isFixedPosition();

                float btnSize = 15.0F;
                float btnX = this.listRightX + this.listColW - btnSize - 4.0F;
                if (!fixed && mx >= btnX - 4.0F) {
                    togglePack(pack);
                    return true;
                }

                if (!fixed) {
                    this.draggingIndex = indexRight;
                    this.dragStartY = my;
                    this.currentDragY = my;
                    this.isDragging = false;
                    this.dropTargetIndex = indexRight;
                    return true;
                }
            }
        } else {
            if (my >= this.listTop && my <= this.listTop + this.listH) {
                float scrollDy = (float) this.scrollContent;
                for (TogglePos toggle : this.toggles) {
                    float ty = toggle.y() + shift - scrollDy;
                    if (this.isInside(mx, my, toggle.x(), ty, toggle.w(), toggle.h())) {
                        toggle.toggle().run();
                        return true;
                    }
                }

                for (ActionPos action : this.actions) {
                    float ay = action.y() + shift - scrollDy;
                    if (this.isInside(mx, my, action.x(), ay, action.w(), action.h())) {
                        action.run().run();
                        return true;
                    }
                }
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && (this.isDragging || this.draggingIndex >= 0)) {
            finishDrag();
            return true;
        }
        return super.mouseReleased(event);
    }


    private void finishDrag() {
        if (this.isDragging && this.draggingIndex >= 0 && this.dropTargetIndex >= 0
                && this.dropTargetIndex != this.draggingIndex
                && this.draggingIndex < this.selectedPacks.size()
                && this.dropTargetIndex < this.selectedPacks.size()) {

            Pack pack = this.selectedPacks.remove(this.draggingIndex);
            this.selectedPacks.add(this.dropTargetIndex, pack);
            applyPackOrder();
        }
        this.draggingIndex = -1;
        this.isDragging = false;
        this.dropTargetIndex = -1;
    }

    private void applyPackOrder() {
        PackRepository repository = this.minecraft.getResourcePackRepository();
        List<String> newSelectedIds = new ArrayList<>();

        for (String id : repository.getSelectedIds()) {
            Pack p = repository.getPack(id);
            if (p != null && !isDisplayable(p)) {
                newSelectedIds.add(id);
            }
        }

        List<Pack> reversedGui = new ArrayList<>(this.selectedPacks);
        java.util.Collections.reverse(reversedGui);
        for (Pack p : reversedGui) {
            if (!newSelectedIds.contains(p.getId())) {
                newSelectedIds.add(p.getId());
            }
        }

        repository.setSelected(newSelectedIds);
        try {
            this.minecraft.options.updateResourcePacks(repository);
        } catch (Throwable ignored) {
        }

        PACK_ICONS.clear();
        PACK_ICONS_FAILED.clear();
        refreshPackLists();
        clampScroll();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        float shift = contentShift();
        if (this.tab == TAB_PACKS) {
            if (isInside(mouseX, mouseY, this.listLeftX, this.leftTop + shift, this.listColW, this.leftH)) {
                this.scrollA -= scrollY * PACK_ROW * 1.5D;
                this.scrollA = clamp(this.scrollA, this.availablePacks.size(), PACK_ROW, this.leftH);
                return true;
            }
            if (isInside(mouseX, mouseY, this.listRightX, this.rightTop + shift, this.listColW, this.rightH)) {
                this.scrollB -= scrollY * PACK_ROW * 1.5D;
                this.scrollB = clamp(this.scrollB, this.selectedPacks.size(), PACK_ROW, this.rightH);
                return true;
            }
            return true;
        } else if (this.tab == TAB_LANG) {
            if (isInside(mouseX, mouseY, this.contentX, this.listTop + shift, this.contentW, this.listH)) {
                this.scrollA -= scrollY * LIST_ROW * 1.5D;
                this.scrollA = clamp(this.scrollA, this.languages.size(), LIST_ROW, this.listH);
                return true;
            }
            return true;
        } else {
            if (this.maxScrollContent > 0 && isInside(mouseX, mouseY, this.cardX, this.contentY, this.cardW, this.listH)) {
                this.scrollContent -= scrollY * ROW_H * 1.4D;
                this.scrollContent = Math.max(0.0D, Math.min(this.maxScrollContent, this.scrollContent));
                return true;
            }
            if (isInside(mouseX, mouseY, this.cardX, this.cardY, this.cardW, this.cardH)) {
                return true;
            }
        }
        return false;
    }

    private static double clamp(double value, int count, float rowH, float height) {
        double max = Math.max(0.0D, count * rowH - height);
        return Math.max(0.0D, Math.min(max, value));
    }

    private int listIndexAt(double mx, double my, float x, float w, float top, float h,
                            double scroll, float rowH, int count) {
        if (mx < x || mx > x + w) return -1;
        if (my < top || my > top + h) return -1;
        int index = (int) ((my - top + scroll) / rowH);
        if (index < 0 || index >= count) return -1;
        return index;
    }

    private void clampScroll() {
        if (this.tab == TAB_LANG) {
            this.scrollA = clamp(this.scrollA, this.languages.size(), LIST_ROW, this.listH);
        } else if (this.tab == TAB_PACKS) {
            this.scrollA = clamp(this.scrollA, this.availablePacks.size(), PACK_ROW, this.leftH);
            this.scrollB = clamp(this.scrollB, this.selectedPacks.size(), PACK_ROW, this.rightH);
        }
    }

    private void selectLanguage(String code) {
        PACK_ICONS.clear();
        PACK_ICONS_FAILED.clear();
        this.minecraft.getLanguageManager().setSelected(code);
        this.options.languageCode = code;
        this.options.save();
        this.minecraft.reloadResourcePacks();
    }

    private void togglePack(Pack pack) {
        if (pack.isRequired() || pack.isFixedPosition()) return;
        PackRepository repository = this.minecraft.getResourcePackRepository();
        boolean selected = repository.getSelectedIds().contains(pack.getId());
        boolean changed = selected ? repository.removePack(pack.getId()) : repository.addPack(pack.getId());
        if (!changed) return;
        try {
            this.minecraft.options.updateResourcePacks(repository);
        } catch (Throwable ignored) {
        }
        PACK_ICONS.clear();
        PACK_ICONS_FAILED.clear();
        refreshPackLists();
        clampScroll();
    }

    @Override
    public void onClose() {
        Fallings.screenActive = false;
        this.minecraft.setScreenAndShow(this.parent);
    }

    private boolean isInside(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static int fade(int color, float alpha) {
        return ColorUtil.multiplyAlpha(color, Math.max(0.0F, Math.min(1.0F, alpha)));
    }
}