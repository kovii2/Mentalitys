package cr7.mentality.kitty.display.mainmenu.popup.impl.module;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import cr7.mentality.kitty.display.mainmenu.popup.impl.pupue.ColorPickerModal;
import cr7.mentality.kitty.module.impl.render.CustomCrosshair;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import org.lwjgl.glfw.GLFW;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;


public final class CrosshairEditorModal extends AbstractModal {
    private static final float WIDTH = 452.0F;
    private static final float HEIGHT = 376.0F;
    private static final float PAD = 12.0F;
    private static final float GRID_SIDE = 224.0F;
    private static final float CELL = GRID_SIDE / CustomCrosshair.GRID;
    private static final float CONTROL_H = 18.0F;
    private static final float ROW_H = 30.0F;
    private static final float BUTTON_H = 22.0F;

    private final CustomCrosshair module;
    private int[] draft;

    private float x;
    private float y;
    private int strokeButton = -1;
    private int lastCell = -1;
    private boolean draggingSize;

    private final List<Preset> presets = new ArrayList<>();
    private String selected = "";
    private String error = "";
    private int scrollRow;

    public CrosshairEditorModal(CustomCrosshair module) {
        super(0.18F);
        this.module = module;
        this.draft = Arrays.copyOf(module.pixels(), CustomCrosshair.CELLS);
        refreshPresets();
    }

    private record Preset(File file, int[] pixels) { }

    private float controlsY() {
        return y + 36.0F;
    }

    private float sizeRowY() {
        return y + 58.0F;
    }

    private float trackX() {
        return x + PAD + 50.0F;
    }

    private float trackW() {
        return GRID_SIDE - 50.0F - 34.0F;
    }

    private float gridX() {
        return x + PAD;
    }

    private float gridY() {
        return y + 84.0F;
    }

    private float buttonsY() {
        return gridY() + GRID_SIDE + 8.0F;
    }

    private float modeRowY() {
        return y + 346.0F;
    }

    private float rightX() {
        return gridX() + GRID_SIDE + 10.0F;
    }

    private float rightW() {
        return WIDTH - (rightX() - x) - PAD;
    }

    private float rightTop() {
        return y + 36.0F;
    }

    private float rightBottom() {
        return y + 364.0F;
    }

    private float listTop() {
        return rightTop() + 16.0F;
    }

    private int visibleRows() {
        return Math.max(1, (int) ((rightBottom() - listTop()) / ROW_H));
    }

    private ColorSetting activeSetting() {
        return module.colorMode.is("Разный") ? module.brushColor : module.commonColor;
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float progress = update();
        if (finished) return;

        this.x = Math.round((screenWidth - WIDTH) / 2.0F);
        this.y = Math.round((screenHeight - HEIGHT) / 2.0F);
        float a = alpha * progress;

        paintUnderCursor(mouseX, mouseY);
        if (draggingSize) {
            updateSize(mouseX);
        }

        Render2D.drawBlur(x - 8.0F, y - 8.0F, WIDTH + 16.0F, HEIGHT + 16.0F, 12.0F, 10,
                ColorUtil.multiplyAlpha(0x700C0E14, a), a);
        Render2D.drawRoundedRect(x, y, WIDTH, HEIGHT, 6.0F, ColorUtil.multiplyAlpha(0xE6141620, a));

        Fonts.drawString(Fonts.SF_MEDIUM, "Прицел", x + PAD, y + 8.0F, 9.5F,
                ColorUtil.multiplyAlpha(ColorUtil.WHITE, a));
        String hint = error.isEmpty()
                ? "ЛКМ — рисовать, ПКМ — стереть. Пресеты справа."
                : error;
        Fonts.drawString(Fonts.SF_MEDIUM, Fonts.SF_MEDIUM.trimToWidth(hint, WIDTH - PAD * 2.0F, 7.0F),
                x + PAD, y + 21.0F, 7.0F,
                ColorUtil.multiplyAlpha(error.isEmpty() ? Theme.TEXT_MUTED : 0xFFEF4444, a));

        renderColorControls(mouseX, mouseY, a);
        renderSizeRow(mouseX, mouseY, a);
        renderGrid(mouseX, mouseY, a);
        renderButtons(mouseX, mouseY, a);
        renderModeSwitch(mouseX, mouseY, a);
        renderPresets(mouseX, mouseY, a);
    }

    private void renderColorControls(int mouseX, int mouseY, float alpha) {
        float chipsY = controlsY();
        float chipW = 52.0F;
        String[] modes = {"Общий", "Разный"};
        for (int i = 0; i < modes.length; i++) {
            float cx = x + PAD + i * (chipW + 4.0F);
            boolean active = (i == 0) == module.colorMode.is("Общий");
            boolean hovered = inside(mouseX, mouseY, cx, chipsY, chipW, CONTROL_H);
            Render2D.drawRoundedRect(cx, chipsY, chipW, CONTROL_H, 3.0F,
                    ColorUtil.multiplyAlpha(active ? Theme.getAccentWithAlpha(70)
                            : (hovered ? 0xFF20242F : 0xFF181C26), alpha));
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, modes[i], cx + chipW / 2.0F, chipsY + 5.5F, 7.5F,
                    ColorUtil.multiplyAlpha(active ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
        }

        float swatchX = x + PAD + 2.0F * (chipW + 4.0F) + 4.0F;
        float swatchY = chipsY;
        float swatchW = 30.0F;
        boolean hovered = inside(mouseX, mouseY, swatchX, swatchY, swatchW, CONTROL_H);
        Render2D.drawRoundedRect(swatchX, swatchY, swatchW, CONTROL_H, 3.0F,
                ColorUtil.multiplyAlpha(hovered ? 0xFF2A2F3D : 0xFF1B1F29, alpha));
        Render2D.drawRoundedRect(swatchX + 3.0F, swatchY + 3.0F, swatchW - 6.0F, CONTROL_H - 6.0F, 2.0F,
                ColorUtil.multiplyAlpha(activeSetting().getValue(), alpha));

        String label = module.colorMode.is("Разный") ? "цвет кисти" : "общий цвет";
        Fonts.drawString(Fonts.SF_MEDIUM, label, swatchX + swatchW + 6.0F, swatchY + 5.5F, 7.0F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
    }

    private void renderSizeRow(int mouseX, int mouseY, float alpha) {
        float rowY = sizeRowY();
        Fonts.drawString(Fonts.SF_MEDIUM, "Размер", x + PAD, rowY + 5.5F, 7.5F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

        float tx = trackX();
        float tw = trackW();
        float ty = rowY + 7.0F;
        Render2D.drawRoundedRect(tx, ty, tw, 4.0F, 2.0F,
                ColorUtil.multiplyAlpha(0xFF2A2F3D, alpha));

        float min = module.size.getMin();
        float max = module.size.getMax();
        float value = module.size.getValue();
        float progress = max <= min ? 0.0F : (value - min) / (max - min);

        Render2D.drawRoundedRect(tx, ty, Math.max(2.0F, tw * progress), 4.0F, 2.0F,
                ColorUtil.multiplyAlpha(Theme.getAccentColor(), alpha));
        Render2D.drawCircle(tx + tw * progress, ty + 2.0F, 3.2F,
                ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));

        String shown = String.valueOf(Math.round(value));
        float textW = Fonts.SF_MEDIUM.getWidth(shown, 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, shown, x + PAD + GRID_SIDE - textW, rowY + 5.0F, 8.0F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));
    }

    private void renderGrid(int mouseX, int mouseY, float alpha) {
        float gx = gridX();
        float gy = gridY();
        Render2D.drawRoundedRect(gx - 3.0F, gy - 3.0F, GRID_SIDE + 6.0F, GRID_SIDE + 6.0F, 4.0F,
                ColorUtil.multiplyAlpha(0xFF171B25, alpha));

        for (int row = 0; row < CustomCrosshair.GRID; row++) {
            for (int col = 0; col < CustomCrosshair.GRID; col++) {
                float cx = gx + col * CELL;
                float cy = gy + row * CELL;
                int color = draft[row * CustomCrosshair.GRID + col];
                if ((color >>> 24) != 0) {
                    Render2D.drawRect(cx, cy, CELL, CELL, ColorUtil.multiplyAlpha(color, alpha));
                } else {
                    Render2D.drawRect(cx + 0.5F, cy + 0.5F, CELL - 1.0F, CELL - 1.0F,
                            ColorUtil.multiplyAlpha(0xFF242936, alpha));
                }
            }
        }

        int mid = CustomCrosshair.GRID / 2;
        for (int r = mid - 1; r <= mid; r++) {
            for (int c = mid - 1; c <= mid; c++) {
                Render2D.drawRect(gx + c * CELL, gy + r * CELL, CELL, CELL,
                        ColorUtil.multiplyAlpha(0xFF323949, alpha));
            }
        }

        int hoverCol = (int) ((mouseX - gx) / CELL);
        int hoverRow = (int) ((mouseY - gy) / CELL);
        if (hoverCol >= 0 && hoverCol < CustomCrosshair.GRID
                && hoverRow >= 0 && hoverRow < CustomCrosshair.GRID) {
            Render2D.drawRect(gx + hoverCol * CELL, gy + hoverRow * CELL, CELL, CELL,
                    ColorUtil.multiplyAlpha(0x40FFFFFF, alpha));
        }
    }

    private void renderButtons(int mouseX, int mouseY, float alpha) {
        float by = buttonsY();
        float saveW = 76.0F;
        float clearW = 64.0F;
        float applyW = 76.0F;
        float bx = gridX();

        drawButton(bx, by, saveW, BUTTON_H, "Сохранить", true,
                inside(mouseX, mouseY, bx, by, saveW, BUTTON_H), alpha);
        drawButton(bx + saveW + 4.0F, by, clearW, BUTTON_H, "Стереть", false,
                inside(mouseX, mouseY, bx + saveW + 4.0F, by, clearW, BUTTON_H), alpha);
        float applyX = bx + saveW + 4.0F + clearW + 4.0F;
        drawButton(applyX, by, applyW, BUTTON_H, "Применить", true,
                inside(mouseX, mouseY, applyX, by, applyW, BUTTON_H), alpha);
    }

    private void renderModeSwitch(int mouseX, int mouseY, float alpha) {
        float rowY = modeRowY();
        String[] modes = {CustomCrosshair.STATIC, CustomCrosshair.DYNAMIC};
        float gap = 4.0F;
        float chipW = (GRID_SIDE - gap) / 2.0F;

        for (int i = 0; i < modes.length; i++) {
            float cx = gridX() + i * (chipW + gap);
            boolean active = module.crosshairMode.is(modes[i]);
            boolean hovered = inside(mouseX, mouseY, cx, rowY, chipW, CONTROL_H);
            Render2D.drawRoundedRect(cx, rowY, chipW, CONTROL_H, 3.0F,
                    ColorUtil.multiplyAlpha(active ? Theme.getAccentWithAlpha(85)
                            : (hovered ? 0xFF20242F : 0xFF181C26), alpha));
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, modes[i], cx + chipW / 2.0F, rowY + 5.5F, 7.5F,
                    ColorUtil.multiplyAlpha(active ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
        }
    }

    private void renderPresets(int mouseX, int mouseY, float alpha) {
        float rx = rightX();
        float rw = rightW();
        float top = rightTop();
        float bottom = rightBottom();

        Render2D.drawRoundedRect(rx, top, rw, bottom - top, 4.0F,
                ColorUtil.multiplyAlpha(0xFF171B25, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, "Пресеты", rx + 6.0F, top + 5.0F, 7.0F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));

        float listTop = listTop();
        int visible = visibleRows();
        int maxScroll = Math.max(0, presets.size() - visible);
        scrollRow = Math.max(0, Math.min(scrollRow, maxScroll));

        Render2D.pushScissor(rx, listTop, rw, bottom - listTop);
        for (int i = 0; i < visible; i++) {
            int index = scrollRow + i;
            if (index >= presets.size()) break;
            Preset preset = presets.get(index);
            float ry = listTop + i * ROW_H;
            boolean chosen = preset.file().getName().equals(selected);
            boolean hovered = inside(mouseX, mouseY, rx + 4.0F, ry, rw - 8.0F, ROW_H - 2.0F);
            if (hovered || chosen) {
                Render2D.drawRoundedRect(rx + 4.0F, ry, rw - 8.0F, ROW_H - 2.0F, 3.0F,
                        ColorUtil.multiplyAlpha(chosen ? Theme.getAccentWithAlpha(80) : 0xFF20242F, alpha));
            }
            drawPixels(preset.pixels(), rx + 6.0F, ry + 3.0F, 22.0F, alpha);
            String name = preset.file().getName().replaceFirst("(?i)\\.png$", "");
            name = Fonts.SF_MEDIUM.trimToWidth(name, rw - 42.0F, 7.5F);
            Fonts.drawString(Fonts.SF_MEDIUM, name, rx + 34.0F, ry + 9.0F, 7.5F,
                    ColorUtil.multiplyAlpha(chosen ? ColorUtil.WHITE : Theme.TEXT_MAIN, alpha));
        }
        if (presets.isEmpty()) {
            Fonts.drawString(Fonts.SF_MEDIUM, "Пока пусто", rx + 8.0F, listTop + 4.0F, 7.5F,
                    ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        }
        Render2D.popScissor();
    }

    private void drawPixels(int[] pixels, float px, float py, float side, float alpha) {
        if (pixels == null) return;
        float cell = side / CustomCrosshair.GRID;
        for (int row = 0; row < CustomCrosshair.GRID; row++) {
            for (int col = 0; col < CustomCrosshair.GRID; col++) {
                int color = pixels[row * CustomCrosshair.GRID + col];
                if ((color >>> 24) == 0) continue;
                Render2D.drawRect(px + col * cell, py + row * cell, cell, cell,
                        ColorUtil.multiplyAlpha(color, alpha));
            }
        }
    }

    private void drawButton(float bx, float by, float bw, float bh, String label, boolean accent,
                            boolean hovered, float alpha) {
        int bg;
        if (accent) {
            bg = Theme.getAccentWithAlpha(hovered ? 120 : 80);
        } else {
            bg = hovered ? 0xFF262B38 : 0xFF1B1F29;
        }
        Render2D.drawRoundedRect(bx, by, bw, bh, 3.0F, ColorUtil.multiplyAlpha(bg, alpha));
        String text = Fonts.SF_MEDIUM.trimToWidth(label, bw - 6.0F, 8.0F);
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, text, bx + bw / 2.0F, by + bh / 2.0F - 4.0F, 8.0F,
                ColorUtil.multiplyAlpha(ColorUtil.WHITE, alpha));
    }

    private void paintUnderCursor(int mouseX, int mouseY) {
        if (strokeButton < 0) return;
        float gx = gridX();
        float gy = gridY();
        int col = (int) ((mouseX - gx) / CELL);
        int row = (int) ((mouseY - gy) / CELL);
        if (col < 0 || col >= CustomCrosshair.GRID || row < 0 || row >= CustomCrosshair.GRID) {
            lastCell = -1;
            return;
        }
        int index = row * CustomCrosshair.GRID + col;
        if (index == lastCell) return;
        lastCell = index;
        draft[index] = strokeButton == GLFW.GLFW_MOUSE_BUTTON_LEFT ? module.activeColor() : 0;
    }

    private void updateSize(double mouseX) {
        float progress = (float) (mouseX - trackX()) / trackW();
        progress = Math.max(0.0F, Math.min(1.0F, progress));
        float min = module.size.getMin();
        float max = module.size.getMax();
        module.size.setValue(min + progress * (max - min));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return false;
        if (mouseX < x || mouseX > x + WIDTH || mouseY < y || mouseY > y + HEIGHT) {
            close();
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (inside(mouseX, mouseY, gridX(), gridY(), GRID_SIDE, GRID_SIDE)) {
                strokeButton = button;
                lastCell = -1;
                paintUnderCursor((int) mouseX, (int) mouseY);
                return true;
            }
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            float chipsY = controlsY();
            float chipW = 52.0F;
            String[] modes = {"Общий", "Разный"};
            for (int i = 0; i < modes.length; i++) {
                float cx = x + PAD + i * (chipW + 4.0F);
                if (inside(mouseX, mouseY, cx, chipsY, chipW, CONTROL_H)) {
                    module.colorMode.setValue(modes[i]);
                    return true;
                }
            }

            float swatchX = x + PAD + 2.0F * (chipW + 4.0F) + 4.0F;
            if (inside(mouseX, mouseY, swatchX, chipsY, 30.0F, CONTROL_H)) {
                PanelRefractions.openModal(new ColorPickerModal(activeSetting(),
                        (float) mouseX + 14.0F, (float) mouseY + 6.0F));
                return true;
            }

            if (inside(mouseX, mouseY, x + PAD, sizeRowY(), GRID_SIDE - 34.0F, CONTROL_H)) {
                draggingSize = true;
                updateSize(mouseX);
                return true;
            }

            float modeY = modeRowY();
            float gap = 4.0F;
            float modeW = (GRID_SIDE - gap) / 2.0F;
            String[] types = {CustomCrosshair.STATIC, CustomCrosshair.DYNAMIC};
            for (int i = 0; i < types.length; i++) {
                float cx = gridX() + i * (modeW + gap);
                if (inside(mouseX, mouseY, cx, modeY, modeW, CONTROL_H)) {
                    module.crosshairMode.setValue(types[i]);
                    return true;
                }
            }

            float by = buttonsY();
            float saveW = 76.0F;
            float clearW = 64.0F;
            float applyW = 76.0F;
            float bx = gridX();
            if (inside(mouseX, mouseY, bx, by, saveW, BUTTON_H)) {
                PanelRefractions.openModal(new CrosshairNameModal(this));
                return true;
            }
            if (inside(mouseX, mouseY, bx + saveW + 4.0F, by, clearW, BUTTON_H)) {
                Arrays.fill(draft, 0);
                error = "";
                return true;
            }
            if (inside(mouseX, mouseY, bx + saveW + 4.0F + clearW + 4.0F, by, applyW, BUTTON_H)) {
                apply();
                return true;
            }

            int visible = visibleRows();
            for (int i = 0; i < visible; i++) {
                int index = scrollRow + i;
                if (index >= presets.size()) break;
                float ry = listTop() + i * ROW_H;
                if (inside(mouseX, mouseY, rightX() + 4.0F, ry, rightW() - 8.0F, ROW_H - 2.0F)) {
                    Preset preset = presets.get(index);
                    draft = Arrays.copyOf(preset.pixels(), CustomCrosshair.CELLS);
                    selected = preset.file().getName();
                    error = "";
                    return true;
                }
            }
        }

        return true;
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            draggingSize = false;
        }
        if (button == strokeButton || button == GLFW.GLFW_MOUSE_BUTTON_LEFT
                || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            strokeButton = -1;
            lastCell = -1;
        }
    }

    @Override
    public void handleScroll(double deltaY) {
        int maxScroll = Math.max(0, presets.size() - visibleRows());
        scrollRow = Math.max(0, Math.min(maxScroll, scrollRow - (int) Math.round(deltaY * 2.0)));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return true;
    }

    private void apply() {
        module.setPixels(draft);
        close();
    }
    public void savePreset(String name) {
        String clean = name == null ? "" : name.trim().replaceAll("[\\\\/:*?\"<>|]", "").trim();
        if (clean.isEmpty()) {
            error = "Введи название";
            return;
        }

        File file = new File(CustomCrosshair.presetFolder(), clean + ".png");
        try {
            BufferedImage image = new BufferedImage(CustomCrosshair.GRID, CustomCrosshair.GRID,
                    BufferedImage.TYPE_INT_ARGB);
            for (int row = 0; row < CustomCrosshair.GRID; row++) {
                for (int col = 0; col < CustomCrosshair.GRID; col++) {
                    image.setRGB(col, row, draft[row * CustomCrosshair.GRID + col]);
                }
            }
            ImageIO.write(image, "png", file);
        } catch (Exception e) {
            error = "Не удалось сохранить";
            return;
        }

        module.setPixels(draft);
        selected = file.getName();
        error = "";
        refreshPresets();
    }

    private void refreshPresets() {
        presets.clear();
        File[] files = CustomCrosshair.presetFolder().listFiles();
        if (files == null) return;

        List<File> pngs = new ArrayList<>();
        for (File file : files) {
            if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
                pngs.add(file);
            }
        }
        pngs.sort(Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));

        for (File file : pngs) {
            int[] px = readPixels(file);
            if (px != null) {
                presets.add(new Preset(file, px));
            }
        }
    }

    private static int[] readPixels(File file) {
        try {
            BufferedImage image = ImageIO.read(file);
            if (image == null
                    || image.getWidth() != CustomCrosshair.GRID
                    || image.getHeight() != CustomCrosshair.GRID) {
                return null;
            }
            int[] px = new int[CustomCrosshair.CELLS];
            for (int row = 0; row < CustomCrosshair.GRID; row++) {
                for (int col = 0; col < CustomCrosshair.GRID; col++) {
                    px[row * CustomCrosshair.GRID + col] = image.getRGB(col, row);
                }
            }
            return px;
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean inside(double mouseX, double mouseY, float ix, float iy, float iw, float ih) {
        return mouseX >= ix && mouseX <= ix + iw && mouseY >= iy && mouseY <= iy + ih;
    }
}
