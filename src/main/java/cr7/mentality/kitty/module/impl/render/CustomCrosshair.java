package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.Client;
import cr7.mentality.kitty.render.sys2d.Render2D;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.display.mainmenu.popup.impl.module.CrosshairEditorModal;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.ButtonSetting;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.TextSetting;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.util.Arrays;
import java.util.Base64;


public final class CustomCrosshair extends Module {
    public static CustomCrosshair INSTANCE;

    public static final int GRID = 16;
    public static final int CELLS = GRID * GRID;
    public static final String STATIC = "Статичный";
    public static final String DYNAMIC = "Динамический";

    public final ModeSetting colorMode = mode("Цвета", "Общий", "Общий", "Разный").visible(() -> false);
    public final ColorSetting commonColor = color("Цвет", 0xFFFFFFFF).visible(() -> false);
    public final ColorSetting brushColor = color("Цвет кисти", 0xFFFF5555).visible(() -> false);
    public final SliderSetting size = slider("Размер", 16.0F, 4.0F, 32.0F, 1.0F).visible(() -> false);
    public final ModeSetting crosshairMode = mode("Тип", STATIC, STATIC, DYNAMIC).visible(() -> false);
    public final ButtonSetting editor = button("Редактор прицела",
            () -> PanelRefractions.openModal(new CrosshairEditorModal(this)));
    private final TextSetting saved = text("Прицел", "").visible(() -> false);

    private final int[] pixels = new int[CELLS];
    private final float[] cellXs = new float[CELLS];
    private final float[] cellYs = new float[CELLS];
    private final int[] cellColors = new int[CELLS];
    private String synced;

    private float spread;
    private long lastNanos;

    public CustomCrosshair() {
        super("CustomCrosshair", "Свой прицел из пикселей", Category.RENDER);sub("Display");
        INSTANCE = this;
    }

    public int activeColor() {
        return colorMode.is("Разный") ? brushColor.getValue() : commonColor.getValue();
    }

    public static File presetFolder() {
        File dir = new File(Client.dir.toFile(), "crosshairs");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    public int[] pixels() {
        String raw = saved.getValue();
        if (raw == null) raw = "";
        if (!raw.equals(synced)) {
            decode(raw);
            synced = raw;
        }
        return pixels;
    }

    public boolean hasPixels() {
        for (int color : pixels()) {
            if ((color >>> 24) != 0) return true;
        }
        return false;
    }

    public void setPixels(int[] source) {
        Arrays.fill(pixels, 0);
        if (source != null) {
            System.arraycopy(source, 0, pixels, 0, Math.min(pixels.length, source.length));
        }
        store();
    }

    public void setPixel(int index, int color) {
        if (index < 0 || index >= pixels.length) return;
        pixels[index] = color;
        store();
    }

    public void clear() {
        Arrays.fill(pixels, 0);
        store();
    }

    private void store() {
        String encoded = encode(pixels);
        saved.setValue(encoded);
        synced = encoded;
    }

    private static String encode(int[] px) {
        byte[] bytes = new byte[px.length * 4];
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            bytes[i * 4] = (byte) (c >>> 24);
            bytes[i * 4 + 1] = (byte) (c >>> 16);
            bytes[i * 4 + 2] = (byte) (c >>> 8);
            bytes[i * 4 + 3] = (byte) c;
        }
        return Base64.getEncoder().encodeToString(bytes);
    }

    private void decode(String raw) {
        Arrays.fill(pixels, 0);
        if (raw == null || raw.isEmpty()) return;
        try {
            byte[] bytes = Base64.getDecoder().decode(raw);
            int count = Math.min(pixels.length, bytes.length / 4);
            for (int i = 0; i < count; i++) {
                int o = i * 4;
                pixels[i] = ((bytes[o] & 0xFF) << 24)
                        | ((bytes[o + 1] & 0xFF) << 16)
                        | ((bytes[o + 2] & 0xFF) << 8)
                        | (bytes[o + 3] & 0xFF);
            }
        } catch (IllegalArgumentException ignored) {
            Arrays.fill(pixels, 0);
        }
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        if (!isEnabled()) return;
        Minecraft mc = event.getClient();
        if (mc == null || mc.level == null || mc.player == null) return;
        if (event.getGuiGraphicsExtractor() == null) return;
        if (mc.gui != null && mc.gui.screen() != null) return;
        if (mc.player.isSpectator()) return;

        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1.0e9F);
        lastNanos = now;

        float target = 0.0F;
        if (crosshairMode.is(DYNAMIC)) {
            float partial = event.getDeltaTracker() != null
                    ? event.getDeltaTracker().getGameTimeDeltaPartialTick(false)
                    : 1.0F;
            float ready = Math.max(0.0F, Math.min(1.0F, mc.player.getAttackStrengthScale(partial)));
            target = 1.0F - ready;
        }
        float ease = 1.0F - (float) Math.exp(-dt * 14.0F);
        spread += (target - spread) * (target > spread ? 1.0F : ease);

        float side = size.getValue();
        float cell = side / GRID;
        float gap = spread * side * 0.22F;
        float startX = Math.round((mc.getWindow().getGuiScaledWidth() - side) / 2.0F);
        float startY = Math.round((mc.getWindow().getGuiScaledHeight() - side) / 2.0F);

        int[] px = pixels();
        float centerX = startX + side / 2.0F;
        float centerY = startY + side / 2.0F;
        int count = 0;
        for (int row = 0; row < GRID; row++) {
            for (int col = 0; col < GRID; col++) {
                int color = px[row * GRID + col];
                if ((color >>> 24) == 0) continue;

                float pxCenterX = startX + (col + 0.5F) * cell;
                float pxCenterY = startY + (row + 0.5F) * cell;
                float dx = pxCenterX - centerX;
                float dy = pxCenterY - centerY;
                float length = (float) Math.sqrt(dx * dx + dy * dy);
                float distance = length / cell;
                float shift = Math.max(0.0F, Math.min(1.0F, (distance - 0.75F) / 0.75F));
                float factor = (length < 0.001F ? 0.0F : gap * shift) / Math.max(length, 0.001F);
                float offX = dx * factor;
                float offY = dy * factor;

                cellXs[count] = pxCenterX - cell / 2.0F + offX;
                cellYs[count] = pxCenterY - cell / 2.0F + offY;
                cellColors[count] = color;
                count++;
            }
        }

        if (count == 0) return;

        float pad = gap + cell * 2.0F;
        Render2D.drawCells(cellXs, cellYs, cellColors, count, cell + 0.1F,
                startX - pad, startY - pad, side + pad * 2.0F, side + pad * 2.0F);
    }
}
