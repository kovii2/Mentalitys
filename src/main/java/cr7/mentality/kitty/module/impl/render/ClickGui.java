package cr7.mentality.kitty.module.impl.render;

import com.google.gson.JsonObject;
import cr7.mentality.auxiliary.client.sounds.MySoundEvents;
import cr7.mentality.auxiliary.client.sounds.SoundUtil;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.kitty.display.hud.descrimention.HudDraggable;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class ClickGui extends Module {

    public static ClickGui INSTANCE;
    private static Identifier pic(String subPath) { return Identifier.fromNamespaceAndPath("mentality", "images/ui/picture/" + subPath); }
    private static final Identifier BDSM = pic("a/bdsm.png");
    private static final Identifier KOWK = pic("a/kowk.png");
    private static final Identifier THOUSAND_SEVEN = pic("a/thousand_seven.png");
    private static final Identifier PLAYST_NSFW_BASE = pic("pupu/playst/playstationnsfw_base.png");
    private static final Identifier PLAYST_NSFW_OVERLAY = pic("pupu/playst/playstationnsfw_overlay.png");
    private static final Identifier PLAYST_SFW_BASE = pic("pupu/playst/playstationsfw_base.png");
    private static final Identifier PLAYST_SFW_OVERLAY = pic("pupu/playst/playstationsfw_overlay.png");
    private static final Identifier ASTOLFO_HOT = pic("pupu/astolfohot.png");
    private static final Identifier FURRY = pic("pupu/furry.png");
    private static final Identifier ICE_GIRL = pic("pupu/icegirl.png");
    private static final Identifier KIS_KIS = pic("pupu/kiskis.png");
    private static final Identifier LAKE = pic("pupu/lake.png");
    private static final Identifier LOLI_GIRL = pic("pupu/loligirl.png");
    private static final Identifier LOLI_GIRL_2 = pic("pupu/loligirl2.png");
    private static final Identifier NOLIK = pic("pupu/nolik.png");
    private static final Identifier PANDA_PO = pic("pupu/pandapo.png");
    private static final Identifier SAGE = pic("pupu/sage.png");
    private static final Identifier SONIC_GENERATIONS = pic("pupu/sonicgenerations.png");
    private static final Identifier SONIC_MOVIE = pic("pupu/sonicmovie.png");
    private static final Identifier SUCCUBBUS = pic("pupu/succubbus.png");
    private static final Identifier SUCCUBBUS_HOT = pic("pupu/succubbushot.png");

    public final BindSetting holdKey = bind("Bind", GLFW.GLFW_KEY_LEFT_ALT);
    public final CheckBox guiSound = checkbox("GUI Sound", true);
    public final ModeSetting picture = mode("Picture", "Kowk", "BDSM", "Kowk", "Thousand Seven", "PlayStation NSFW", "PlayStation SFW", "Astolfo Hot", "Furry", "Ice Girl", "Kis Kis", "Lake", "Loli Girl", "Loli Girl 2", "Nolik", "Panda Po", "Sage", "Sonic Generations", "Sonic Movie", "Succubus", "Succubus Hot", "None");
    public final CheckBox onlyGui = checkbox("Only GUI", true);
    public final SliderSetting pictureSize = slider("Picture Size", 150.0F, 50.0F, 500.0F, 1.0F);
    public final HudDraggable picDraggable = new HudDraggable(50.0F, 50.0F, 150.0F, 150.0F);

    public static void playGuiOpen() {
        if (INSTANCE == null || !INSTANCE.guiSound.getValue()) return;
        SoundUtil.playSound(MySoundEvents.PANEL_OPEN, 1.5f, 1.0f);
    }

    public static void playGuiClose() {
        if (INSTANCE == null || !INSTANCE.guiSound.getValue()) return;
        SoundUtil.playSound(MySoundEvents.PANEL_CLOSE, 1.5f, 1.0f);
    }

    public ClickGui() {
        super("ClickGUI", "Хуйня а не меню ", Category.UTILITY, GLFW.GLFW_KEY_RIGHT_SHIFT);
        sub("Misc");
        INSTANCE = this;
    }

    @Override
    protected void onEnable() {
        PanelRefractions.open(mc);
        this.setState(false);
    }

    public boolean isHoldKeyPressed(long windowHandle) {
        if (holdKey == null || holdKey.isEmpty()) return false;
        for (int code : holdKey.getValue()) {
            if (BindSetting.isMouse(code)) {
                int button = BindSetting.rawButton(code);
                if (GLFW.glfwGetMouseButton(windowHandle, button) == GLFW.GLFW_PRESS) {
                    return true;
                }
            } else if (BindSetting.isKeyboard(code)) {
                if (GLFW.glfwGetKey(windowHandle, code) == GLFW.GLFW_PRESS) {
                    return true;
                }
            }
        }
        return false;
    }

    public void renderPicture(int mouseX, int mouseY, int screenWidth, int screenHeight) {
        String mode = picture.getValue();
        if (mode.equalsIgnoreCase("None")) {
            if (picDraggable.isDragging()) picDraggable.stopDragging(screenWidth, screenHeight);
            return;
        }

        boolean guiOpen = PanelRefractions.isOpen();

        if (onlyGui.getValue() && !guiOpen) {
            if (picDraggable.isDragging()) picDraggable.stopDragging(screenWidth, screenHeight);
            return;
        }

        if (!guiOpen && picDraggable.isDragging()) {
            picDraggable.stopDragging(screenWidth, screenHeight);
        }

        Identifier baseTexture = null;
        Identifier overlayTexture = null;

        switch (mode) {
            case "BDSM" -> baseTexture = BDSM;
            case "Kowk" -> baseTexture = KOWK;
            case "Thousand Seven" -> baseTexture = THOUSAND_SEVEN;
            case "PlayStation NSFW" -> {
                baseTexture = PLAYST_NSFW_BASE;
                overlayTexture = PLAYST_NSFW_OVERLAY;
            }
            case "PlayStation SFW" -> {
                baseTexture = PLAYST_SFW_BASE;
                overlayTexture = PLAYST_SFW_OVERLAY;
            }
            case "Astolfo Hot" -> baseTexture = ASTOLFO_HOT;
            case "Furry" -> baseTexture = FURRY;
            case "Ice Girl" -> baseTexture = ICE_GIRL;
            case "Kis Kis" -> baseTexture = KIS_KIS;
            case "Lake" -> baseTexture = LAKE;
            case "Loli Girl" -> baseTexture = LOLI_GIRL;
            case "Loli Girl 2" -> baseTexture = LOLI_GIRL_2;
            case "Nolik" -> baseTexture = NOLIK;
            case "Panda Po" -> baseTexture = PANDA_PO;
            case "Sage" -> baseTexture = SAGE;
            case "Sonic Generations" -> baseTexture = SONIC_GENERATIONS;
            case "Sonic Movie" -> baseTexture = SONIC_MOVIE;
            case "Succubus" -> baseTexture = SUCCUBBUS;
            case "Succubus Hot" -> baseTexture = SUCCUBBUS_HOT;
            default -> {
                if (picDraggable.isDragging()) picDraggable.stopDragging(screenWidth, screenHeight);
                return;
            }
        }

        float size = pictureSize.getValue();
        picDraggable.setSize(size, size, screenWidth, screenHeight);

        if (picDraggable.isDragging()) {
            picDraggable.updateDragPosition(mouseX - picDraggable.getClickOffsetX(), mouseY - picDraggable.getClickOffsetY(), screenWidth, screenHeight);
        }

        float x = picDraggable.getX();
        float y = picDraggable.getY();

        if (baseTexture != null) {
            Render2D.drawTexture(baseTexture, x, y, size, size, 0.0F, 0xFFFFFFFF);
        }

        if (overlayTexture != null) {
            Render2D.drawTexture(overlayTexture, x, y, size, size, 0.0F, 0xFFFFFFFF);
        }
    }

    public boolean handlePictureMouse(int mouseX, int mouseY, int button, int action) {
        if (picture.is("None") || !PanelRefractions.isOpen()) {
            if (picDraggable.isDragging()) {
                float sw = mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : 1920;
                float sh = mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : 1080;
                picDraggable.stopDragging(sw, sh);
            }
            return false;
        }

        float sw = mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : 1920;
        float sh = mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : 1080;

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (action == GLFW.GLFW_PRESS) {
                if (picDraggable.isHovered(mouseX, mouseY)) {
                    picDraggable.startDragging(mouseX, mouseY);
                    return true;
                }
            } else if (action == GLFW.GLFW_RELEASE) {
                if (picDraggable.isDragging()) {
                    picDraggable.stopDragging(sw, sh);
                    return true;
                }
            }
        }
        return false;
    }

    public JsonObject savePictureData() {
        JsonObject obj = new JsonObject();
        picDraggable.writeConfig(obj);
        return obj;
    }

    public void loadPictureData(JsonObject obj) {
        if (obj == null) return;
        float sw = mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : 1920;
        float sh = mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : 1080;
        picDraggable.readConfig(obj, sw, sh);
    }
}