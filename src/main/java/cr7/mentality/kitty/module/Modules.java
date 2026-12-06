package cr7.mentality.kitty.module;

import cr7.mentality.kitty.module.impl.combat.*;
import cr7.mentality.kitty.module.impl.movement.*;
import cr7.mentality.kitty.module.impl.render.*;
import cr7.mentality.kitty.module.impl.render.cosmetic.*;
import cr7.mentality.kitty.module.impl.utility.*;
import lombok.Getter;
import org.lwjgl.glfw.GLFW;
import cr7.mentality.kitty.module.settings.BindMode;
import cr7.mentality.kitty.module.settings.Setting;
import cr7.mentality.kitty.module.settings.SettingBind;
import cr7.mentality.kitty.module.settings.SettingBindUtil;
import cr7.mentality.kitty.module.settings.impl.BindSetting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


@Getter
public class Modules {
    private final List<Module> modules = new ArrayList<>();
    private final Map<Category, List<Module>> categoryCache = new EnumMap<>(Category.class);
    public ClickGui clickGui;
    public Sprint sprint;
    public AuraModule auraModule;
    public NameTags nameTags;
    public Interface anInterface;
    public GuiWalk guiWalk;
    public AutoExplosion autoExplosion;
    public Removals removals;
    public WorldParticles worldParticles;
    public Ambience ambience;
    public Arrows arrows;
    public ElytraBooster elytraBooster;
    public FakePlayer fakePlayer;
    public ElytraMotion elytraMotion;
    public AirStuck airStuck;
    public NoDelay noDelay;
    public ClickAction clickAction;
    public MotionBlur motionBlur;
    public ElytraSwap elytraSwap;
    public Assist assist;
    public WaterSpeed waterSpeed;
    public NoFall noFall;
    public AutoSwap autoSwap;
    public Timer timer;
    public BetterMinecraft betterMinecraft;
    public FreeLook freeLook;
    public HandShader handShader;
    public HitEffect hitEffect;
    public ViewModel viewModel;
    public SwingAnimation swingAnimation;
    public PopEffect popEffect;
    public AutoTotem autoTotem;
    public CrystalAura crystalAura;
    public BlockHighlight blockHighlight;
    public JumpCircles jumpCircles;
    public Predictions predictions;
    public FireworkESP fireworkESP;
    public FreeCam freeCam;
    public ItemScroller itemScroller;
    public FullBright fullBright;
    public AHHelper ahHelper;
    public AntiPush antiPush;
    public AutoTool autoTool;
    public ProjectileHelper projectileHelper;
    public Particles particles;
    public WebTrap webTrap;
    public AimAssistant aimAssistant;
    public TriggerBot triggerBot;
    public Chams chams;
    public Criticals criticals;
    public AutoAccept autoAccept;
    public ActionTracker actionTracker;
    public ClientSounds clientSounds;
    public Velocity velocity;
    public NoWeb noWeb;
    public InfoSpoof infoSpoof;
    public ElytraHvH elytraHvH;
    public Optimizer optimizer;
    public TargetPearl targetPearl;
    public EntityTransparency entityTransparency;
    public NoSlow noSlow;
    public AncientXray ancientXray;
    public GlowESP glowESP;
    public HoldMyItems holdMyItemsFeature;
    public PhysicSound physicSound;
    public HitBubble hitBubble;
    public ItemReplacer itemReplacer;
    public Highlighter highlighter;
    public ItemPhysic itemPhysic;
    public PlayerUseItem playerUseItem;
    public KillEffect killEffect;
    public Strafe strafe;
    public Speed speed;
    public Fly fly;
    public NoInteract noInteract;
    public Structures structures;
    public Trails trails;
    public PlayerParticle playerParticle;
    public GrimGlide grimGlide;
    public VisualBackTrack visualBackTrack;
    public ExtraTab extraTab;
    public IgnoreWeb ignoreWeb;
    public ElytraTarget elytraTarget;
    public AspectRatio aspectRatio;
    public Zoom zoom;
    public ShulkerPreview shulkerPreview;
    public BuyTotems buyTotems;
    public AutoBuy autoBuy;
    public ScanWorld scanWorld;
    public PearlUpdater pearlUpdater;
    public TargetESP targetESP;
    public AntiBot antiBot;
    public MoveFix moveFix;
    public HitMarker hitMarker;
    public DamagePop damagePop;
    public Box3D box3D;
    public Wings wings;
    public CustomCrosshair customCrosshair;
    public void init() {
        register(
                clickGui = new ClickGui(),
                clientSounds = new ClientSounds(),
                buyTotems = new BuyTotems(),
                sprint = new Sprint(),
                damagePop = new DamagePop(),
                wings = new Wings(),
                customCrosshair = new CustomCrosshair(),
                moveFix = new MoveFix(),
                box3D = new Box3D(),
                scanWorld = new ScanWorld(),
                trails = new Trails(),
                hitMarker = new HitMarker(),
                targetESP = new TargetESP(),
                antiBot = new AntiBot(),
                ignoreWeb = new IgnoreWeb(),
                pearlUpdater = new PearlUpdater(),
                autoBuy = new AutoBuy(),
                grimGlide = new GrimGlide(),
                zoom = new Zoom(),
                shulkerPreview = new ShulkerPreview(),
                elytraTarget = new ElytraTarget(),
                highlighter = new Highlighter() ,
                noWeb = new NoWeb(),
                extraTab = new ExtraTab(),
                aspectRatio = new AspectRatio(),
                structures = new Structures(),
                visualBackTrack = new VisualBackTrack(),
                speed = new Speed(),
                noInteract =new NoInteract(),
                strafe = new Strafe(),
                fly = new Fly(),
                playerParticle = new PlayerParticle(),
                killEffect = new KillEffect(),
                itemPhysic = new ItemPhysic(),
                targetPearl = new TargetPearl(),
                itemReplacer = new ItemReplacer(),
                playerUseItem = new PlayerUseItem(),
                elytraSwap = new ElytraSwap(),
                hitBubble = new HitBubble(),
                ancientXray = new AncientXray(),
                glowESP = new GlowESP(),
                physicSound = new PhysicSound(),
                holdMyItemsFeature = new HoldMyItems(),
                fullBright = new FullBright(),
                actionTracker = new ActionTracker(),
                elytraHvH = new ElytraHvH(),
                autoAccept = new AutoAccept(),
                chams = new Chams(),
                noSlow = new NoSlow(),
                entityTransparency = new EntityTransparency(),
                triggerBot = new TriggerBot(),
                optimizer = new Optimizer(),
                velocity = new Velocity(),
                criticals = new Criticals(),
                crystalAura = new CrystalAura(),
                infoSpoof = new InfoSpoof(),
                ahHelper = new AHHelper(),
                antiPush = new AntiPush(),
                projectileHelper = new ProjectileHelper(),
                autoTool = new AutoTool(),
                autoExplosion = new AutoExplosion(),
                popEffect = new PopEffect(),
                fireworkESP = new FireworkESP(),
                motionBlur = new MotionBlur(),
                aimAssistant = new AimAssistant(),
                itemScroller = new ItemScroller(),
                waterSpeed = new WaterSpeed(),
                jumpCircles = new JumpCircles(),
                freeCam = new FreeCam(),
                swingAnimation = new SwingAnimation(),
                predictions = new Predictions(),
                webTrap = new WebTrap(),
                viewModel = new ViewModel(),
                blockHighlight = new BlockHighlight(),
                autoSwap = new AutoSwap(),
                hitEffect = new HitEffect(),
                autoTotem = new AutoTotem(),
                noFall = new NoFall(),
                handShader = new HandShader(),
                betterMinecraft = new BetterMinecraft(),
                guiWalk = new GuiWalk(),
                removals = new Removals(),
                noDelay = new NoDelay(),
                arrows = new Arrows(),
                freeLook = new FreeLook(),
                assist = new Assist(),
                clickAction = new ClickAction(),
                timer = new Timer(),
                elytraBooster = new ElytraBooster(),
                airStuck = new AirStuck(),
                fakePlayer = new FakePlayer(),
                elytraMotion = new ElytraMotion(),
                ambience = new Ambience(),
                anInterface = new Interface(),
                nameTags = new NameTags(),
                auraModule = new AuraModule(),
                worldParticles = new WorldParticles(),
                particles = new Particles()
        );

        modules.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
    }

    public void register(Module... mods) {
        for (Module mod : mods) {
            modules.add(mod);
        }
        categoryCache.clear();
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T getModule(Class<T> clazz) {
        for (Module module : modules) {
            if (module.getClass() == clazz) {
                return (T) module;
            }
        }
        return null;
    }

    public Module getModule(String name) {
        for (Module module : modules) {
            if (module.getName().equalsIgnoreCase(name)) {
                return module;
            }
        }
        return null;
    }
    @SuppressWarnings("unchecked")
    public <T extends Module> T getEnabled(Class<T> clazz) {
        T module = getModule(clazz);
        if (module != null && module.isEnabled()) {
            return module;
        }
        return null;
    }
    public List<Module> getByCategory(Category category) {
        List<Module> cached = categoryCache.get(category);
        if (cached != null) return cached;

        List<Module> sorted = modules.stream()
                .filter(m -> m.getCategory() == category && !m.isHidden())
                .sorted(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
        List<Module> snapshot = List.copyOf(sorted);
        categoryCache.put(category, snapshot);
        return snapshot;
    }

    public void onKey(int key, int action) {
        if (key == GLFW.GLFW_KEY_UNKNOWN || key == 0) return;
        for (Module module : modules) {
            if (module.getBind().matchesCode(key)) {
                applyBind(module, key, action);
            }
            applySettingBinds(module, key, action);
        }
    }

    public void onMouse(int button, int action) {
        int code = BindSetting.mouse(button);
        for (Module module : modules) {
            if (module.getBind().matchesCode(code)) {
                applyBind(module, code, action);
            }
            applySettingBinds(module, code, action);
        }
    }

    private void applySettingBinds(Module module, int bindCode, int action) {
        if (!module.isEnabled()) return;
        for (Setting<?> setting : module.getSettings()) {
            SettingBind settingBind = setting.getBind();
            if (settingBind == null || settingBind.isEmpty()) continue;
            for (SettingBind.Entry entry : settingBind.getEntries()) {
                if (entry.getCode() == bindCode) {
                    SettingBindUtil.apply(setting, entry.getValue(), action, entry.getMode());
                }
            }
        }
    }

    private void applyBind(Module module, int bindCode, int action) {
        BindMode mode = module.getBind().getModeForCode(bindCode, BindMode.TOGGLE);
        if (mode == BindMode.HOLD) {
            if (action == GLFW.GLFW_PRESS) {
                module.setState(true);
            } else if (action == GLFW.GLFW_RELEASE) {
                module.setState(false);
            }
            return;
        }
        if (action == GLFW.GLFW_PRESS) {
            module.toggle();
        }
    }
}