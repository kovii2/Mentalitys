package cr7.mentality.kitty.display.hud.impl;

import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import net.minecraft.util.Mth;
import cr7.mentality.Client;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.auxiliary.math.Animation;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.Setting;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

public final class ArrayListHud extends HudElement implements IMinecraft {

    private final ModeSetting shadowMode = mode("Shadow", "Theme", "Off", "Soft", "Theme", "Glow");
    private final ModeSetting roundMode = mode("Corners", "Smooth", "Smooth", "Bars", "Sharp");
    private final ModeSetting suffixMode = mode("Suffix", "Simple", "None", "Simple", "Brackets");
    private final CheckBox showLeftBar = checkbox("Side Bar", true);

    private final CheckBox combatCategory = checkbox("Combat", true);
    private final CheckBox movementCategory = checkbox("Movement", true);
    private final CheckBox renderCategory = checkbox("Render", true);
    private final CheckBox utility = checkbox("util", true);

    private static final float ROW_H = 13.0F;
    private static final float PADDING_LEFT = 4.5F;
    private static final float PADDING_RIGHT = 5.0F;
    private static final float FONT_SIZE = 7.2F;
    private static final float CORNER_RADIUS = 3.5F;

    private static final class ModuleDisplay {
        final Module module;
        final Animation anim = new Animation(0.0F, 0.22F);
        float currentY = 0.0F;
        float targetY = 0.0F;
        float currentW = 35.0F;
        float targetW = 35.0F;
        float suffixWidth = 0.0F;
        String cachedSuffix = "";
        boolean removed = false;

        ModuleDisplay(Module module) {
            this.module = module;
            this.anim.setValue(0.0F);
            this.anim.setTarget(1.0F);
        }
    }

    private static final class RowPos {
        ModuleDisplay display;
        float rx, ry, rw, rh;
        float alpha;
    }

    private final List<ModuleDisplay> displays = new ArrayList<>();
    private final List<RowPos> rows = new ArrayList<>();
    private final float[] rowRadii = new float[4];
    private final java.util.Map<String, Float> widthCache = new java.util.HashMap<>();
    private final Animation openAnim = new Animation(0.0F, 0.22F);

    private long suffixRefreshedAt = 0L;

    public ArrayListHud() {
        super("arraylist", "ArrayList", 6.0F, 40.0F, 70.0F, 120.0F);
    }

    private int getThemeShadowColor(float alphaMult) {
        int accent = Theme.getAccentColor();
        return switch (shadowMode.get()) {
            case "Soft" -> ColorUtil.withAlpha(Theme.SHADOW, (int) (55 * alphaMult));
            case "Theme" -> ColorUtil.withAlpha(accent, (int) (95 * alphaMult));
            case "Glow" -> ColorUtil.withAlpha(accent, (int) (150 * alphaMult));
            default -> 0;
        };
    }

    private float getShadowRadius() {
        return switch (shadowMode.get()) {
            case "Soft" -> 4.5F;
            case "Theme" -> 7.0F;
            case "Glow" -> 10.0F;
            default -> 0.0F;
        };
    }

    private boolean isCategoryVisible(Category cat) {
        return switch (cat) {
            case COMBAT -> combatCategory.get();
            case MOVEMENT -> movementCategory.get();
            case RENDER -> renderCategory.get();
            case UTILITY -> utility.get();
            case COSMETICS -> false;
        };
    }

    private int lerpColor(int c1, int c2, float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        int a1 = ColorUtil.alpha(c1), r1 = ColorUtil.red(c1), g1 = ColorUtil.green(c1), b1 = ColorUtil.blue(c1);
        int a2 = ColorUtil.alpha(c2), r2 = ColorUtil.red(c2), g2 = ColorUtil.green(c2), b2 = ColorUtil.blue(c2);
        int a = (int) (a1 + (a2 - a1) * t);
        int r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t);
        int b = (int) (b1 + (b2 - b1) * t);
        return ColorUtil.rgba(r, g, b, a);
    }

    @Override
    public boolean shouldRender() {
        if (!enabled) return false;
        boolean inEdit = HudManager.getInstance().isDraggableScreenOpen();
        return inEdit || hasActiveDisplays() || openAnim.getValue() > 0.01F;
    }

    private boolean hasActiveDisplays() {
        for (ModuleDisplay d : displays) {
            if (!d.removed || d.anim.getValue() > 0.01F) return true;
        }
        return false;
    }

    @Override
    public void draw(Render2DEvent event) {
        updateDisplays();

        boolean inEdit = HudManager.getInstance().isDraggableScreenOpen();
        if (displays.isEmpty() && inEdit) {
            createDemoDisplays();
        }

        Iterator<ModuleDisplay> it = displays.iterator();
        while (it.hasNext()) {
            ModuleDisplay d = it.next();
            d.anim.update();
            if (d.removed && d.anim.getValue() <= 0.005F) {
                it.remove();
            }
        }

        boolean hasVisible = hasActiveDisplays();
        openAnim.setTarget(hasVisible ? 1.0F : 0.0F);
        openAnim.update();

        float hudAlpha = openAnim.getValue();
        if (hudAlpha <= 0.001F) return;

        float maxContainerW = 35.0F;
        for (ModuleDisplay d : displays) {
            float nameW = textWidth(d.module.getName());
            float sufW = d.suffixWidth;
            float targetRowW = (showLeftBar.get() ? 2.5F : 0.0F) + PADDING_LEFT + nameW + sufW + PADDING_RIGHT;
            d.targetW = targetRowW;
            d.currentW = Mth.lerp(0.22F, d.currentW, targetRowW);

            if (d.anim.getValue() > 0.005F && targetRowW > maxContainerW) {
                maxContainerW = targetRowW;
            }
        }

        displays.sort((a, b) -> Float.compare(b.targetW, a.targetW));

        float x = getX();
        float y = getY();
        float screenW = mc.getWindow().getGuiScaledWidth();
        float screenH = mc.getWindow().getGuiScaledHeight();

        boolean rightSide = (x + (maxContainerW / 2.0F)) > (screenW / 2.0F);

        int rowCount = 0;
        float cursorY = y;
        float gap = roundMode.is("Bars") ? 2.0F : 0.0F;

        for (ModuleDisplay d : displays) {
            float prog = d.anim.getValue();
            if (prog <= 0.005F) continue;

            d.targetY = cursorY;
            if (d.currentY == 0.0F) d.currentY = d.targetY;
            d.currentY = Mth.lerp(0.24F, d.currentY, d.targetY);

            float slotH = ROW_H * prog;
            float rowW = d.currentW;

            float rowX;
            if (rightSide) {
                float slideOffset = (1.0F - prog) * 12.0F;
                rowX = (x + maxContainerW) - rowW + slideOffset;
            } else {
                float slideOffset = -(1.0F - prog) * 12.0F;
                rowX = x + slideOffset;
            }

            RowPos rp = rowAt(rowCount++);
            rp.display = d;
            rp.rx = rowX;
            rp.ry = d.currentY;
            rp.rw = rowW;
            rp.rh = slotH;
            rp.alpha = hudAlpha * (prog * prog);

            cursorY += (slotH + gap);
        }

        if (rowCount == 0) return;

        float totalH = cursorY - y;
        draggable.setSize(maxContainerW, Math.max(ROW_H, totalH), screenW, screenH);

        int themeAccent = Theme.getAccentColor();

        float listStartY = rows.get(0).ry;
        float listEndY = rows.get(rowCount - 1).ry + rows.get(rowCount - 1).rh;
        float listTotalH = Math.max(1.0F, listEndY - listStartY);

        int globalBgTop = getThemeBgTop();
        int globalBgBottom = getThemeBgBottom();
        if (!shadowMode.is("Off")) {
            for (int i = 0; i < rowCount; i++) {
                RowPos r = rows.get(i);
                float[] rad = rowRadii(i, rowCount, rightSide);
                Render2D.drawRoundedRectComplex(
                        r.rx, r.ry, r.rw, r.rh,
                        rad[0], rad[1], rad[2], rad[3],
                        0, 0, 0, 0,
                        0.0F, 0,
                        getShadowRadius(), getThemeShadowColor(r.alpha), true
                );
            }
        }
        for (int i = 0; i < rowCount; i++) {
            RowPos r = rows.get(i);
            float blurRad = roundMode.is("Bars") ? CORNER_RADIUS : 0.0F;
            Render2D.drawBlur(r.rx, r.ry, r.rw, r.rh, blurRad, 16.0F, ColorUtil.multiplyAlpha(Theme.BG_COLOR, 0.45F), r.alpha);
        }

        for (int i = 0; i < rowCount; i++) {
            RowPos r = rows.get(i);
            float[] rad = rowRadii(i, rowCount, rightSide);

            float tTop = (r.ry - listStartY) / listTotalH;
            float tBottom = (r.ry + r.rh - listStartY) / listTotalH;

            int rowTopCol = lerpColor(globalBgTop, globalBgBottom, tTop);
            int rowBottomCol = lerpColor(globalBgTop, globalBgBottom, tBottom);

            Render2D.drawRoundedRectComplex(
                    r.rx, r.ry, r.rw, r.rh,
                    rad[0], rad[1], rad[2], rad[3],
                    rowTopCol, rowTopCol, rowBottomCol, rowBottomCol,
                    0.0F, 0,
                    0.0F, 0, false
            );
        }

        if (showLeftBar.get()) {
            RowPos first = rows.get(0);
            RowPos last = rows.get(rowCount - 1);
            float spineTop = first.ry;
            float spineBottom = last.ry + last.rh;
            float spineH = Math.max(1.0F, spineBottom - spineTop);

            float waveOffset = (spineTop * 0.04F) - (System.currentTimeMillis() / 420.0F);
            float wave = (float) (Math.sin(waveOffset) * 0.5D + 0.5D);
            int barColor = ColorUtil.lerp(themeAccent, ColorUtil.WHITE, wave * 0.35F);

            if (rightSide) {
                float barX = (x + maxContainerW) - 1.5F;
                Render2D.drawRoundedRect(barX, spineTop + 0.5F, 1.5F, spineH - 1.0F, 0.75F, ColorUtil.multiplyAlpha(barColor, hudAlpha));
            } else {
                Render2D.drawRoundedRect(x, spineTop + 0.5F, 1.5F, spineH - 1.0F, 0.75F, ColorUtil.multiplyAlpha(barColor, hudAlpha));
            }
        }

        int index = 0;
        for (int i = 0; i < rowCount; i++) {
            RowPos r = rows.get(i);
            if (r.display.anim.getValue() <= 0.15F) continue;

            float textX = r.rx + (rightSide ? PADDING_LEFT : (showLeftBar.get() ? 2.5F : 0.0F) + PADDING_LEFT);
            float textY = r.ry + (r.rh / 2.0F) - 2.8F;

            float textWave = (float) (Math.sin((System.currentTimeMillis() / 420.0D) + (index * 0.16D)) * 0.5D + 0.5D);
            int lightAccent = ColorUtil.interpolateColor(themeAccent, ColorUtil.WHITE, 0.40F);
            int nameColor = ColorUtil.lerp(themeAccent, lightAccent, textWave);

            Fonts.drawString(Fonts.SF_MEDIUM, r.display.module.getName(), textX, textY, FONT_SIZE, ColorUtil.multiplyAlpha(nameColor, r.alpha));

            if (!r.display.cachedSuffix.isEmpty()) {
                float nameW = textWidth(r.display.module.getName());
                float sufX = textX + nameW + 2.5F;
                Fonts.drawString(Fonts.SF_MEDIUM, r.display.cachedSuffix, sufX, textY, FONT_SIZE, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, r.alpha));
            }

            index++;
        }
    }

    private RowPos rowAt(int index) {
        while (rows.size() <= index) {
            rows.add(new RowPos());
        }
        return rows.get(index);
    }

    private float textWidth(String text) {
        if (text == null || text.isEmpty()) return 0.0F;
        Float cached = widthCache.get(text);
        if (cached != null) return cached;
        float width = Fonts.SF_MEDIUM.getWidth(text, FONT_SIZE);
        if (widthCache.size() > 512) widthCache.clear();
        widthCache.put(text, width);
        return width;
    }

    private float[] rowRadii(int i, int count, boolean rightSide) {
        this.rowRadii[0] = 0.0F;
        this.rowRadii[1] = 0.0F;
        this.rowRadii[2] = 0.0F;
        this.rowRadii[3] = 0.0F;

        if (roundMode.is("Sharp")) {
            return this.rowRadii;
        }

        if (roundMode.is("Bars")) {
            this.rowRadii[0] = CORNER_RADIUS;
            this.rowRadii[1] = CORNER_RADIUS;
            this.rowRadii[2] = CORNER_RADIUS;
            this.rowRadii[3] = CORNER_RADIUS;
            return this.rowRadii;
        }

        RowPos cur = this.rows.get(i);
        RowPos prev = (i > 0) ? this.rows.get(i - 1) : null;
        RowPos next = (i < count - 1) ? this.rows.get(i + 1) : null;

        float rTL = 0.0F, rTR = 0.0F, rBR = 0.0F, rBL = 0.0F;

        if (!rightSide) {
            if (i == 0) rTL = CORNER_RADIUS;
            if (i == count - 1) rBL = CORNER_RADIUS;

            if (prev == null || cur.rw > prev.rw + 0.5F) {
                rTR = CORNER_RADIUS;
            }
            if (next == null || cur.rw > next.rw + 0.5F) {
                rBR = CORNER_RADIUS;
            }
        } else {
            if (i == 0) rTR = CORNER_RADIUS;
            if (i == count - 1) rBR = CORNER_RADIUS;

            if (prev == null || cur.rw > prev.rw + 0.5F) {
                rTL = CORNER_RADIUS;
            }
            if (next == null || cur.rw > next.rw + 0.5F) {
                rBL = CORNER_RADIUS;
            }
        }

        this.rowRadii[0] = rTL;
        this.rowRadii[1] = rTR;
        this.rowRadii[2] = rBR;
        this.rowRadii[3] = rBL;
        return this.rowRadii;
    }

    private void updateDisplays() {
        if (Client.INSTANCE == null || Client.INSTANCE.moduleManager == null) return;

        long now = System.currentTimeMillis();
        boolean refreshSuffix = now - suffixRefreshedAt >= 500L;
        if (refreshSuffix) suffixRefreshedAt = now;

        for (ModuleDisplay d : displays) {
            d.removed = true;
            d.anim.setTarget(0.0F);
        }

        for (Module m : Client.INSTANCE.moduleManager.getModules()) {
            if (!m.isEnabled()) continue;
            if (!isCategoryVisible(m.getCategory())) continue;

            ModuleDisplay display = getOrCreateDisplay(m);
            display.removed = false;
            display.anim.setTarget(1.0F);
            if (refreshSuffix) {
                applySuffix(display, m);
            }
        }
    }

    private void applySuffix(ModuleDisplay display, Module module) {
        String suffix = resolveModuleSuffix(module);
        if (suffix.equals(display.cachedSuffix)) return;
        display.cachedSuffix = suffix;
        display.suffixWidth = suffix.isEmpty() ? 0.0F : textWidth(" " + suffix);
    }

    private ModuleDisplay getOrCreateDisplay(Module m) {
        for (ModuleDisplay d : displays) {
            if (d.module == m) return d;
        }
        ModuleDisplay created = new ModuleDisplay(m);
        displays.add(created);
        applySuffix(created, m);
        return created;
    }

    private String resolveModuleSuffix(Module module) {
        if (suffixMode.is("None")) return "";

        String raw = null;
        String[] priorityNames = {
                "mode", "type", "method", "pattern", "rotation", "rotations",
                "priority", "target", "sort", "switch", "режим", "тип", "вид"
        };

        for (String prio : priorityNames) {
            for (Setting<?> s : module.getSettings()) {
                if (s.getName().equalsIgnoreCase(prio)) {
                    String val = extractSettingString(s);
                    if (!val.isEmpty()) { raw = val; break; }
                }
            }
            if (raw != null) break;
        }

        if (raw == null) {
            for (Setting<?> s : module.getSettings()) {
                String sName = s.getName().toLowerCase();
                if (sName.contains("mode") || sName.contains("type") || sName.contains("режим")) {
                    String val = extractSettingString(s);
                    if (!val.isEmpty()) { raw = val; break; }
                }
            }
        }

        if (raw == null) {
            for (Setting<?> s : module.getSettings()) {
                Object val = s.getValue();
                if (val instanceof Enum<?> e) {
                    raw = e.name();
                    break;
                }
            }
        }

        if (raw == null || raw.isEmpty()) return "";
        return suffixMode.is("Brackets") ? "[" + raw + "]" : raw;
    }

    private String extractSettingString(Setting<?> s) {
        if (s == null) return "";

        try {
            Method m = s.getClass().getMethod("getDisplayValue");
            Object res = m.invoke(s);
            if (res != null) {
                String str = res.toString();
                if (!str.isEmpty() && !str.contains("@")) return str;
            }
        } catch (Exception ignored) {}

        Object val = s.getValue();
        if (val == null) return "";
        if (val instanceof String str) return str;
        if (val instanceof Enum<?> e) return e.name();

        Class<?> clazz = val.getClass();
        for (String methodName : new String[]{"getName", "getDisplayName", "name", "getTitle", "getLabel"}) {
            try {
                Method m = clazz.getMethod(methodName);
                Object res = m.invoke(val);
                if (res != null) {
                    String str = res.toString();
                    if (!str.isEmpty() && !str.contains("@")) return str;
                }
            } catch (Exception ignored) {}
        }

        try {
            Field f = clazz.getDeclaredField("name");
            f.setAccessible(true);
            Object res = f.get(val);
            if (res != null) {
                String str = res.toString();
                if (!str.isEmpty() && !str.contains("@")) return str;
            }
        } catch (Exception ignored) {}

        String str = val.toString();
        if (str.contains("@") || str.contains(".")) {
            String simple = clazz.getSimpleName();
            if (simple.isEmpty()) {
                String full = clazz.getName();
                simple = full.substring(full.lastIndexOf('.') + 1);
            }
            if (simple.contains("$")) {
                simple = simple.substring(simple.lastIndexOf('$') + 1);
            }
            if (simple.endsWith("Mode")) simple = simple.substring(0, simple.length() - 4);
            return simple;
        }

        return str;
    }

    private void createDemoDisplays() {
        String[][] demo = {
                {"KillAura", "Single", "COMBAT"},
                {"CrystalOptimizer", "Choice 1", "COMBAT"},
                {"NoFriendDamage", "", "COMBAT"},
                {"TargetStrafe", "Strict", "MOVEMENT"},
                {"InventoryMove", "", "MOVEMENT"},
                {"AutoSprint", "Legit", "MOVEMENT"},
                {"NoSlow", "Grim", "MOVEMENT"},
                {"ElytraBooster", "Firework", "MOVEMENT"},
                {"BetterMinecraft", "", "RENDER"},
                {"NameProtect", "", "RENDER"},
                {"AutoTotem", "", "PLAYER"},
                {"AutoTool", "", "PLAYER"},
                {"AutoTpaccept", "", "MISC"},
                {"Discord RPC", "", "MISC"}
        };

        for (String[] d : demo) {
            Category cat = Category.valueOf(d[2]);
            if (!isCategoryVisible(cat)) continue;

            Module dummy = new Module(d[0], d[0], cat) {};
            ModuleDisplay md = new ModuleDisplay(dummy);
            md.cachedSuffix = suffixMode.is("None") ? "" : (suffixMode.is("Brackets") && !d[1].isEmpty() ? "[" + d[1] + "]" : d[1]);
            md.anim.setValue(1.0F);
            displays.add(md);
        }
    }
}