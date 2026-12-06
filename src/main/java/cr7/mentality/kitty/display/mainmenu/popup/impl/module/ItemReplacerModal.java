package cr7.mentality.kitty.display.mainmenu.popup.impl.module;

import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.enjoy.RenderExtend;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.util.Render2DUtil;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.display.mainmenu.UiChrome;
import cr7.mentality.kitty.module.impl.render.ItemReplacer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;


public class ItemReplacerModal extends AbstractModal {
    private static final float WINDOW_W = 490.0F;
    private static final float WINDOW_H = 270.0F;
    private static final float CLOSE_SIZE = 14.0F;

    private final ItemReplacer module;

    private float listScroll = 0.0F;
    private float targetListScroll = 0.0F;
    private String searchQuery = "";
    private boolean searchFocused = false;
    private boolean selectedAll = false;

    private boolean draggingScrollbar = false;
    private float scrollbarDragOffset = 0.0F;

    private static final Map<ItemReplacer.Models, ItemStack> PREVIEW_STACKS = new EnumMap<>(ItemReplacer.Models.class);

    public static ItemStack getPreviewStack(ItemReplacer.Models model) {
        return PREVIEW_STACKS.computeIfAbsent(model, m -> {
            ItemStack stack = new ItemStack(Items.DIAMOND_SWORD);
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(
                    List.of(),
                    List.of(),
                    List.of(m.modelName),
                    List.of()
            ));
            return stack;
        });
    }

    public ItemReplacerModal(ItemReplacer module) {
        super(0.22F);
        this.module = module;
    }

    private float windowTop(float screenHeight) {
        return (screenHeight - WINDOW_H) / 2.0F + (1.0F - progress()) * 12.0F;
    }

    private List<ItemReplacer.Models> getFilteredModels() {
        List<ItemReplacer.Models> list = new ArrayList<>();
        String q = searchQuery.toLowerCase().trim();
        for (ItemReplacer.Models model : ItemReplacer.Models.values()) {
            if (q.isEmpty() || model.modelName.toLowerCase().contains(q)) {
                list.add(model);
            }
        }
        return list;
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float totalAlpha = tick(alpha);
        if (totalAlpha <= 0.01F) return;

        float windowX = (screenWidth - WINDOW_W) / 2.0F;
        float windowY = windowTop(screenHeight);

        int accent = Theme.getAccentColor();
        UiChrome.window(windowX, windowY, WINDOW_W, WINDOW_H, 8.0F, 14.0F, totalAlpha, 0.04F);

        Fonts.drawString(Fonts.SF_MEDIUM, "Выбор скина меча", windowX + 16.0F, windowY + 12.0F, 9.5F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, totalAlpha));
        UiChrome.closeButton(windowX + WINDOW_W - CLOSE_SIZE - 12.0F, windowY + 10.0F, CLOSE_SIZE, mouseX, mouseY, totalAlpha);

        float searchW = WINDOW_W - 32.0F;
        float searchH = 19.0F;
        float searchX = windowX + 16.0F;
        float searchY = windowY + 30.0F;

        int sBg = searchFocused ? 0xFF1B1D29 : 0xFF13151F;
        Render2D.drawRoundedRect(searchX, searchY, searchW, searchH, 4.0F, ColorUtil.multiplyAlpha(sBg, totalAlpha));
        if (searchFocused) {
            Render2D.drawRoundedOutline(searchX, searchY, searchW, searchH, 4.0F, 1.0F, ColorUtil.multiplyAlpha(accent, totalAlpha * 0.65F));
        }

        Fonts.drawIcon(IconUse.SEARCH, searchX + 6.0F, searchY + 5.0F, 8.5F, ColorUtil.multiplyAlpha(searchFocused ? accent : Theme.TEXT_MUTED, totalAlpha));

        boolean cursorVisible = searchFocused && !selectedAll && ((System.currentTimeMillis() % 900) < 450);
        String queryDisplay = searchQuery.isEmpty() && !searchFocused ? "Поиск модели " : (searchQuery + (cursorVisible ? "|" : ""));
        int queryCol = searchQuery.isEmpty() && !searchFocused ? Theme.TEXT_MUTED : Theme.TEXT_MAIN;
        Fonts.drawString(Fonts.SF_MEDIUM, queryDisplay, searchX + 20.0F, searchY + 5.0F, 8.0F, ColorUtil.multiplyAlpha(queryCol, totalAlpha));

        float listX = windowX + 16.0F;
        float listY = searchY + searchH + 8.0F;
        float listW = WINDOW_W - 32.0F;
        float listH = WINDOW_H - (listY - windowY) - 10.0F;

        List<ItemReplacer.Models> models = getFilteredModels();

        int cols = 3;
        float cardW = (listW - (cols - 1) * 6.0F - 6.0F) / cols;
        float cardH = 26.0F;
        int totalRows = (int) Math.ceil((double) models.size() / cols);
        float totalHeight = totalRows * (cardH + 5.0F);

        float maxScroll = Math.max(0.0F, totalHeight - listH);
        targetListScroll = Mth.clamp(targetListScroll, 0.0F, maxScroll);
        listScroll += (targetListScroll - listScroll) * 0.28F;

        if (draggingScrollbar && maxScroll > 0) {
            float sbH = Math.max(18.0F, (listH / totalHeight) * listH);
            float trackH = listH - sbH;
            if (trackH > 0) {
                float progress = Mth.clamp((mouseY - listY - scrollbarDragOffset) / trackH, 0.0F, 1.0F);
                targetListScroll = progress * maxScroll;
            }
        }

        Render2D.pushScissor(listX, listY, listW, listH);

        for (int i = 0; i < models.size(); i++) {
            ItemReplacer.Models model = models.get(i);
            int col = i % cols;
            int row = i / cols;

            float curX = listX + col * (cardW + 6.0F);
            float curY = listY + row * (cardH + 5.0F) - listScroll;

            if (curY + cardH < listY || curY > listY + listH) continue;

            boolean isSelected = (module.getCurrentModel() == model);
            boolean hovered = mouseX >= curX && mouseX <= curX + cardW && mouseY >= curY && mouseY <= curY + cardH;

            int cardBg;
            if (isSelected) {
                cardBg = ColorUtil.withAlpha(accent, 160);
            } else if (hovered) {
                cardBg = 0xFF1C1E2B;
            } else {
                cardBg = 0xFF13151F;
            }

            Render2D.drawRoundedRect(curX, curY, cardW, cardH, 4.0F, ColorUtil.multiplyAlpha(cardBg, totalAlpha));

            if (isSelected) {
                Render2D.drawRoundedOutline(curX, curY, cardW, cardH, 4.0F, 1.0F, ColorUtil.multiplyAlpha(accent, totalAlpha));
            }
        }

        Render2DUtil.flush();

        GuiGraphicsExtractor extractor = RenderExtend.currentGuiGraphicsExtractor();
        if (extractor != null) {
            ItemReplacer.renderingPreview = true;
            try {
                for (int i = 0; i < models.size(); i++) {
                    ItemReplacer.Models model = models.get(i);
                    int col = i % cols;
                    int row = i / cols;

                    float curX = listX + col * (cardW + 6.0F);
                    float curY = listY + row * (cardH + 5.0F) - listScroll;

                    if (curY + 4.0F < listY || curY + cardH > listY + listH + 4.0F) continue;

                    ItemStack preview = getPreviewStack(model);
                    extractor.item(preview, (int) (curX + 5.0F), (int) (curY + 5.0F));
                }
            } finally {
                ItemReplacer.renderingPreview = false;
            }
        }

        for (int i = 0; i < models.size(); i++) {
            ItemReplacer.Models model = models.get(i);
            int col = i % cols;
            int row = i / cols;

            float curX = listX + col * (cardW + 6.0F);
            float curY = listY + row * (cardH + 5.0F) - listScroll;

            if (curY + cardH < listY || curY > listY + listH) continue;

            boolean isSelected = (module.getCurrentModel() == model);
            boolean hovered = mouseX >= curX && mouseX <= curX + cardW && mouseY >= curY && mouseY <= curY + cardH;

            String name = UiChrome.ellipsize(model.modelName, cardW - 30.0F, 7.8F);

            int textCol = isSelected ? 0xFFFFFFFF : (hovered ? 0xFFEEEEEE : Theme.TEXT_MUTED);
            Fonts.drawString(Fonts.SF_MEDIUM, name, curX + 25.0F, curY + 8.5F, 7.8F, ColorUtil.multiplyAlpha(textCol, totalAlpha));
        }

        Render2D.popScissor();

        if (maxScroll > 0) {
            float sbW = 3.5F;
            float sbX = listX + listW - sbW;
            float sbH = Math.max(18.0F, (listH / totalHeight) * listH);
            float sbY = listY + (listScroll / maxScroll) * (listH - sbH);

            Render2D.drawRoundedRect(sbX, sbY, sbW, sbH, 1.75F, ColorUtil.multiplyAlpha(accent, totalAlpha * 0.55F));
        }

        Render2DUtil.flush();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return true;

        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();

        float windowX = (screenW - WINDOW_W) / 2.0F;
        float windowY = windowTop(screenH);

        if (UiChrome.closeHit(windowX + WINDOW_W - CLOSE_SIZE - 12.0F, windowY + 10.0F, CLOSE_SIZE, (int) mouseX, (int) mouseY)) {
            close();
            return true;
        }

        float searchW = WINDOW_W - 32.0F;
        float searchH = 19.0F;
        float searchX = windowX + 16.0F;
        float searchY = windowY + 30.0F;

        searchFocused = (mouseX >= searchX && mouseX <= searchX + searchW && mouseY >= searchY && mouseY <= searchY + searchH);
        if (searchFocused) selectedAll = false;

        float listX = windowX + 16.0F;
        float listY = searchY + searchH + 8.0F;
        float listW = WINDOW_W - 32.0F;
        float listH = WINDOW_H - (listY - windowY) - 10.0F;

        List<ItemReplacer.Models> models = getFilteredModels();
        int cols = 3;
        float cardW = (listW - (cols - 1) * 6.0F - 6.0F) / cols;
        float cardH = 26.0F;
        int totalRows = (int) Math.ceil((double) models.size() / cols);
        float totalHeight = totalRows * (cardH + 5.0F);
        float maxScroll = Math.max(0.0F, totalHeight - listH);

        if (maxScroll > 0) {
            float sbW = 6.0F;
            float sbX = listX + listW - sbW;
            float sbH = Math.max(18.0F, (listH / totalHeight) * listH);
            float sbY = listY + (listScroll / maxScroll) * (listH - sbH);

            if (mouseX >= sbX - 2.0F && mouseX <= sbX + sbW + 4.0F && mouseY >= listY && mouseY <= listY + listH) {
                draggingScrollbar = true;
                scrollbarDragOffset = (float) mouseY - sbY;
                if (mouseY < sbY || mouseY > sbY + sbH) {
                    scrollbarDragOffset = sbH / 2.0F;
                    float progress = Mth.clamp(((float) mouseY - listY - scrollbarDragOffset) / (listH - sbH), 0.0F, 1.0F);
                    targetListScroll = progress * maxScroll;
                }
                return true;
            }
        }

        if (mouseX >= listX && mouseX <= listX + listW && mouseY >= listY && mouseY <= listY + listH) {
            for (int i = 0; i < models.size(); i++) {
                ItemReplacer.Models model = models.get(i);
                int col = i % cols;
                int row = i / cols;

                float curX = listX + col * (cardW + 6.0F);
                float curY = listY + row * (cardH + 5.0F) - listScroll;

                if (mouseX >= curX && mouseX <= curX + cardW && mouseY >= curY && mouseY <= curY + cardH) {
                    module.setCurrentModel(model);
                    return true;
                }
            }
        }

        return true;
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
        draggingScrollbar = false;
    }

    @Override
    public boolean isTyping() {
        return searchFocused;
    }

    @Override
    public void handleScroll(double deltaY) {
        if (closing) return;
        targetListScroll -= (float) deltaY * 28.0F;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (closing) return true;

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }

        if (searchFocused) {
            boolean isCtrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 || (modifiers & GLFW.GLFW_MOD_SUPER) != 0;
            if (isCtrl && keyCode == GLFW.GLFW_KEY_A) {
                selectedAll = true;
                return true;
            } else if (isCtrl && keyCode == GLFW.GLFW_KEY_V) {
                String clip = mc.keyboardHandler.getClipboard();
                if (clip != null && !clip.isEmpty()) {
                    String sanitized = clip.replaceAll("[\\r\\n]", "");
                    searchQuery = selectedAll ? sanitized : (searchQuery + sanitized);
                    selectedAll = false;
                    targetListScroll = 0.0F;
                }
                return true;
            }

            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                searchFocused = false;
                selectedAll = false;
                return true;
            }

            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (selectedAll) {
                    searchQuery = "";
                    selectedAll = false;
                } else if (!searchQuery.isEmpty()) {
                    searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                }
                targetListScroll = 0.0F;
                return true;
            }
        }

        return false;
    }

    @Override
    public void charTyped(int codePoint) {
        if (closing) return;
        char c = (char) codePoint;

        if (searchFocused && (Character.isLetterOrDigit(codePoint) || codePoint == ' ' || codePoint == '_' || codePoint == '\'')) {
            if (selectedAll) {
                searchQuery = "";
                selectedAll = false;
            }
            searchQuery += c;
            targetListScroll = 0.0F;
        }
    }
}
