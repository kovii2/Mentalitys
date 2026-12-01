package cr7.mentality.kitty.display.mainmenu.popup;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.kitty.module.impl.render.cosmetic.CapeCosmetic;
import cr7.mentality.kitty.module.impl.render.cosmetic.ImageFiles;
import cr7.mentality.kitty.module.impl.render.cosmetic.SkinCosmetic;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;


public class CosmeticAddModal extends AbstractModal {
    public enum Kind { SKIN, CAPE }

    private static final String[] SKIN_SOURCES = {"По нику", "По ссылке", "По фото"};
    private static final int INPUT_LIMIT = 200;
    private static final float WIDTH = 264.0F;
    private static final float FIELD_H = 20.0F;
    private static final float BUTTON_H = 20.0F;
    private static final float ROW_H = 14.0F;
    private static final float BROWSE_H = 196.0F;

    private final Kind kind;
    private float x;
    private float y;

    private int source;
    private String input = "";
    private boolean selectAll;
    private volatile File pending;
    private volatile String pendingError = "";

    private File dir;
    private final List<File> rows = new ArrayList<>();
    private int scroll;

    public CosmeticAddModal(Kind kind) {
        super(0.12F);
        this.kind = kind;
        File home = new File(System.getProperty("user.home", "."));
        File desktop = new File(home, "Desktop");
        this.dir = desktop.isDirectory() ? desktop : home;
        refresh();
    }

    private float height() {
        if (kind == Kind.CAPE) return 284.0F;
        return source == 2 ? 304.0F : 160.0F;
    }

    private float browserTop() {
        return y + (kind == Kind.SKIN ? 58.0F : 34.0F);
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float progress = update();
        if (finished) return;

        float height = height();
        this.x = Math.round((screenWidth - WIDTH) / 2.0F);
        this.y = Math.round((screenHeight - height) / 2.0F);
        float a = alpha * progress;

        Render2D.drawBlur(x - 8.0F, y - 8.0F, WIDTH + 16.0F, height + 16.0F, 12.0F, 10,
                ColorUtil.multiplyAlpha(0x700C0E14, a), a);
        Render2D.drawRoundedRect(x, y, WIDTH, height, 6.0F, ColorUtil.multiplyAlpha(0xE6141620, a));

        String title = kind == Kind.SKIN ? "Добавить скин" : "Добавить плащ";
        Fonts.drawString(Fonts.SF_MEDIUM, title, x + 10.0F, y + 8.0F, 9.5F,
                ColorUtil.multiplyAlpha(ColorUtil.WHITE, a));
        String subtitle = kind == Kind.SKIN
                ? "Выбери способ и нажми «Добавить»"
                : "Выбери картинку из списка и нажми «Добавить»";
        Fonts.drawString(Fonts.SF_MEDIUM, subtitle, x + 10.0F, y + 20.0F, 7.0F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, a));

        if (kind == Kind.SKIN) {
            renderSkin(mouseX, mouseY, a);
        } else {
            renderBrowser(x + 10.0F, browserTop(), WIDTH - 20.0F, BROWSE_H, mouseX, mouseY, a);
        }

        if (kind == Kind.CAPE || source == 2) {
            float selectedY = browserTop() + BROWSE_H + 5.0F;
            File file = pending;
            String error = pendingError;
            String name = error.isEmpty()
                    ? (file == null ? "Файл не выбран" : ImageFiles.label(file.getAbsolutePath()))
                    : error;
            Fonts.drawString(Fonts.SF_MEDIUM, Fonts.SF_MEDIUM.trimToWidth(name, WIDTH - 20.0F, 7.5F),
                    x + 10.0F, selectedY, 7.5F,
                    ColorUtil.multiplyAlpha(!error.isEmpty() ? 0xFFEF4444
                            : (file == null ? Theme.TEXT_MUTED : Theme.TEXT_MAIN), a));
        }

        float btnY = y + height - BUTTON_H - 9.0F;
        float btnW = (WIDTH - 20.0F - 5.0F) / 2.0F;
        drawButton(x + 10.0F, btnY, btnW, BUTTON_H, "Добавить", true, canAdd(),
                inside(mouseX, mouseY, x + 10.0F, btnY, btnW, BUTTON_H), a);
        drawButton(x + 15.0F + btnW, btnY, btnW, BUTTON_H, "Отмена", false, true,
                inside(mouseX, mouseY, x + 15.0F + btnW, btnY, btnW, BUTTON_H), a);
    }

    private void renderSkin(int mouseX, int mouseY, float alpha) {
        float chipsY = y + 34.0F;
        float gap = 4.0F;
        float chipW = (WIDTH - 20.0F - gap * 2.0F) / SKIN_SOURCES.length;
        for (int i = 0; i < SKIN_SOURCES.length; i++) {
            float cx = x + 10.0F + i * (chipW + gap);
            boolean active = source == i;
            boolean hovered = inside(mouseX, mouseY, cx, chipsY, chipW, 18.0F);
            Render2D.drawRoundedRect(cx, chipsY, chipW, 18.0F, 3.0F,
                    ColorUtil.multiplyAlpha(active ? Theme.getAccentWithAlpha(70)
                            : (hovered ? 0xFF1A1D29 : 0xFF11131A), alpha));
            String label = Fonts.SF_MEDIUM.trimToWidth(SKIN_SOURCES[i], chipW - 6.0F, 7.5F);
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, label, cx + chipW / 2.0F, chipsY + 5.5F, 7.5F,
                    ColorUtil.multiplyAlpha(active ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
        }

        float fieldY = y + 58.0F;
        float fieldW = WIDTH - 20.0F;
        if (source == 2) {
            renderBrowser(x + 10.0F, browserTop(), fieldW, BROWSE_H, mouseX, mouseY, alpha);
            return;
        }

        Render2D.drawRoundedRect(x + 10.0F, fieldY, fieldW, FIELD_H, 3.0F,
                ColorUtil.multiplyAlpha(0xFF1B1F30, alpha));

        String display = input.isEmpty() ? (source == 0 ? "Ник" : "Ссылка на скин") : input;
        if ((System.currentTimeMillis() / 450) % 2 == 0) display = display + "|";
        String shown = Fonts.SF_MEDIUM.trimToWidth(display, fieldW - 10.0F, 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, shown, x + 15.0F, fieldY + 5.0F, 8.0F,
                ColorUtil.multiplyAlpha(input.isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT_MAIN, alpha));
        Fonts.drawString(Fonts.SF_MEDIUM, source == 0 ? "Enter — применить" : "Ссылка на картинку 64×64",
                x + 10.0F, fieldY + FIELD_H + 3.0F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
    }

    private void renderBrowser(float bx, float by, float bw, float bh, int mouseX, int mouseY, float alpha) {
        Render2D.drawRoundedRect(bx, by, bw, bh, 4.0F, ColorUtil.multiplyAlpha(0xFF10121A, alpha));
        String path = Fonts.SF_MEDIUM.trimToWidth(dir == null ? "" : dir.getAbsolutePath(), bw - 12.0F, 6.5F);
        Fonts.drawString(Fonts.SF_MEDIUM, path, bx + 6.0F, by + 5.0F, 6.5F,
                ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));

        float listTop = by + 16.0F;
        int visible = visibleRows();
        int maxScroll = Math.max(0, rows.size() - visible);
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        for (int i = 0; i < visible; i++) {
            int index = scroll + i;
            if (index >= rows.size()) break;
            File file = rows.get(index);
            float ry = listTop + i * ROW_H;
            boolean hovered = inside(mouseX, mouseY, bx + 4.0F, ry, bw - 8.0F, ROW_H - 1.0F);
            boolean chosen = pending != null && pending.equals(file);
            if (hovered || chosen) {
                Render2D.drawRoundedRect(bx + 4.0F, ry, bw - 8.0F, ROW_H - 1.0F, 2.5F,
                        ColorUtil.multiplyAlpha(chosen ? Theme.getAccentWithAlpha(80) : 0xFF1A1D29, alpha));
            }
            String label = Fonts.SF_MEDIUM.trimToWidth(rowName(file), bw - 20.0F, 7.5F);
            Fonts.drawString(Fonts.SF_MEDIUM, label, bx + 8.0F, ry + 3.0F, 7.5F,
                    ColorUtil.multiplyAlpha(chosen ? ColorUtil.WHITE
                            : (file.isDirectory() ? Theme.TEXT_MAIN : Theme.TEXT_MUTED), alpha));
        }

        if (rows.isEmpty()) {
            Fonts.drawString(Fonts.SF_MEDIUM, "Тут нет картинок", bx + 8.0F, listTop + 3.0F, 7.5F,
                    ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));
        }
    }

    private int visibleRows() {
        return Math.max(1, (int) ((BROWSE_H - 18.0F) / ROW_H));
    }

    private String rowName(File file) {
        if (dir != null && file.equals(dir.getParentFile())) return "..";
        String name = file.getName();
        return file.isDirectory() ? name + "/" : name;
    }

    private void selectImage(File file) {
        pending = file;
        pendingError = "";
        if (kind != Kind.SKIN) return;
        Thread thread = new Thread(() -> {
            try {
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(file);
                if (image == null) {
                    pendingError = "Не картинка";
                } else if (image.getWidth() != 64 || image.getHeight() != 64) {
                    pendingError = "Нужен скин 64×64";
                }
            } catch (Throwable ignored) {
                pendingError = "Не удалось прочитать";
            }
        }, "mentality-skin-size");
        thread.setDaemon(true);
        thread.start();
    }

    private void refresh() {
        rows.clear();
        if (dir == null) return;
        File parent = dir.getParentFile();
        if (parent != null) rows.add(parent);
        File[] files = dir.listFiles();
        if (files == null) return;

        List<File> dirs = new ArrayList<>();
        List<File> images = new ArrayList<>();
        for (File file : files) {
            if (file.isHidden()) continue;
            if (file.isDirectory()) {
                dirs.add(file);
            } else if (ImageFiles.isImage(file.getName())) {
                images.add(file);
            }
        }
        Comparator<File> byName = Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT));
        dirs.sort(byName);
        images.sort(byName);
        rows.addAll(dirs);
        rows.addAll(images);
        scroll = 0;
    }

    private boolean clickBrowser(double mouseX, double mouseY) {
        float bx = x + 10.0F;
        float by = browserTop();
        float listTop = by + 16.0F;
        int visible = visibleRows();
        for (int i = 0; i < visible; i++) {
            int index = scroll + i;
            if (index >= rows.size()) break;
            float ry = listTop + i * ROW_H;
            if (inside(mouseX, mouseY, bx + 4.0F, ry, WIDTH - 28.0F, ROW_H - 1.0F)) {
                File file = rows.get(index);
                if (file.isDirectory()) {
                    dir = file;
                    refresh();
                } else {
                    selectImage(file);
                }
                return true;
            }
        }
        return true;
    }

    private void drawButton(float bx, float by, float bw, float bh, String label, boolean accent,
                            boolean enabled, boolean hovered, float alpha) {
        int bg;
        if (accent) {
            bg = enabled ? Theme.getAccentWithAlpha(hovered ? 120 : 80) : 0xFF1A1C26;
        } else {
            bg = hovered ? 0xFF1E2130 : 0xFF15171F;
        }
        Render2D.drawRoundedRect(bx, by, bw, bh, 3.0F, ColorUtil.multiplyAlpha(bg, alpha));
        String text = Fonts.SF_MEDIUM.trimToWidth(label, bw - 6.0F, 8.0F);
        Fonts.drawString(Fonts.SF_MEDIUM, text,
                bx + (bw - Fonts.SF_MEDIUM.getWidth(text, 8.0F)) / 2.0F, by + bh / 2.0F - 4.0F, 8.0F,
                ColorUtil.multiplyAlpha(enabled ? ColorUtil.WHITE : Theme.TEXT_MUTED, alpha));
    }

    private boolean canAdd() {
        if (kind == Kind.CAPE) return pending != null;
        return source == 2 ? pending != null && pendingError.isEmpty() : !input.trim().isEmpty();
    }

    private void apply() {
        if (kind == Kind.CAPE) {
            File file = pending;
            if (file == null) return;
            CapeCosmetic cape = CapeCosmetic.INSTANCE;
            if (cape != null) {
                cape.add(file);
                cape.setMode(CapeCosmetic.CapeMode.CUSTOM);
            }
            close();
            return;
        }

        SkinCosmetic skin = SkinCosmetic.INSTANCE;
        if (skin == null) {
            close();
            return;
        }
        String value = input.trim();
        switch (source) {
            case 1 -> {
                if (value.isEmpty()) return;
                skin.applyLink(value);
            }
            case 2 -> {
                File file = pending;
                if (file == null) return;
                skin.applyFile(file);
            }
            default -> {
                if (value.isEmpty()) return;
                skin.applyNick(value);
            }
        }
        skin.savePreset();
        close();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return false;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

        float height = height();
        if (mouseX < x || mouseX > x + WIDTH || mouseY < y || mouseY > y + height) {
            close();
            return false;
        }

        if (kind == Kind.SKIN) {
            float chipsY = y + 34.0F;
            float gap = 4.0F;
            float chipW = (WIDTH - 20.0F - gap * 2.0F) / SKIN_SOURCES.length;
            for (int i = 0; i < SKIN_SOURCES.length; i++) {
                if (inside(mouseX, mouseY, x + 10.0F + i * (chipW + gap), chipsY, chipW, 18.0F)) {
                    source = i;
                    selectAll = false;
                    return true;
                }
            }
        }

        float btnY = y + height - BUTTON_H - 9.0F;
        float btnW = (WIDTH - 20.0F - 5.0F) / 2.0F;
        if (inside(mouseX, mouseY, x + 10.0F, btnY, btnW, BUTTON_H)) {
            if (canAdd()) apply();
            return true;
        }
        if (inside(mouseX, mouseY, x + 15.0F + btnW, btnY, btnW, BUTTON_H)) {
            close();
            return true;
        }

        if (kind == Kind.CAPE || source == 2) {
            return clickBrowser(mouseX, mouseY);
        }

        float fieldY = y + 58.0F;
        if (inside(mouseX, mouseY, x + 10.0F, fieldY, WIDTH - 20.0F, FIELD_H)) {
            selectAll = false;
            return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (closing) return true;
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (canAdd()) apply();
            return true;
        }
        if (kind == Kind.SKIN && source != 2) {
            boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 || (modifiers & GLFW.GLFW_MOD_SUPER) != 0;
            if (ctrl) {
                if (keyCode == GLFW.GLFW_KEY_A) {
                    selectAll = !input.isEmpty();
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_C) {
                    if (!input.isEmpty()) mc.keyboardHandler.setClipboard(input);
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_X) {
                    if (!input.isEmpty()) {
                        mc.keyboardHandler.setClipboard(input);
                        input = "";
                        selectAll = false;
                    }
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_V) {
                    String clipboard = mc.keyboardHandler.getClipboard();
                    if (clipboard != null && !clipboard.isEmpty()) {
                        String clean = clipboard.replaceAll("[\\r\\n]", "");
                        String next = selectAll ? clean : input + clean;
                        input = next.length() > INPUT_LIMIT ? next.substring(0, INPUT_LIMIT) : next;
                        selectAll = false;
                    }
                    return true;
                }
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
                if (selectAll) {
                    input = "";
                    selectAll = false;
                } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !input.isEmpty()) {
                    input = input.substring(0, input.length() - 1);
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT) {
                selectAll = false;
                return true;
            }
        }
        return true;
    }

    @Override
    public void charTyped(int codePoint) {
        if (kind != Kind.SKIN || source == 2) return;
        if (Character.isISOControl(codePoint)) return;
        if (selectAll) {
            input = String.valueOf((char) codePoint);
            selectAll = false;
            return;
        }
        if (input.length() < INPUT_LIMIT) {
            input += (char) codePoint;
        }
    }

    @Override
    public void handleScroll(double deltaY) {
        if (kind != Kind.CAPE && source != 2) return;
        int maxScroll = Math.max(0, rows.size() - visibleRows());
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(deltaY * 2.0)));
    }

    @Override
    public boolean isTyping() {
        return !closing && kind == Kind.SKIN && source != 2;
    }

    private static boolean inside(double mouseX, double mouseY, float ix, float iy, float iw, float ih) {
        return mouseX >= ix && mouseX <= ix + iw && mouseY >= iy && mouseY <= iy + ih;
    }
}
