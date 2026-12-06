package cr7.mentality.kitty.module.impl.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import cr7.mentality.auxiliary.render.impl.models.ModelParser;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.GameTickEvent;
import cr7.mentality.enjoy.event.list.KeyboardInputEvent;
import cr7.mentality.enjoy.event.list.MouseInputEvent;
import cr7.mentality.kitty.display.mainmenu.PanelRefractions;
import cr7.mentality.kitty.module.cosmetic.Cosmetic;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import lombok.Getter;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

public final class CustomKnife extends Cosmetic {
    public static CustomKnife INSTANCE;

    public final ModeSetting knife = mode("Нож", "Butterfly",
            "Butterfly", "Butterfly Emerald", "Butterfly Snowfall",
            "Karambit", "Karambit Obsidian",
            "M9 Bayonet", "M9 Autotronic", "M9 Amethyst", "M9 Emerald", "M9 Sapphire", "M9 Holy",
            "Bayonet", "Bayonet Autotronic",
            "Skeleton",
            "Stiletto", "Stiletto Sapphire", "Stiletto Tiger Tooth", "Stiletto Holy",
            "Classic Knife", "Talon", "Huntsman", "Push",
            "Dark Star", "Dragon's Fang", "Fiery Owl", "TAC Dagger", "Sea Gleam", "Creed"
    );

    public final BindSetting inspectKey = bind("Осмотр", GLFW.GLFW_KEY_F);
    public final CheckBox onlyWeapon = checkbox("Только с оружием", true);
    public final CheckBox hideOffhand = checkbox("Скрыть левую руку", true);
    public final SliderSetting scale = slider("Размер", 1.0F, 0.4F, 2.0F, 0.05F);
    public final SliderSetting posX = slider("Смещение X", 0.0F, -2.0F, 2.0F, 0.05F);
    public final SliderSetting posY = slider("Смещение Y", 0.0F, -2.0F, 2.0F, 0.05F);
    public final SliderSetting posZ = slider("Смещение Z", 0.0F, -2.0F, 2.0F, 0.05F);

    private static final Map<String, ModelParser.Model> LOADED_MODELS = new HashMap<>();
    private static final Map<String, Map<String, ModelParser.Animation>> LOADED_ANIMS = new HashMap<>();
    private static final Map<String, Identifier> LOADED_TEXTURES = new HashMap<>();

    private static Field selectedSlotField = null;

    static {
        try {
            Field f = Inventory.class.getDeclaredField("selected");
            f.setAccessible(true);
            selectedSlotField = f;
        } catch (Throwable t) {
            for (Field f : Inventory.class.getDeclaredFields()) {
                if (f.getType() == int.class) {
                    f.setAccessible(true);
                    selectedSlotField = f;
                    break;
                }
            }
        }
    }

    private static final String IDLE_CLIP = "static_idle";
    private static final float BASE_OFFSET_X = -0.20f;

    @Getter
    private boolean bindingInspect = false;

    public void beginInspectBind() {
        this.bindingInspect = true;
    }

    public void cancelInspectBind() {
        this.bindingInspect = false;
    }

    public void setInspectBind(int code) {
        inspectKey.setSingle(code);
        this.bindingInspect = false;
    }

    public void clearInspectBind() {
        inspectKey.clear();
        this.bindingInspect = false;
    }

    private String activeClip = IDLE_CLIP;
    private float clipTime = 0.0F;
    private long lastFrameNano = System.nanoTime();
    private int lastSlot = -1;
    private ItemStack lastHeldStack = ItemStack.EMPTY;
    private boolean wasSwinging = false;
    private int attackCycle = 1;

    public CustomKnife() {
        super("CustomKnife", "Ножики");
        INSTANCE = this;
    }

    @Override
    protected void onDisable() {
        activeClip = IDLE_CLIP;
        clipTime = 0.0F;
        lastSlot = -1;
        lastHeldStack = ItemStack.EMPTY;
        wasSwinging = false;
    }

    private boolean isMenuOpen() {
        if (PanelRefractions.isOpen() || PanelRefractions.isTyping()) return true;
        if (ViewModel.INSTANCE != null && ViewModel.INSTANCE.isEditorOpen()) return true;
        try { if (screen() != null) return true; } catch (Throwable ignored) {}
        try { if (mc.gui != null && mc.gui.screen() != null) return true; } catch (Throwable ignored) {}
        return false;
    }

    @EventTarget
    public void onKeyboardInput(KeyboardInputEvent event) {
        if (isMenuOpen() || !isEnabled()) return;
        if (event.getAction() == GLFW.GLFW_PRESS && inspectKey.matches(event.getKey())) {
            playClip("inspect");
        }
    }

    @EventTarget
    public void onMouseInput(MouseInputEvent event) {
        if (isMenuOpen() || !isEnabled()) return;
        if (event.getAction() == GLFW.GLFW_PRESS && inspectKey.matchesMouse(event.getButton())) {
            playClip("inspect");
        }
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (!isEnabled()) return;
        playClip("melee_" + attackCycle);
        attackCycle = (attackCycle % 3) + 1;
    }

    @EventTarget
    public void onTick(GameTickEvent event) {
        if (!isEnabled() || mc.player == null) return;

        int currentSlot = getSelectedSlot();
        ItemStack currentHeld = mc.player.getMainHandItem();

        boolean heldChanged = currentHeld.getItem() != lastHeldStack.getItem()
                || currentHeld.getCount() != lastHeldStack.getCount();

        if (currentSlot != lastSlot || heldChanged) {
            lastSlot = currentSlot;
            lastHeldStack = currentHeld.copy();
            playClip("draw");
        }

        if (mc.player.swinging && !wasSwinging) {
            playClip("melee_" + attackCycle);
            attackCycle = (attackCycle % 3) + 1;
        }
        wasSwinging = mc.player.swinging;
    }

    private int getSelectedSlot() {
        if (mc.player == null) return -1;
        if (selectedSlotField != null) {
            try {
                return selectedSlotField.getInt(mc.player.getInventory());
            } catch (Throwable ignored) {}
        }
        return -1;
    }

    public boolean shouldRenderKnife(AbstractClientPlayer player) {
        if (!isEnabled() || player == null || player != mc.player) return false;
        if (mc.options.getCameraType().isFirstPerson()) {
            if (!onlyWeapon.getValue()) return true;
            ItemStack held = player.getMainHandItem();
            if (held.isEmpty()) return false;
            String desc = held.getItem().getDescriptionId().toLowerCase();
            return held.is(ItemTags.SWORDS) || held.is(ItemTags.AXES);
        }
        return false;
    }

    public void renderFirstPerson(AbstractClientPlayer player, float frameInterp, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords) {
        long now = System.nanoTime();
        float delta = (now - lastFrameNano) / 1_000_000_000.0F;
        lastFrameNano = now;
        if (delta > 0.1F) delta = 0.05F;

        clipTime += delta;

        KnifeEntry entry = resolveEntry(knife.getValue());
        ModelParser.Model model = getOrLoadModel(entry.modelKey);
        Map<String, ModelParser.Animation> anims = getOrLoadAnims(entry.modelKey);
        Identifier texLoc = getOrLoadTexture(entry.textureKey);

        if (model == null || texLoc == null) return;

        model.hideBone("righthand_pos");
        model.hideBone("lefthand_pos");

        ModelParser.Animation anim = findClip(anims, activeClip);

        if (!isIdleClip(activeClip) && (anim == null || clipTime >= anim.length)) {
            playClip(IDLE_CLIP);
            anim = findClip(anims, activeClip);
        }

        float curAnimTime = clipTime;
        if (anim != null && isIdleClip(activeClip) && anim.length > 0) {
            curAnimTime = curAnimTime % anim.length;
        }

        final float finalAnimTime = curAnimTime;
        final ModelParser.Animation finalAnim = anim;

        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;

        poseStack.pushPose();
        if (leftHanded) {
            poseStack.scale(-1.0F, 1.0F, 1.0F);
        }
        applyLocalTransform(poseStack, model);
        submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(texLoc), (pose, buffer) -> {
            PoseStack innerStack = new PoseStack();
            innerStack.last().pose().set(pose.pose());
            innerStack.last().normal().set(pose.normal());
            model.render(innerStack, finalAnim, finalAnimTime, buffer, lightCoords, leftHanded);
        });
        poseStack.popPose();

        poseStack.pushPose();
        applyLocalTransform(poseStack, model);
        renderArms(player, model, finalAnim, finalAnimTime, poseStack, submitNodeCollector, lightCoords, leftHanded);
        poseStack.popPose();
    }

    private void applyLocalTransform(PoseStack poseStack, ModelParser.Model model) {
        poseStack.translate(posX.getValue() + BASE_OFFSET_X, posY.getValue(), posZ.getValue());
        Vector3f view = resolveViewPivot(model);
        if (view != null) {
            poseStack.translate(-view.x / 16.0F, -view.y / 16.0F, -view.z / 16.0F);
        }
        float s = scale.getValue();
        poseStack.scale(s, s, s);
    }

    private void renderArms(AbstractClientPlayer player, ModelParser.Model model,
                            ModelParser.Animation anim, float animTime,
                            PoseStack poseStack, SubmitNodeCollector collector, int light, boolean mirrored) {
        AvatarRenderer renderer = mc.getEntityRenderDispatcher().getPlayerRenderer(player);
        if (renderer == null) return;
        Identifier skin = player.getSkin().body().texturePath();

        renderArm(model, "righthand_pos", !mirrored, mirrored, anim, animTime, player, renderer, skin, poseStack, collector, light);
        if (hideOffhand.getValue()) {
            renderArm(model, "lefthand_pos", mirrored, mirrored, anim, animTime, player, renderer, skin, poseStack, collector, light);
        }
    }

    private void renderArm(ModelParser.Model model, String boneName, boolean right, boolean mirrored,
                           ModelParser.Animation anim, float animTime,
                           AbstractClientPlayer player, AvatarRenderer renderer, Identifier skin,
                           PoseStack poseStack, SubmitNodeCollector collector, int light) {
        Matrix4f hand = model.boneWorld(boneName, anim, animTime, new Matrix4f());
        if (mirrored) {
            Matrix4f flip = new Matrix4f().scaling(-1.0F, 1.0F, 1.0F);
            hand = new Matrix4f(flip).mul(hand).mul(flip);
        }
        poseStack.pushPose();
        poseStack.mulPose(hand);
        poseStack.translate(right ? -0.0625F : 0.0625F, 0.0F, 0.0F);
        if (right) {
            renderer.renderRightHand(poseStack, collector, light, skin,
                    player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
        } else {
            renderer.renderLeftHand(poseStack, collector, light, skin,
                    player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
        }
        poseStack.popPose();
    }

    public void playClip(String name) {
        this.activeClip = name;
        this.clipTime = 0.0F;
    }

    private static boolean isIdleClip(String clip) {
        return clip == null || clip.equals("idle") || clip.startsWith("static_idle");
    }

    private Vector3f resolveViewPivot(ModelParser.Model model) {
        ModelParser.Bone bone = model.bones.get("idle_view");
        if (bone == null) bone = model.bones.get("camera");
        if (bone == null) bone = model.bones.get("view");
        return bone != null ? bone.pivot : null;
    }

    private ModelParser.Animation findClip(Map<String, ModelParser.Animation> anims, String clipName) {
        if (anims == null) return null;
        for (Map.Entry<String, ModelParser.Animation> e : anims.entrySet()) {
            String key = e.getKey();
            if (key.equalsIgnoreCase(clipName) || key.endsWith("." + clipName)) {
                return e.getValue();
            }
        }
        if (isIdleClip(clipName)) {
            ModelParser.Animation staticIdle = anims.get("static_idle");
            if (staticIdle != null) return staticIdle;
            for (Map.Entry<String, ModelParser.Animation> e : anims.entrySet()) {
                if (e.getKey().contains("idle")) return e.getValue();
            }
        }
        return null;
    }

    private ModelParser.Model getOrLoadModel(String modelKey) {
        if (LOADED_MODELS.containsKey(modelKey)) return LOADED_MODELS.get(modelKey);
        String[] paths = new String[]{
                "models/cosmetic.melee/" + modelKey + ".geo.json",
                "cosmetic/melee/" + modelKey + ".geo.json",
                "models/cosmetic/melee/" + modelKey + ".geo.json"
        };
        for (String p : paths) {
            InputStream is = getResourceStream(p);
            if (is != null) {
                ModelParser.Model m = ModelParser.parseGeo(is);
                if (m != null) {
                    LOADED_MODELS.put(modelKey, m);
                    return m;
                }
            }
        }
        return null;
    }

    private Map<String, ModelParser.Animation> getOrLoadAnims(String modelKey) {
        if (LOADED_ANIMS.containsKey(modelKey)) return LOADED_ANIMS.get(modelKey);
        String[] paths = new String[]{
                "models/cosmetic.melee/" + modelKey + ".anim.json",
                "cosmetic/melee/" + modelKey + ".anim.json",
                "models/cosmetic/melee/" + modelKey + ".anim.json"
        };
        for (String p : paths) {
            InputStream is = getResourceStream(p);
            if (is != null) {
                Map<String, ModelParser.Animation> a = ModelParser.parseAnims(is);
                LOADED_ANIMS.put(modelKey, a);
                return a;
            }
        }
        return null;
    }

    private Identifier getOrLoadTexture(String textureKey) {
        if (LOADED_TEXTURES.containsKey(textureKey)) return LOADED_TEXTURES.get(textureKey);

        String[] subPaths = new String[]{
                "models/textures/cosmetic/melee/" + textureKey + ".png",
                "textures/cosmetic/melee/" + textureKey + ".png",
                "textures/cosmetic/melee/" + textureKey + ".png",
                "textures/cosmetic/melee/" + textureKey + ".png",
                "models/cosmetic.melee/" + textureKey + ".png",
                "cosmetic/melee/" + textureKey + ".png",
                "textures/cosmetic/melee/slot/" + textureKey + ".png"
        };

        for (String sub : subPaths) {
            InputStream is = getResourceStream(sub);
            if (is != null) {
                try {
                    NativeImage img = NativeImage.read(is);
                    DynamicTexture dynTex = new DynamicTexture(() -> "custom_knife_" + textureKey.toLowerCase(), img);
                    Identifier loc = Identifier.fromNamespaceAndPath("mentality", "custom_knife_" + textureKey.toLowerCase());
                    mc.getTextureManager().register(loc, dynTex);
                    LOADED_TEXTURES.put(textureKey, loc);
                    return loc;
                } catch (Exception ignored) {}
            }
        }

        LOADED_TEXTURES.put(textureKey, null);
        return null;
    }

    private InputStream getResourceStream(String subPath) {
        String p = "/assets/mentality/" + subPath;
        InputStream is = getClass().getResourceAsStream(p);
        if (is != null) return is;
        p = "assets/mentality/" + subPath;
        is = getClass().getClassLoader().getResourceAsStream(p);
        if (is != null) return is;
        return getClass().getResourceAsStream("/" + subPath);
    }

    private static class KnifeEntry {
        final String modelKey;
        final String textureKey;
        KnifeEntry(String modelKey, String textureKey) {
            this.modelKey = modelKey;
            this.textureKey = textureKey;
        }
    }

    public Identifier icon(String name) {
        KnifeEntry entry = resolveEntry(name);
        Identifier slot = getSlotIcon(entry.textureKey);
        return slot != null ? slot : getOrLoadTexture(entry.textureKey);
    }

    public java.util.List<String> names() {
        return knife.getModes();
    }

    private Identifier getSlotIcon(String textureKey) {
        String cacheKey = "slot/" + textureKey;
        if (LOADED_TEXTURES.containsKey(cacheKey)) return LOADED_TEXTURES.get(cacheKey);

        String[] subPaths = new String[] {
                "models/textures/cosmetic/melee/slot/" + textureKey + ".png",
                "textures/cosmetic/melee/slot/" + textureKey + ".png"
        };

        for (String sub : subPaths) {
            InputStream is = getResourceStream(sub);
            if (is != null) {
                try {
                    NativeImage img = NativeImage.read(is);
                    String clean = textureKey.toLowerCase().replace('/', '_');
                    Identifier loc = Identifier.fromNamespaceAndPath("mentality", "knife_slot_" + clean);
                    mc.getTextureManager().register(loc, new DynamicTexture(() -> "knife_slot_" + clean, img));
                    LOADED_TEXTURES.put(cacheKey, loc);
                    return loc;
                } catch (Exception ignored) {}
            }
        }

        return null;
    }

    private KnifeEntry resolveEntry(String name) {
        return switch (name) {
            case "Butterfly Emerald" -> new KnifeEntry("butterfly", "buemerald");
            case "Butterfly Snowfall" -> new KnifeEntry("butterfly", "busnowfall");
            case "Karambit Obsidian" -> new KnifeEntry("karambit", "karobsidian");
            case "M9 Autotronic" -> new KnifeEntry("m9", "m9auto");
            case "M9 Amethyst" -> new KnifeEntry("m9", "m9amethyst");
            case "M9 Emerald" -> new KnifeEntry("m9", "m9emerald");
            case "M9 Sapphire" -> new KnifeEntry("m9", "m9sapphire");
            case "M9 Holy" -> new KnifeEntry("m9", "m9holy");
            case "Bayonet Autotronic" -> new KnifeEntry("bayonet", "bayoauto");
            case "Stiletto Sapphire" -> new KnifeEntry("stiletto", "stilettosapphire");
            case "Stiletto Tiger Tooth" -> new KnifeEntry("stiletto", "stilettott");
            case "Stiletto Holy" -> new KnifeEntry("stiletto", "stilettoholy");
            case "Dark Star" -> new KnifeEntry("annihil", "annihil");
            case "Dragon's Fang" -> new KnifeEntry("quenching", "quenching");
            case "Fiery Owl" -> new KnifeEntry("shadowkiller", "shadowkiller");
            case "TAC Dagger" -> new KnifeEntry("silencefd", "silencefd");
            case "Sea Gleam" -> new KnifeEntry("thieve_sea", "thieve_sea");
            case "Creed" -> new KnifeEntry("treasure_kn", "treasure_kn");
            case "Classic Knife" -> new KnifeEntry("css", "css");
            case "Huntsman" -> new KnifeEntry("tactical", "tactical");
            case "M9 Bayonet" -> new KnifeEntry("m9", "m9");
            default -> {
                String clean = name.toLowerCase().replace(" ", "").replace("|", "");
                yield new KnifeEntry(clean, clean);
            }
        };
    }
}