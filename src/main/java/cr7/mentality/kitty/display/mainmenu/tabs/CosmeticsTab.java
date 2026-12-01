package cr7.mentality.kitty.display.mainmenu.tabs;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.IsometricPlayerRenderer;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.Render2DUtil;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.auxiliary.render.renders.font.IconUse;
import cr7.mentality.auxiliary.render.renders.menuhelper.CosmeticPreviewRenderState;
import cr7.mentality.auxiliary.render.renders.menuhelper.IsometricPlayerRenderState;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.kitty.display.mainmenu.PanelLapState;
import cr7.mentality.kitty.display.mainmenu.popup.CosmeticAddModal;
import cr7.mentality.kitty.module.impl.render.CustomKnife;
import cr7.mentality.kitty.module.impl.render.cosmetic.CapeCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.ImageFiles;
import cr7.mentality.kitty.module.impl.render.cosmetic.PlayerModelCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.SkinCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.WearableModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class CosmeticsTab extends PanelTab {
    public static CosmeticsTab INSTANCE;

    private static final String[] SECTIONS = {"Скин", "Модель", "Плащи", "Крылья", "Рюкзаки", "Шляпы", "Питомцы", "Ножи"};
    private static final int SECTION_SKIN = 0;
    private static final int SECTION_MODEL = 1;
    private static final int SECTION_CAPE = 2;
    private static final int SECTION_WINGS = 3;
    private static final int SECTION_BACKPACKS = 4;
    private static final int SECTION_KNIVES = SECTIONS.length - 1;

    private static final String[] MODEL_MODES = {PlayerModelCosmetic.NORMAL, PlayerModelCosmetic.SMALL};
    private static final String[] MODEL_VARIANTS = {PlayerModelCosmetic.VARIANT_NEW, PlayerModelCosmetic.VARIANT_OLD};
    private static final String[] CAPE_MODES = {"Нет", "Fbg", "Bk", "Свой"};

    private static final float CHIP_H = 14.0F;
    private static final float BIND_H = 15.0F;
    private static final float GAP = 3.0F;
    private static final int COLUMNS = 3;
    private static final int SKIN_INPUT_LIMIT = 200;

    private int section = 0;
    private String skinInput = "";
    private boolean skinEditing = false;
    private boolean skinSelectAll = false;
    private long lastRenderNanos;
    private float sectionAnim = 1.0F;

    public CosmeticsTab() {
        super(PanelLapState.Tab.COSMETICS, "Cosmetics", IconUse.PLAYER);
        INSTANCE = this;
    }

    @Override
    public void open(PanelLapState state) {
        state.openCosmeticsTab();
    }

    private WearableModule moduleFor(int index) {
        return switch (index) {
            case 3 -> WearableModule.WINGS;
            case 4 -> WearableModule.BACKPACKS;
            case 5 -> WearableModule.HEADWEAR;
            case 6 -> WearableModule.PETS;
            default -> null;
        };
    }

    private record Entry(String name, WearableModule.Item item) { }

    private List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        if (section == SECTION_KNIVES) {
            CustomKnife knife = CustomKnife.INSTANCE;
            if (knife != null) {
                for (String name : knife.names()) {
                    out.add(new Entry(name, null));
                }
            }
        } else {
            WearableModule module = moduleFor(section);
            if (module != null) {
                for (WearableModule.Item it : module.items()) {
                    out.add(new Entry(it.name(), it));
                }
            }
        }
        return out;
    }

    private static CapeCosmetic.CapeMode capeMode() {
        CapeCosmetic cape = CapeCosmetic.INSTANCE;
        return cape == null ? CapeCosmetic.CapeMode.DEFAULT : cape.mode();
    }

    private static void setCapeMode(CapeCosmetic.CapeMode mode) {
        CapeCosmetic cape = CapeCosmetic.INSTANCE;
        if (cape != null) {
            cape.setMode(mode);
        }
    }

    private static String capeLabel() {
        return switch (capeMode()) {
            case FBG -> "Fbg";
            case BK -> "Bk";
            case CUSTOM -> {
                CapeCosmetic cape = CapeCosmetic.INSTANCE;
                String label = cape == null ? "" : ImageFiles.label(cape.selectedPath());
                yield label.isEmpty() ? "Свой" : label;
            }
            default -> "Нет";
        };
    }

    private String selected() {
        if (section == SECTION_SKIN) {
            SkinCosmetic skin = SkinCosmetic.INSTANCE;
            return skin == null ? "Обычный" : skin.displayName();
        }
        if (section == SECTION_CAPE) {
            return capeLabel();
        }
        if (section == SECTION_MODEL) {
            PlayerModelCosmetic model = PlayerModelCosmetic.INSTANCE;
            return model == null || model.size == null ? PlayerModelCosmetic.NORMAL : model.size.getValue();
        }
        if (section == SECTION_KNIVES) {
            CustomKnife knife = CustomKnife.INSTANCE;
            return knife != null && knife.isEnabled() ? knife.knife.getValue() : null;
        }
        WearableModule module = moduleFor(section);
        return module != null && module.isEnabled() ? module.design.getValue() : null;
    }

    private void apply(String choice) {
        if (section == SECTION_MODEL) {
            PlayerModelCosmetic model = PlayerModelCosmetic.INSTANCE;
            if (model != null && choice != null && model.size != null) {
                model.setEnabled(true);
                model.size.setValue(choice);
            }
            return;
        }
        if (section == SECTION_KNIVES) {
            CustomKnife knife = CustomKnife.INSTANCE;
            if (knife == null) return;
            if (choice == null) {
                knife.setEnabled(false);
            } else {
                knife.setEnabled(true);
                knife.knife.setValue(choice);
            }
            return;
        }

        WearableModule module = moduleFor(section);
        if (module == null) return;
        if (choice == null) {
            module.setEnabled(false);
        } else {
            module.setEnabled(true);
            module.design.setValue(choice);
        }
    }

    private static float extraTop(int section) {
        return section == SECTION_KNIVES ? BIND_H + 4.0F : 0.0F;
    }

    private static float modelCardHeight(float width) {
        return Math.max(34.0F, Math.min(52.0F, cellHeight(width)));
    }

    private static float previewHeight(int section, float height) {
        float free = height - CHIP_H - 12.0F - extraTop(section);
        return Math.max(60.0F, Math.min(112.0F, free * 0.40F));
    }

    private static float previewTop(float y, int section) {
        return y + CHIP_H + 4.0F + extraTop(section);
    }

    private static float gridTop(float y, float height, int section) {
        return previewTop(y, section) + previewHeight(section, height) + 4.0F;
    }

    private static float gridHeight(float y, float height, int section) {
        return Math.max(24.0F, y + height - gridTop(y, height, section));
    }

    private static float cellWidth(float width) {
        return (width - GAP * (COLUMNS - 1)) / COLUMNS;
    }

    private static float cellHeight(float width) {
        return Math.max(40.0F, Math.min(68.0F, cellWidth(width) * 0.66F));
    }

    private static boolean inside(int mouseX, int mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    @Override
    public void render(PanelLapState state, float startX, float startY, float totalWidth, float totalHeight,
                       int mouseX, int mouseY, float alpha) {
        if (alpha <= 0.01F) return;
        INSTANCE = this;
        lastRenderNanos = System.nanoTime();
        sectionAnim += (1.0F - sectionAnim) * 0.22F;
        if (sectionAnim > 0.999F) sectionAnim = 1.0F;
        float contentAlpha = alpha * (0.35F + 0.65F * sectionAnim);
        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();

        float chipW = (totalWidth - GAP * (SECTIONS.length - 1)) / SECTIONS.length;
        for (int i = 0; i < SECTIONS.length; i++) {
            float cx = startX + i * (chipW + GAP);
            boolean active = section == i;
            boolean hovered = inside(mouseX, mouseY, cx, startY, chipW, CHIP_H);
            int bg = active ? Theme.getAccentWithAlpha(70) : (hovered ? 0xFF1B1D28 : 0xFF14161F);
            Render2D.drawRoundedRect(cx, startY, chipW, CHIP_H, 3.0F, ColorUtil.multiplyAlpha(bg, alpha));
            String label = Fonts.SF_MEDIUM.trimToWidth(SECTIONS[i], chipW - 6.0F, 7.5F);
            Fonts.drawString(Fonts.SF_MEDIUM, label,
                    cx + (chipW - Fonts.SF_MEDIUM.getWidth(label, 7.5F)) / 2.0F, startY + 3.5F, 7.5F,
                    ColorUtil.multiplyAlpha(active ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
        }

        if (section == SECTION_KNIVES) {
            drawInspectBind(startX, startY + CHIP_H + 4.0F, totalWidth, mouseX, mouseY, alpha);
        }

        float previewY = previewTop(startY, section);
        float previewH = previewHeight(section, totalHeight);

        Render2D.drawRoundedRect(startX, previewY, totalWidth, previewH, 5.0F,
                ColorUtil.multiplyAlpha(0xF00A0B10, contentAlpha));
        Render2DUtil.flush();

        if (extractor != null && contentAlpha > 0.35F && mc.player != null) {
            float viewScale = Math.max(30, Math.min(52, Math.round(previewH * 0.58F)));
            PlayerModelCosmetic modelCosmetic = PlayerModelCosmetic.INSTANCE;
            if (section == SECTION_MODEL && modelCosmetic != null && modelCosmetic.isSmall()) {
                viewScale = Math.max(20.0F, viewScale * modelCosmetic.scale());
            }

            int viewLeft = Math.round(startX) + 3;
            int viewTop = Math.round(previewY) + 2;
            int viewRight = Math.round(startX + totalWidth) - 3;
            int viewBottom = Math.round(previewY + previewH) - 2
                    - Math.max(6, Math.round(previewH * 0.16F));
            int viewSize = Math.max(16, Math.min(52, Math.round(viewScale)));

            if (section == SECTION_CAPE || section == SECTION_WINGS || section == SECTION_BACKPACKS) {
                drawPlayerPreview(extractor, mc.player, viewLeft, viewTop, viewRight, viewBottom, viewSize);
            } else {
                float savedYaw = mc.player.getYRot();
                float savedPitch = mc.player.getXRot();
                float savedYawO = mc.player.yRotO;
                float savedPitchO = mc.player.xRotO;
                try {
                    InventoryScreen.extractEntityInInventoryFollowsMouse(
                            extractor,
                            viewLeft, viewTop, viewRight, viewBottom,
                            viewSize, 0.0F,
                            mouseX, mouseY, mc.player);
                } finally {
                    mc.player.setYRot(savedYaw);
                    mc.player.setXRot(savedPitch);
                    mc.player.yRotO = savedYawO;
                    mc.player.xRotO = savedPitchO;
                }
            }
        }

        String chosen = selected();
        if (section != SECTION_KNIVES && section != SECTION_MODEL
                && section != SECTION_SKIN && section != SECTION_CAPE) {
            WearableModule module = moduleFor(section);
            WearableModule.Item worn = module != null && module.isEnabled() ? module.current() : null;
            chosen = worn == null ? null : worn.name();
        }

        String caption = chosen == null ? "Ничего" : chosen;
        caption = Fonts.SF_MEDIUM.trimToWidth(caption, totalWidth - 14.0F, 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, caption, startX + 6.0F, previewY + previewH - 12.0F, 8.0F,
                ColorUtil.multiplyAlpha(chosen == null ? Theme.TEXT_MUTED : Theme.getAccentColor(), contentAlpha));

        if (section == SECTION_SKIN) {
            renderSkinSection(startX, startY, totalWidth, totalHeight, mouseX, mouseY, contentAlpha);
            return;
        }
        if (section == SECTION_MODEL) {
            renderModelSection(startY, totalHeight, startX, totalWidth, mouseX, mouseY, contentAlpha);
            return;
        }
        if (section == SECTION_CAPE) {
            renderCapeSection(startX, startY, totalWidth, totalHeight, mouseX, mouseY, contentAlpha);
            return;
        }

        List<Entry> entries = entries();
        float scroll = state.getScrollOffset();
        float gridY = gridTop(startY, totalHeight, section);
        float gridH = gridHeight(startY, totalHeight, section);
        float colW = cellWidth(totalWidth);
        float rowH = cellHeight(totalWidth);

        int total = entries.size() + 1;
        int rows = (total + COLUMNS - 1) / COLUMNS;
        float maxScroll = Math.max(0.0F, rows * (rowH + GAP) - GAP - gridH);
        state.setMaxScroll(maxScroll);
        float barW = maxScroll > 0.0F ? 3.0F : 0.0F;

        Render2D.pushScissor(startX, gridY, totalWidth - barW, gridH);
        for (int i = 0; i < total; i++) {
            int row = i / COLUMNS;
            int col = i % COLUMNS;
            float cx = startX + col * (colW + GAP);
            float cy = gridY + row * (rowH + GAP) - scroll;
            if (cy + rowH < gridY || cy > gridY + gridH) continue;

            Entry entry = i == 0 ? null : entries.get(i - 1);
            boolean active = i == 0 ? chosen == null : entry.name().equals(chosen);
            boolean hovered = inside(mouseX, mouseY, cx, cy, colW, rowH)
                    && mouseY >= gridY && mouseY <= gridY + gridH;

            Render2D.drawRoundedRect(cx, cy, colW, rowH, 3.0F,
                    ColorUtil.multiplyAlpha(active ? Theme.getAccentWithAlpha(80) : (hovered ? 0xFF1A1C26 : 0xFF11131A), alpha));

            if (entry == null) {
                String none = Fonts.SF_MEDIUM.trimToWidth("Ничего", colW - 8.0F, 7.5F);
                Fonts.drawString(Fonts.SF_MEDIUM, none,
                        cx + (colW - Fonts.SF_MEDIUM.getWidth(none, 7.5F)) / 2.0F, cy + rowH / 2.0F - 4.0F, 7.5F,
                        ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
            } else if (entry.item() != null) {
                drawModel(extractor, entry.item(), cx, cy, colW, rowH, alpha);
                if (WearableModule.preview(entry.item()) == null) {
                    Identifier icon = WearableModule.icon(entry.item());
                    if (icon != null) {
                        float size = Math.min(colW, rowH) - 8.0F;
                        Render2D.drawTexture(icon, cx + (colW - size) / 2.0F, cy + (rowH - size) / 2.0F, size, size,
                                ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));
                    }
                }
            } else {
                CustomKnife knife = CustomKnife.INSTANCE;
                Identifier icon = knife == null ? null : knife.icon(entry.name());
                if (icon != null) {
                    float size = Math.min(colW, rowH) - 10.0F;
                    Render2D.drawTexture(icon, cx + (colW - size) / 2.0F, cy + (rowH - size) / 2.0F, size, size,
                            ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));
                }
            }
        }
        Render2D.popScissor();

        if (maxScroll > 0.0F) {
            float trackX = startX + totalWidth - 2.0F;
            float thumbH = Math.max(14.0F, gridH * (gridH / (gridH + maxScroll)));
            float thumbY = gridY + (gridH - thumbH) * (Math.min(scroll, maxScroll) / maxScroll);
            Render2D.drawRoundedRect(trackX, gridY, 2.0F, gridH, 1.0F, ColorUtil.multiplyAlpha(0x18FFFFFF, alpha));
            Render2D.drawRoundedRect(trackX, thumbY, 2.0F, thumbH, 1.0F,
                    ColorUtil.multiplyAlpha(Theme.getAccentWithAlpha(180), alpha));
        }
    }

    private void renderModelSection(float startY, float totalHeight, float startX, float totalWidth,
                                    int mouseX, int mouseY, float alpha) {
        PlayerModelCosmetic model = PlayerModelCosmetic.INSTANCE;
        String current = model == null || model.size == null ? PlayerModelCosmetic.NORMAL : model.size.getValue();

        float top = gridTop(startY, totalHeight, SECTION_MODEL);
        float cardH = modelCardHeight(totalWidth);
        float cardW = (totalWidth - GAP) / 2.0F;

        for (int i = 0; i < MODEL_MODES.length; i++) {
            float cx = startX + i * (cardW + GAP);
            boolean active = MODEL_MODES[i].equalsIgnoreCase(current);
            boolean hovered = inside(mouseX, mouseY, cx, top, cardW, cardH);
            drawChoice(cx, top, cardW, cardH, MODEL_MODES[i], active, hovered, alpha);
        }

        if (model != null && model.isSmall()) {
            float variantY = top + cardH + 4.0F;
            float variantH = 20.0F;
            String variant = model.variant == null ? PlayerModelCosmetic.VARIANT_NEW : model.variant.getValue();
            for (int i = 0; i < MODEL_VARIANTS.length; i++) {
                float cx = startX + i * (cardW + GAP);
                boolean active = MODEL_VARIANTS[i].equalsIgnoreCase(variant);
                boolean hovered = inside(mouseX, mouseY, cx, variantY, cardW, variantH);
                drawChoice(cx, variantY, cardW, variantH, MODEL_VARIANTS[i], active, hovered, alpha);
            }


        } else {
        }
    }

    private void drawChoice(float x, float y, float w, float h, String label, boolean active, boolean hovered, float alpha) {
        Render2D.drawRoundedRect(x, y, w, h, 3.0F,
                ColorUtil.multiplyAlpha(active ? Theme.getAccentWithAlpha(80) : (hovered ? 0xFF1A1C26 : 0xFF11131A), alpha));
        String text = Fonts.SF_MEDIUM.trimToWidth(label, w - 8.0F, 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, text,
                x + (w - Fonts.SF_MEDIUM.getWidth(text, 8.0F)) / 2.0F, y + h / 2.0F - 4.0F, 8.0F,
                ColorUtil.multiplyAlpha(active ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
    }

    private void renderSkinSection(float startX, float startY, float totalWidth, float totalHeight, int mouseX, int mouseY, float alpha) {
        float top = gridTop(startY, totalHeight, SECTION_SKIN);
        float fieldH = 17.0F;
        float plusW = 20.0F;
        float fieldW = totalWidth - plusW - GAP;
        SkinCosmetic skin = SkinCosmetic.INSTANCE;

        boolean hoverField = inside(mouseX, mouseY, startX, top, fieldW, fieldH);
        Render2D.drawRoundedRect(startX, top, fieldW, fieldH, 3.0F,
                ColorUtil.multiplyAlpha(skinEditing ? 0xFF1B1F30 : (hoverField ? 0xFF191C28 : 0xFF14161F), alpha));

        String display = skinEditing ? skinInput : (skin == null ? "" : skin.displayName());
        boolean empty = display == null || display.isEmpty();
        if (empty) display = "Ник или ссылка";
        if (skinEditing && !skinSelectAll && (System.currentTimeMillis() / 450) % 2 == 0) {
            display = display + "|";
        }
        String shown = Fonts.SF_MEDIUM.trimToWidth(display, fieldW - 10.0F, 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, shown, startX + 5.0F, top + 4.5F, 8.0F,
                ColorUtil.multiplyAlpha(empty && !skinEditing ? Theme.TEXT_MUTED : Theme.TEXT_MAIN, alpha));

        float plusX = startX + fieldW + GAP;
        boolean hoverPlus = inside(mouseX, mouseY, plusX, top, plusW, fieldH);
        Render2D.drawRoundedRect(plusX, top, plusW, fieldH, 3.0F,
                ColorUtil.multiplyAlpha(hoverPlus ? Theme.getAccentColor() : 0xFF1A1C26, alpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, "+", plusX + plusW / 2.0F, top + 3.5F, 11.0F,
                ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));

        float btnY = top + fieldH + 5.0F;
        float btnH = 17.0F;
        float btnW = (totalWidth - GAP * 2.0F) / 3.0F;
        drawButton(startX, btnY, btnW, btnH, "Применить", true,
                inside(mouseX, mouseY, startX, btnY, btnW, btnH), alpha);
        drawButton(startX + btnW + GAP, btnY, btnW, btnH, "Сохранить", false,
                inside(mouseX, mouseY, startX + btnW + GAP, btnY, btnW, btnH), alpha);
        drawButton(startX + (btnW + GAP) * 2.0F, btnY, btnW, btnH, "Отмена", false,
                inside(mouseX, mouseY, startX + (btnW + GAP) * 2.0F, btnY, btnW, btnH), alpha);

        float presetY = btnY + btnH + 8.0F;
        Fonts.drawString(Fonts.SF_MEDIUM, "Пресеты", startX, presetY, 7.5F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));

        List<String> presets = skin == null ? List.of() : skin.presetEntries();
        int count = Math.min(4, presets.size());
        if (count == 0) {
            Fonts.drawString(Fonts.SF_MEDIUM, "Нажми «Сохранить» — скин появится здесь", startX, presetY + 10.0F, 7.0F,
                    ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha * 0.7F));
        } else {
            float presetW = (totalWidth - GAP * (count - 1)) / count;
            float presetH = skinPresetHeight(startY, totalHeight, btnY, btnH);
            float presetTop = presetY + 10.0F;
            for (int i = 0; i < count; i++) {
                String entry = presets.get(presets.size() - 1 - i);
                float cx = startX + i * (presetW + GAP);
                boolean active = skin.isPresetSelected(entry);
                boolean hovered = inside(mouseX, mouseY, cx, presetTop, presetW, presetH);
                Render2D.drawRoundedRect(cx, presetTop, presetW, presetH, 3.0F,
                        ColorUtil.multiplyAlpha(active ? Theme.getAccentWithAlpha(70)
                                : (hovered ? 0xFF1E2130 : 0xFF14161F), alpha));

                float modelScale = Math.max(0.4F,
                        Math.min((presetH - 18.0F) / 32.0F, (presetW - 10.0F) / 20.0F));
                float modelCx = cx + presetW / 2.0F;
                float modelCy = presetTop + presetH * 0.44F;
                if (entry.startsWith("nick:")) {
                    IsometricPlayerRenderer.draw(entry.substring(5), modelCx, modelCy, modelScale, 0.0F, alpha);
                } else {
                    Identifier texture = skin.presetTexture(entry);
                    if (texture != null) {
                        IsometricPlayerRenderer.draw(texture, false, null, "skin:" + texture,
                                modelCx, modelCy, modelScale, 0.0F, alpha);
                    }
                }

                String label = Fonts.SF_MEDIUM.trimToWidth(SkinCosmetic.presetName(entry), presetW - 6.0F, 7.0F);
                Fonts.drawCenteredString(Fonts.SF_MEDIUM, label, modelCx,
                        presetTop + presetH - 9.5F, 7.0F,
                        ColorUtil.multiplyAlpha(active ? ColorUtil.WHITE : Theme.TEXT_MAIN, alpha));
            }
        }

    }

    private void drawButton(float x, float y, float w, float h, String label, boolean accent, boolean hovered, float alpha) {
        int bg = accent ? Theme.getAccentWithAlpha(hovered ? 120 : 80) : (hovered ? 0xFF1E2130 : 0xFF15171F);
        Render2D.drawRoundedRect(x, y, w, h, 3.0F, ColorUtil.multiplyAlpha(bg, alpha));
        String text = Fonts.SF_MEDIUM.trimToWidth(label, w - 6.0F, 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, text,
                x + (w - Fonts.SF_MEDIUM.getWidth(text, 8.0F)) / 2.0F, y + h / 2.0F - 4.0F, 8.0F,
                ColorUtil.multiplyAlpha(accent ? ColorUtil.WHITE : Theme.TEXT_MAIN, alpha));
    }

    private void renderCapeSection(float startX, float startY, float totalWidth, float totalHeight,
                                   int mouseX, int mouseY, float alpha) {
        float top = gridTop(startY, totalHeight, SECTION_CAPE);
        float chipH = 17.0F;
        float chipW = (totalWidth - GAP * 3.0F) / CAPE_MODES.length;
        CapeCosmetic.CapeMode mode = capeMode();

        for (int i = 0; i < CAPE_MODES.length; i++) {
            float cx = startX + i * (chipW + GAP);
            boolean active = switch (i) {
                case 1 -> mode == CapeCosmetic.CapeMode.FBG;
                case 2 -> mode == CapeCosmetic.CapeMode.BK;
                case 3 -> mode == CapeCosmetic.CapeMode.CUSTOM;
                default -> mode == CapeCosmetic.CapeMode.DEFAULT;
            };
            boolean hovered = inside(mouseX, mouseY, cx, top, chipW, chipH);
            drawChoice(cx, top, chipW, chipH, CAPE_MODES[i], active, hovered, alpha);
        }

        float labelY = top + chipH + 6.0F;
        boolean hoverHeader = inside(mouseX, mouseY, startX, labelY - 3.0F, totalWidth, 15.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, "Свои плащи", startX, labelY, 7.5F,
                ColorUtil.multiplyAlpha(hoverHeader ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));

        float addW = 22.0F;
        float addH = 14.0F;
        float addX = startX + totalWidth - addW;
        boolean hoverAdd = inside(mouseX, mouseY, addX, labelY - 3.0F, addW, addH);
        Render2D.drawRoundedRect(addX, labelY - 3.0F, addW, addH, 2.5F,
                ColorUtil.multiplyAlpha(hoverAdd ? Theme.getAccentColor() : 0xFF1A1C26, alpha *0.4f));
        Fonts.drawIcon(IconUse.ADD, addX + addW / 2.6f, labelY + 0.5F, 6.5f,
                ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));

        CapeCosmetic cape = CapeCosmetic.INSTANCE;
        List<String> paths = cape == null ? List.of() : cape.paths();
        if (paths.isEmpty()) {
            Fonts.drawString(Fonts.SF_MEDIUM, "Нажми + и выбери картинку", startX, labelY + 15.0F, 7.5F,
                    ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha * 0.75F));
            return;
        }

        String selected = cape.selectedPath();
        float entryW = (totalWidth - GAP) / 2.0F;
        float entryH = 28.0F;
        float listTop = labelY + 12.0F;
        int limit = capeEntryLimit(startY, totalHeight, listTop, paths.size());
        for (int i = 0; i < limit; i++) {
            int row = i / 2;
            int col = i % 2;
            float ex = startX + col * (entryW + GAP);
            float ey = listTop + row * (entryH + GAP);
            String path = paths.get(i);
            boolean active = mode == CapeCosmetic.CapeMode.CUSTOM && path.equals(selected);
            boolean hovered = inside(mouseX, mouseY, ex, ey, entryW, entryH);
            Render2D.drawRoundedRect(ex, ey, entryW, entryH, 3.0F,
                    ColorUtil.multiplyAlpha(active ? Theme.getAccentWithAlpha(80) : (hovered ? 0xFF1A1C26 : 0xFF11131A), alpha));

            Identifier texture = cape.textureFor(path);
            if (texture != null) {
                float ih = entryH - 6.0F;
                float iw = ih * 2.0F;
                if (iw > entryW - 6.0F) {
                    iw = entryW - 6.0F;
                    ih = iw / 2.0F;
                }
                Render2D.drawTexture(texture, ex + (entryW - iw) / 2.0F, ey + (entryH - ih) / 2.0F, iw, ih,
                        ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));
            } else {
                String label = Fonts.SF_MEDIUM.trimToWidth(ImageFiles.label(path), entryW - 8.0F, 7.5F);
                Fonts.drawCenteredString(Fonts.SF_MEDIUM, label, ex + entryW / 2.0F, ey + entryH / 2.0F - 4.0F,
                        7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
            }
        }
    }

    private static int capeEntryLimit(float startY, float totalHeight, float listTop, int size) {
        float entryH = 28.0F;
        int rows = Math.max(1, (int) ((startY + totalHeight - listTop) / (entryH + GAP)));
        return Math.min(size, rows * 2);
    }

    private static void drawInspectBind(float x, float y, float width, int mouseX, int mouseY, float alpha) {
        CustomKnife knife = CustomKnife.INSTANCE;
        boolean binding = knife != null && knife.isBindingInspect();
        boolean hovered = inside(mouseX, mouseY, x, y, width, BIND_H);
        int bg = binding ? Theme.getAccentWithAlpha(70) : (hovered ? 0xFF1B1D28 : 0xFF14161F);
        Render2D.drawRoundedRect(x, y, width, BIND_H, 3.0F, ColorUtil.multiplyAlpha(bg, alpha));

        String label = Fonts.SF_MEDIUM.trimToWidth("Бинд осмотра", width - 66.0F, 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, label, x + 6.0F, y + 3.5F, 8.0F,
                ColorUtil.multiplyAlpha(hovered || binding ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));

        String key = knife == null ? "NONE" : (binding ? "..." : knife.inspectKey.getDisplayValue());
        float keyW = Fonts.SF_MEDIUM.getWidth(key, 7.5F) + 10.0F;
        float keyX = x + width - keyW - 4.0F;
        Render2D.drawRoundedRect(keyX, y + 2.5F, keyW, BIND_H - 5.0F, 2.0F,
                ColorUtil.multiplyAlpha(binding ? Theme.getAccentColor() : 0x50202230, alpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, key, keyX + keyW / 2.0F, y + 5.0F, 7.5F,
                ColorUtil.multiplyAlpha(binding ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
    }

    private static void drawModel(GuiGraphicsExtractor extractor, WearableModule.Item item,
                                  float x, float y, float w, float h, float alpha) {
        if (extractor == null) return;
        WearableModule.Preview preview = WearableModule.preview(item);
        if (preview == null || preview.count() <= 0) return;

        int quads = preview.count();
        float[] src = preview.quads();
        float yaw = -0.62F;
        float pitch = 0.20F;
        float cy = (float) Math.cos(yaw);
        float sy = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch);
        float sp = (float) Math.sin(pitch);

        float[] px = new float[quads * 4];
        float[] py = new float[quads * 4];
        float[] pz = new float[quads * 4];
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;

        for (int q = 0; q < quads; q++) {
            for (int c = 0; c < 4; c++) {
                int o = q * 32 + c * 8;
                int i = q * 4 + c;
                float vx = src[o];
                float vy = src[o + 1];
                float vz = src[o + 2];
                float rx = vx * cy + vz * sy;
                float rz = -vx * sy + vz * cy;
                px[i] = rx;
                py[i] = vy * cp - rz * sp;
                pz[i] = vy * sp + rz * cp;
                minX = Math.min(minX, px[i]);
                maxX = Math.max(maxX, px[i]);
                minY = Math.min(minY, py[i]);
                maxY = Math.max(maxY, py[i]);
            }
        }

        float spanX = Math.max(1.0E-3F, maxX - minX);
        float spanY = Math.max(1.0E-3F, maxY - minY);
        float k = Math.min((w - 6.0F) / spanX, (h - 6.0F) / spanY);
        float ox = x + w / 2.0F - (minX + maxX) / 2.0F * k;
        float oy = y + h / 2.0F + (minY + maxY) / 2.0F * k;

        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        int color = (a << 24) | 0xF2F2F2;

        List<IsometricPlayerRenderState.Quad> out = new ArrayList<>(quads);
        for (int q = 0; q < quads; q++) {
            IsometricPlayerRenderState.Quad quad = new IsometricPlayerRenderState.Quad();
            float depth = 0.0F;
            for (int c = 0; c < 4; c++) {
                int i = q * 4 + c;
                int o = q * 32 + c * 8;
                quad.screenX[c] = ox + px[i] * k;
                quad.screenY[c] = oy - py[i] * k;
                quad.u[c] = src[o + 3];
                quad.v[c] = src[o + 4];
                depth += pz[i];
            }
            quad.depth = depth / 4.0F;
            quad.color = color;
            out.add(quad);
        }

        out.sort(Comparator.comparingDouble((IsometricPlayerRenderState.Quad q) -> -q.depth));
        Render2DUtil.queue(new CosmeticPreviewRenderState(
                extractor.pose(), preview.texture(), out, x, y, w, h, Render2DUtil.currentScissor()));
    }

    @Override
    public boolean mouseClicked(PanelLapState state, float x, float y, float width, float height,
                                int mouseX, int mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && section == SECTION_SKIN) {
            return deleteSkinPreset(x, y, width, height, mouseX, mouseY);
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

        float chipW = (width - GAP * (SECTIONS.length - 1)) / SECTIONS.length;
        for (int i = 0; i < SECTIONS.length; i++) {
            float cx = x + i * (chipW + GAP);
            if (inside(mouseX, mouseY, cx, y, chipW, CHIP_H)) {
                if (section != i) {
                    section = i;
                    sectionAnim = 0.0F;
                    state.resetScroll();
                }
                skinEditing = false;
                skinSelectAll = false;
                return true;
            }
        }

        if (section == SECTION_KNIVES && inside(mouseX, mouseY, x, y + CHIP_H + 4.0F, width, BIND_H)) {
            CustomKnife knife = CustomKnife.INSTANCE;
            if (knife != null) knife.beginInspectBind();
            return true;
        }

        if (section == SECTION_SKIN) {
            return clickSkin(state, x, y, width, height, mouseX, mouseY);
        }

        if (section == SECTION_MODEL) {
            float top = gridTop(y, height, SECTION_MODEL);
            float cardH = modelCardHeight(width);
            float cardW = (width - GAP) / 2.0F;
            PlayerModelCosmetic model = PlayerModelCosmetic.INSTANCE;
            for (int i = 0; i < MODEL_MODES.length; i++) {
                if (inside(mouseX, mouseY, x + i * (cardW + GAP), top, cardW, cardH)) {
                    apply(MODEL_MODES[i]);
                    return true;
                }
            }
            if (model != null && model.isSmall()) {
                float variantY = top + cardH + 4.0F;
                for (int i = 0; i < MODEL_VARIANTS.length; i++) {
                    if (inside(mouseX, mouseY, x + i * (cardW + GAP), variantY, cardW, 20.0F)) {
                        if (model.variant != null) model.variant.setValue(MODEL_VARIANTS[i]);
                        return true;
                    }
                }
            }
            return false;
        }

        if (section == SECTION_CAPE) {
            return clickCape(state, x, y, width, height, mouseX, mouseY);
        }

        float gridY = gridTop(y, height, section);
        float gridH = gridHeight(y, height, section);
        if (mouseY < gridY || mouseY > gridY + gridH || mouseX < x || mouseX > x + width) return false;

        List<Entry> entries = entries();
        float colW = cellWidth(width);
        float rowH = cellHeight(width);
        int col = (int) ((mouseX - x) / (colW + GAP));
        if (col < 0 || col >= COLUMNS) return false;
        float localY = mouseY - gridY + state.getScrollOffset();
        int row = (int) (localY / (rowH + GAP));
        if (localY - row * (rowH + GAP) > rowH) return false;

        int index = row * COLUMNS + col;
        if (index < 0 || index > entries.size()) return false;

        apply(index == 0 ? null : entries.get(index - 1).name());
        return true;
    }

    private boolean clickSkin(PanelLapState state, float x, float y, float width, float height,
                               int mouseX, int mouseY) {
        float top = gridTop(y, height, SECTION_SKIN);
        float fieldH = 17.0F;
        float plusW = 20.0F;
        float fieldW = width - plusW - GAP;
        SkinCosmetic skin = SkinCosmetic.INSTANCE;

        if (inside(mouseX, mouseY, x + fieldW + GAP, top, plusW, fieldH)) {
            skinEditing = false;
            skinSelectAll = false;
            state.openModal(new CosmeticAddModal(CosmeticAddModal.Kind.SKIN));
            return true;
        }

        if (inside(mouseX, mouseY, x, top, fieldW, fieldH)) {
            if (!skinEditing) {
                skinEditing = true;
                skinSelectAll = false;
                skinInput = skin == null ? "" : skin.currentInput();
            }
            return true;
        }

        float btnY = top + fieldH + 5.0F;
        float btnH = 17.0F;
        float btnW = (width - GAP * 2.0F) / 3.0F;
        if (inside(mouseX, mouseY, x, btnY, btnW, btnH)) {
            applySkinInput(false);
            return true;
        }
        if (inside(mouseX, mouseY, x + btnW + GAP, btnY, btnW, btnH)) {
            applySkinInput(false);
            if (SkinCosmetic.INSTANCE != null) SkinCosmetic.INSTANCE.savePreset();
            return true;
        }
        if (inside(mouseX, mouseY, x + (btnW + GAP) * 2.0F, btnY, btnW, btnH)) {
            skinEditing = false;
            skinSelectAll = false;
            skinInput = skin == null ? "" : skin.currentInput();
            return true;
        }

        float presetY = btnY + btnH + 8.0F;
        List<String> presets = skin == null ? List.of() : skin.presetEntries();
        int count = Math.min(4, presets.size());
        if (count > 0) {
            float presetW = (width - GAP * (count - 1)) / count;
            float presetH = skinPresetHeight(y, height, btnY, btnH);
            for (int i = 0; i < count; i++) {
                if (inside(mouseX, mouseY, x + i * (presetW + GAP), presetY + 10.0F, presetW, presetH)) {
                    if (skin != null) skin.applyPreset(presets.get(presets.size() - 1 - i));
                    skinEditing = false;
                    skinSelectAll = false;
                    return true;
                }
            }
        }

        if (skinEditing) {
            skinEditing = false;
            skinSelectAll = false;
        }
        return false;
    }

    private void applySkinInput(boolean stopEditing) {
        SkinCosmetic skin = SkinCosmetic.INSTANCE;
        if (skin != null) {
            skin.applyInput(skinInput);
        }
        if (stopEditing) {
            skinEditing = false;
            skinSelectAll = false;
        }
    }

    private boolean deleteSkinPreset(float x, float y, float width, float height, int mouseX, int mouseY) {
        SkinCosmetic skin = SkinCosmetic.INSTANCE;
        if (skin == null) return false;
        float top = gridTop(y, height, SECTION_SKIN);
        float btnY = top + 17.0F + 5.0F;
        float btnH = 17.0F;
        float presetY = btnY + btnH + 8.0F;
        List<String> presets = skin.presetEntries();
        int count = Math.min(4, presets.size());
        if (count == 0) return false;
        float presetW = (width - GAP * (count - 1)) / count;
        float presetH = skinPresetHeight(y, height, btnY, btnH);
        for (int i = 0; i < count; i++) {
            if (inside(mouseX, mouseY, x + i * (presetW + GAP), presetY + 10.0F, presetW, presetH)) {
                skin.removePreset(presets.get(presets.size() - 1 - i));
                return true;
            }
        }
        return false;
    }

    private static float skinPresetHeight(float startY, float totalHeight, float btnY, float btnH) {
        float presetTop = btnY + btnH + 8.0F + 10.0F;
        return Math.max(48.0F, Math.min(84.0F, startY + totalHeight - presetTop - 2.0F));
    }


    @SuppressWarnings("unchecked")
    private static void drawPlayerPreview(GuiGraphicsExtractor extractor, LivingEntity player,
                                          int x1, int y1, int x2, int y2, int size) {
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        EntityRenderer<LivingEntity, EntityRenderState> renderer =
                (EntityRenderer<LivingEntity, EntityRenderState>) dispatcher.getRenderer(player);
        EntityRenderState state = renderer.createRenderState(player, 1.0F);
        state.shadowPieces.clear();
        state.outlineColor = 0;

        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 0.0F;
            living.yRot = 0.0F;
            living.xRot = 0.0F;
            living.boundingBoxWidth /= living.scale;
            living.boundingBoxHeight /= living.scale;
            living.scale = 1.0F;
        }

        Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F, 0.0F);
        Quaternionf flip = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf tilt = new Quaternionf();
        extractor.entity(state, (float) size, translation, flip, tilt, x1, y1, x2, y2);
    }

    private boolean clickCape(PanelLapState state, float x, float y, float width, float height, int mouseX, int mouseY) {
        float top = gridTop(y, height, SECTION_CAPE);
        float chipH = 17.0F;
        float chipW = (width - GAP * 3.0F) / CAPE_MODES.length;
        for (int i = 0; i < CAPE_MODES.length; i++) {
            if (inside(mouseX, mouseY, x + i * (chipW + GAP), top, chipW, chipH)) {
                switch (i) {
                    case 1 -> setCapeMode(CapeCosmetic.CapeMode.FBG);
                    case 2 -> setCapeMode(CapeCosmetic.CapeMode.BK);
                    case 3 -> setCapeMode(CapeCosmetic.CapeMode.CUSTOM);
                    default -> setCapeMode(CapeCosmetic.CapeMode.DEFAULT);
                }
                return true;
            }
        }

        float labelY = top + chipH + 6.0F;
        float addW = 22.0F;
        float addH = 14.0F;
        if (inside(mouseX, mouseY, x + width - addW, labelY - 3.0F, addW, addH)
                || inside(mouseX, mouseY, x, labelY - 3.0F, width - addW - 2.0F, addH)) {
            state.openModal(new CosmeticAddModal(CosmeticAddModal.Kind.CAPE));
            return true;
        }

        CapeCosmetic cape = CapeCosmetic.INSTANCE;
        List<String> paths = cape == null ? List.of() : cape.paths();
        float entryW = (width - GAP) / 2.0F;
        float entryH = 28.0F;
        float listTop = labelY + 12.0F;
        int limit = capeEntryLimit(y, height, listTop, paths.size());
        for (int i = 0; i < limit; i++) {
            int row = i / 2;
            int col = i % 2;
            float ex = x + col * (entryW + GAP);
            float ey = listTop + row * (entryH + GAP);
            if (inside(mouseX, mouseY, ex, ey, entryW, entryH)) {
                if (cape != null) cape.select(paths.get(i));
                setCapeMode(CapeCosmetic.CapeMode.CUSTOM);
                return true;
            }
        }
        return false;
    }

    public boolean isTyping() {
        return section == SECTION_SKIN && skinEditing
                && System.nanoTime() - lastRenderNanos < 500_000_000L;
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!isTyping()) return false;

        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 || (modifiers & GLFW.GLFW_MOD_SUPER) != 0;
        if (ctrl) {
            if (keyCode == GLFW.GLFW_KEY_A) {
                skinSelectAll = !skinInput.isEmpty();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_C) {
                if (!skinInput.isEmpty()) mc.keyboardHandler.setClipboard(skinInput);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_X) {
                if (!skinInput.isEmpty()) {
                    mc.keyboardHandler.setClipboard(skinInput);
                    skinInput = "";
                    skinSelectAll = false;
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_V) {
                String clipboard = mc.keyboardHandler.getClipboard();
                if (clipboard != null && !clipboard.isEmpty()) {
                    String clean = clipboard.replaceAll("[\\r\\n]", "");
                    String next = skinSelectAll ? clean : skinInput + clean;
                    skinInput = next.length() > SKIN_INPUT_LIMIT ? next.substring(0, SKIN_INPUT_LIMIT) : next;
                    skinSelectAll = false;
                }
                return true;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            applySkinInput(true);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            skinEditing = false;
            skinSelectAll = false;
            skinInput = SkinCosmetic.INSTANCE == null ? "" : SkinCosmetic.INSTANCE.currentInput();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
            if (skinSelectAll) {
                skinInput = "";
                skinSelectAll = false;
            } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !skinInput.isEmpty()) {
                skinInput = skinInput.substring(0, skinInput.length() - 1);
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT) {
            skinSelectAll = false;
            return true;
        }
        return true;
    }

    public void charTyped(int codePoint) {
        if (!isTyping()) return;
        if (Character.isISOControl(codePoint)) return;
        char c = (char) codePoint;
        if (skinSelectAll) {
            skinInput = String.valueOf(c);
            skinSelectAll = false;
            return;
        }
        if (skinInput.length() < SKIN_INPUT_LIMIT) {
            skinInput += c;
        }
    }

    @Override
    public void handleScroll(PanelLapState state, double deltaY) {
        if (section == SECTION_SKIN || section == SECTION_CAPE) return;
        state.scroll((float) deltaY * 26.0F);
    }
}
