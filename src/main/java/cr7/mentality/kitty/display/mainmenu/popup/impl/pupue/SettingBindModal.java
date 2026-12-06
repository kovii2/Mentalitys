package cr7.mentality.kitty.display.mainmenu.popup.impl.pupue;

import com.mojang.blaze3d.vertex.PoseStack;
import cr7.mentality.kitty.display.mainmenu.popup.AbstractModal;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.client.localization.Localization;
import cr7.mentality.auxiliary.client.persiki.KeyUtil;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.kitty.render.font.Fonts;
import cr7.mentality.kitty.render.font.IconUse;
import cr7.mentality.kitty.module.settings.BindMode;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingBind;
import cr7.mentality.kitty.module.settings.SettingBindUtil;
import cr7.mentality.kitty.module.settings.impl.BindSetting;

import java.util.ArrayList;
import java.util.List;


public class SettingBindModal extends AbstractModal {
    private static final float WIDTH = 118.0F;
    private static final float PAD = 6.0F;
    private static final float HEADER_H = 15.0F;
    private static final float ROW_H = 12.5F;
    private static final float FIELD_H = 15.0F;
    private static final float GAP = 4.0F;
    private static final float CHIP_H = 11.0F;
    private static final float BACK_SIZE = 8.5F;

    private final Setting<?> setting;
    private final List<String> values;
    private final List<float[]> valueChips = new ArrayList<>();
    private final List<float[]> modeChips = new ArrayList<>();
    private final List<float[]> entryRows = new ArrayList<>();

    private float x;
    private float y;
    private float panelH = 40.0F;
    private float fieldX;
    private float fieldY;
    private float fieldW;
    private float plusX;
    private float plusY;
    private float plusW;
    private float plusH;

    private boolean editing = true;
    private int editingIndex = -1;
    private int selectedValue;
    private BindMode selectedMode = BindMode.TOGGLE;
    private boolean listening;

    public SettingBindModal(Setting<?> setting, float spawnX, float spawnY, int editIndex) {
        super(0.16F);
        this.setting = setting;
        this.values = SettingBindUtil.valueNames(setting);
        this.x = spawnX;
        this.y = spawnY;
        if (editIndex >= 0 && setting.getBind().has(editIndex)) {
            SettingBind.Entry entry = setting.getBind().get(editIndex);
            this.editingIndex = editIndex;
            this.selectedValue = entry.getValue();
            this.selectedMode = entry.getMode();
        } else {
            this.selectedValue = SettingBindUtil.currentValue(setting);
            this.editing = setting.getBind().isEmpty();
            this.listening = this.editing;
        }
    }

    private int valueRowCount() {
        if (values.isEmpty()) return 0;
        float maxW = WIDTH - PAD * 2.0F;
        float cx = 0.0F;
        int rows = 1;
        for (String value : values) {
            float w = Fonts.SF_MEDIUM.getWidth(Localization.get(value), 7.5F) + 7.0F;
            if (cx + w > maxW && cx > 0.0F) {
                rows++;
                cx = 0.0F;
            }
            cx += w + 3.0F;
        }
        return rows;
    }

    private float editHeight() {
        float h = HEADER_H + FIELD_H + PAD + CHIP_H + GAP;
        int rows = valueRowCount();
        if (rows > 0) {
            h += rows * (CHIP_H + 2.0F) + GAP;
        }
        return h;
    }

    private float listHeight() {
        int count = setting.getBind().size();
        return HEADER_H + count * (ROW_H + 2.0F) + ROW_H + PAD;
    }

    private boolean inside(double mouseX, double mouseY) {
        return mouseX >= x && mouseX <= x + WIDTH && mouseY >= y && mouseY <= y + panelH;
    }

    private boolean backHovered(double mouseX, double mouseY) {
        return mouseX >= x + WIDTH - PAD - BACK_SIZE && mouseX <= x + WIDTH - PAD
                && mouseY >= y + 3.5F && mouseY <= y + 3.5F + BACK_SIZE;
    }

    @Override
    public void render(int mouseX, int mouseY, float screenWidth, float screenHeight, float alpha) {
        float progress = update();
        if (finished) return;

        float eased = (float) (1.0 - Math.pow(1.0 - progress, 3));
        panelH = editing ? editHeight() : listHeight();

        if (x + WIDTH > screenWidth - 8.0F) x = screenWidth - WIDTH - 8.0F;
        if (y + panelH > screenHeight - 8.0F) y = screenHeight - panelH - 8.0F;
        if (x < 8.0F) x = 8.0F;
        if (y < 8.0F) y = 8.0F;

        float effectiveAlpha = alpha * eased;
        float scale = 0.92F + (0.08F * eased);
        float centerX = x + (WIDTH / 2.0F);
        float centerY = y + (panelH / 2.0F);

        PoseStack pose = new PoseStack();
        pose.pushPose();
        pose.translate(centerX, centerY, 0.0F);
        pose.scale(scale, scale, 1.0F);
        pose.translate(-centerX, -centerY, 0.0F);

        Render2D.drawBlur(x, y, WIDTH, panelH, 10.0F, 10, ColorUtil.multiplyAlpha(0x600C0E14, effectiveAlpha), effectiveAlpha);
        Render2D.drawRoundedRect(x, y, WIDTH, panelH, 10.0F, ColorUtil.multiplyAlpha(0xC4141620, effectiveAlpha));

        String title = Localization.get(setting.getName());
        Fonts.drawString(Fonts.SF_MEDIUM, Fonts.SF_MEDIUM.trimToWidth(title, WIDTH - PAD * 2.0F - 14.0F, 7.5F),
                x + PAD + 1.0F, y + 4.5F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, effectiveAlpha));

        boolean backHover = backHovered(mouseX, mouseY);
        Fonts.drawIcon(IconUse.CROSS, x + WIDTH - PAD - BACK_SIZE, y + 3.5F, BACK_SIZE,
                ColorUtil.multiplyAlpha(backHover ? 0xFFFFFFFF : Theme.TEXT_MUTED, effectiveAlpha));
        Render2D.drawRect(x + 5.0F, y + HEADER_H - 2.0F, WIDTH - 10.0F, 0.5F,
                ColorUtil.multiplyAlpha(0x18FFFFFF, effectiveAlpha));

        if (editing) {
            renderEditor(mouseX, mouseY, effectiveAlpha);
        } else {
            renderList(mouseX, mouseY, effectiveAlpha);
        }

        pose.popPose();
    }

    private void renderEditor(int mouseX, int mouseY, float alpha) {
        valueChips.clear();
        modeChips.clear();
        float top = y + HEADER_H;
        int accent = Theme.getAccentColor();

        if (!values.isEmpty()) {
            float maxW = WIDTH - PAD * 2.0F;
            float cx = x + PAD;
            float cy = top;
            for (int i = 0; i < values.size(); i++) {
                String label = Localization.get(values.get(i));
                float w = Fonts.SF_MEDIUM.getWidth(label, 7.5F) + 7.0F;
                if (cx + w > x + PAD + maxW && cx > x + PAD) {
                    cx = x + PAD;
                    cy += CHIP_H + 2.0F;
                }
                boolean selected = i == selectedValue;
                boolean hovered = isHovered(mouseX, mouseY, cx, cy, w, CHIP_H);
                int bg = selected ? accent : (hovered ? 0xFF232634 : 0x351C1F2E);
                Render2D.drawRoundedRect(cx, cy, w, CHIP_H, 2.5F, ColorUtil.multiplyAlpha(bg, alpha));
                Fonts.drawString(Fonts.SF_MEDIUM, label, cx + 3.5F, cy + 1.8F, 7.5F,
                        ColorUtil.multiplyAlpha(selected ? 0xFFFFFFFF : Theme.TEXT_MUTED, alpha));
                valueChips.add(new float[]{cx, cy, w, CHIP_H, i});
                cx += w + 3.0F;
            }
            top = cy + CHIP_H + GAP;
        }

        float modeW = (WIDTH - PAD * 2.0F - 3.0F) / 2.0F;
        BindMode[] modes = {BindMode.TOGGLE, BindMode.HOLD};
        for (int i = 0; i < modes.length; i++) {
            BindMode mode = modes[i];
            float mx = x + PAD + i * (modeW + 3.0F);
            boolean selected = selectedMode == mode;
            boolean hovered = isHovered(mouseX, mouseY, mx, top, modeW, CHIP_H);
            int bg = selected ? accent : (hovered ? 0xFF232634 : 0x351C1F2E);
            Render2D.drawRoundedRect(mx, top, modeW, CHIP_H, 2.5F, ColorUtil.multiplyAlpha(bg, alpha));
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, mode.displayName(), mx + (modeW / 2.0F), top + 1.8F, 7.5F,
                    ColorUtil.multiplyAlpha(selected ? 0xFFFFFFFF : Theme.TEXT_MUTED, alpha));
            modeChips.add(new float[]{mx, top, modeW, CHIP_H, i});
        }
        top += CHIP_H + GAP;

        fieldX = x + PAD;
        fieldY = top;
        fieldW = WIDTH - PAD * 2.0F;

        boolean fieldHover = isHovered(mouseX, mouseY, fieldX, fieldY, fieldW, FIELD_H);
        int fieldBg = listening ? ColorUtil.withAlpha(accent, 70) : (fieldHover ? 0xFF232634 : 0xFF1C1E26);
        Render2D.drawRoundedRect(fieldX, fieldY, fieldW, FIELD_H, 3.0F, ColorUtil.multiplyAlpha(fieldBg, alpha));
        if (listening) {
            Render2D.drawRoundedOutline(fieldX, fieldY, fieldW, FIELD_H, 3.0F, 1.0F,
                    ColorUtil.multiplyAlpha(accent, alpha * 0.8F));
        }

        String text;
        if (listening) {
            int dots = (int) ((System.currentTimeMillis() / 220L) % 3L) + 1;
            text = ".".repeat(dots);
        } else if (editingIndex >= 0 && setting.getBind().has(editingIndex)) {
            text = KeyUtil.getKeyName(setting.getBind().get(editingIndex).getCode());
        } else {
            text = "NONE";
        }

        int textColor = listening || (editingIndex >= 0 && setting.getBind().has(editingIndex)) ? 0xFFFFFFFF : Theme.TEXT_MUTED;
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, text, fieldX + (fieldW / 2.0F), fieldY + 3.2F, 8.0F,
                ColorUtil.multiplyAlpha(textColor, alpha));
    }

    private void renderList(int mouseX, int mouseY, float alpha) {
        entryRows.clear();
        List<SettingBind.Entry> entries = setting.getBind().getEntries();
        int accent = Theme.getAccentColor();
        float top = y + HEADER_H;
        float rowW = WIDTH - PAD * 2.0F;

        for (int i = 0; i < entries.size(); i++) {
            SettingBind.Entry entry = entries.get(i);
            boolean hovered = isHovered(mouseX, mouseY, x + PAD, top, rowW, ROW_H);
            Render2D.drawRoundedRect(x + PAD, top, rowW, ROW_H, 2.5F,
                    ColorUtil.multiplyAlpha(hovered ? 0xFF232634 : 0x601C1E26, alpha));

            String key = KeyUtil.getKeyName(entry.getCode());
            float keyW = Fonts.SF_MEDIUM.getWidth(key, 7.5F) + 8.0F;
            float keyX = x + WIDTH - PAD - keyW - 2.0F;
            Render2D.drawRoundedRect(keyX, top + 1.5F, keyW, ROW_H - 3.0F, 2.0F,
                    ColorUtil.multiplyAlpha(accent, alpha));
            Fonts.drawCenteredString(Fonts.SF_MEDIUM, key, keyX + (keyW / 2.0F), top + 1.8F, 7.5F,
                    ColorUtil.multiplyAlpha(0xFFFFFFFF, alpha));

            String modeLabel = entry.getMode().displayName();
            float modeW = Fonts.SF_MEDIUM.getWidth(modeLabel, 6.5F);
            float modeX = keyX - modeW - 4.0F;
            Fonts.drawString(Fonts.SF_MEDIUM, modeLabel, modeX, top + 2.8F, 6.5F,
                    ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, alpha));

            String value = SettingBindUtil.valueLabel(setting, entry.getValue());
            String label = value.isEmpty() ? Localization.get(setting.getName()) : value;
            float maxW = Math.max(6.0F, (modeX - 4.0F) - (x + PAD + 4.0F));
            Fonts.drawString(Fonts.SF_MEDIUM, Fonts.SF_MEDIUM.trimToWidth(label, maxW, 7.5F),
                    x + PAD + 4.0F, top + 2.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MAIN, alpha));

            entryRows.add(new float[]{x + PAD, top, rowW, ROW_H, i});
            top += ROW_H + 2.0F;
        }

        plusX = x + PAD;
        plusY = top;
        plusW = rowW;
        plusH = ROW_H;

        boolean hovered = isHovered(mouseX, mouseY, plusX, plusY, plusW, plusH);
        Render2D.drawRoundedRect(plusX, plusY, plusW, plusH, 2.5F,
                ColorUtil.multiplyAlpha(hovered ? accent : 0x401C1E26, alpha));
        Fonts.drawCenteredString(Fonts.SF_MEDIUM, "+", plusX + (plusW / 2.0F), plusY + 1.3F, 10.0F,
                ColorUtil.multiplyAlpha(hovered ? 0xFFFFFFFF : Theme.TEXT_MUTED, alpha));
    }

    private boolean isHovered(double mouseX, double mouseY, float x, float y, float width, float height) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return false;

        if (!inside(mouseX, mouseY)) {
            closing = true;
            return false;
        }

        if (backHovered(mouseX, mouseY)) {
            if (editing) {
                listening = false;
                if (setting.getBind().isEmpty()) {
                    closing = true;
                } else {
                    editing = false;
                }
            } else {
                closing = true;
            }
            return true;
        }

        if (editing) {
            for (float[] chip : valueChips) {
                if (isHovered(mouseX, mouseY, chip[0], chip[1], chip[2], chip[3])) {
                    selectedValue = (int) chip[4];
                    persistEdit();
                    return true;
                }
            }

            for (float[] chip : modeChips) {
                if (isHovered(mouseX, mouseY, chip[0], chip[1], chip[2], chip[3])) {
                    selectedMode = (int) chip[4] == 0 ? BindMode.TOGGLE : BindMode.HOLD;
                    persistEdit();
                    return true;
                }
            }

            if (isHovered(mouseX, mouseY, fieldX, fieldY, fieldW, FIELD_H)) {
                if (listening) {
                    commit(BindSetting.mouse(button));
                } else if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    listening = true;
                }
                return true;
            }
            return true;
        }

        for (float[] row : entryRows) {
            if (isHovered(mouseX, mouseY, row[0], row[1], row[2], row[3])) {
                int index = (int) row[4];
                SettingBind.Entry entry = setting.getBind().get(index);
                if (button == 1) {
                    setting.getBind().remove(index);
                } else {
                    editing = true;
                    editingIndex = index;
                    selectedValue = entry != null ? entry.getValue() : selectedValue;
                    selectedMode = entry != null ? entry.getMode() : BindMode.TOGGLE;
                    listening = false;
                }
                return true;
            }
        }

        if (isHovered(mouseX, mouseY, plusX, plusY, plusW, plusH)) {
            editing = true;
            editingIndex = -1;
            selectedValue = SettingBindUtil.currentValue(setting);
            selectedMode = BindMode.TOGGLE;
            listening = true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (listening) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                listening = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (editingIndex >= 0 && setting.getBind().has(editingIndex)) {
                    setting.getBind().remove(editingIndex);
                }
                editingIndex = -1;
                listening = false;
                editing = !setting.getBind().isEmpty();
                return true;
            }
            commit(keyCode);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void persistEdit() {
        if (editingIndex < 0) return;
        SettingBind bind = setting.getBind();
        SettingBind.Entry entry = bind.get(editingIndex);
        if (entry == null) return;
        bind.set(editingIndex, entry.getCode(), selectedValue, selectedMode);
    }

    private void commit(int code) {
        if (!BindSetting.isValidKey(code)) {
            listening = false;
            return;
        }
        SettingBind bind = setting.getBind();
        if (editingIndex >= 0 && bind.has(editingIndex)) {
            bind.set(editingIndex, code, selectedValue, selectedMode);
        } else {
            bind.add(code, selectedValue, selectedMode);
        }
        editingIndex = -1;
        listening = false;
        editing = false;
    }
}
