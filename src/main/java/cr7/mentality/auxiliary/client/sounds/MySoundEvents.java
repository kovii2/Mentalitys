package cr7.mentality.auxiliary.client.sounds;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;


public class MySoundEvents {

    public static SoundEvent MODULE_ON;
    public static SoundEvent MODULE_OFF;
    public static SoundEvent MODULE_ENABLE;
    public static SoundEvent MODULE_DISABLE;
    public static SoundEvent MODULE_ENABLE1;
    public static SoundEvent MODULE_DISABLE1;
    public static SoundEvent MODULE_ENABLE2;
    public static SoundEvent MODULE_DISABLE2;
    public static SoundEvent MODULE_ON1;
    public static SoundEvent MODULE_OFF1;
    public static SoundEvent ENABLE;
    public static SoundEvent DISABLE;
    public static SoundEvent PANEL_OPEN;
    public static SoundEvent PANEL_CLOSE;
    public static SoundEvent GUI_OPEN;
    public static SoundEvent GUI_CLOSE;
    public static SoundEvent ENABLE_BASIC;
    public static SoundEvent DISABLE_BASIC;
    public static SoundEvent ENABLE_VL;
    public static SoundEvent DISABLE_VL;
    public static SoundEvent ENABLE_ORI;
    public static SoundEvent DISABLE_ORI;
    public static SoundEvent ENABLE_TONE;
    public static SoundEvent DISABLE_TONE;
    public static SoundEvent ENABLE_SPEECH;
    public static SoundEvent DISABLE_SPEECH;
    public static SoundEvent PIZDEC;
    public static SoundEvent MAIN_QUIT;
    public static SoundEvent MAIN_INIT;
    public static SoundEvent MAIN_NOISE;
    public static SoundEvent TIMER_LOW_DEV;
    public static SoundEvent FRIEND_ADD;
    public static SoundEvent FRIEND_REMOVE;
    public static SoundEvent FRAG_SFX;
    public static SoundEvent ENABLEV;
    public static SoundEvent DISABLEV;

    public static void init() {
        MODULE_ON = register("module_on");
        MODULE_OFF = register("module_off");
        MODULE_ENABLE = register("module_enable");
        MODULE_DISABLE = register("module_disable");
        MODULE_ENABLE1 = register("module_enable1");
        MODULE_DISABLE1 = register("module_disable1");
        MODULE_ENABLE2 = register("module_enable2");
        MODULE_DISABLE2 = register("module_disable2");
        MODULE_ON1 = register("module_on1");
        MODULE_OFF1 = register("module_off1");
        ENABLE = register("enable");
        DISABLE = register("disable");
        ENABLEV = register("enablev");
        DISABLEV = register("disablev");
        PANEL_OPEN = register("panelopen");
        PANEL_CLOSE = register("panelclose");
        GUI_OPEN = register("open");
        GUI_CLOSE = register("close");
        ENABLE_BASIC = register("enablebasic");
        DISABLE_BASIC = register("disablebasic");
        ENABLE_VL = register("enablevl");
        DISABLE_VL = register("disablevl");
        ENABLE_ORI = register("enableori");
        DISABLE_ORI = register("disableori");
        ENABLE_TONE = register("enabletone");
        DISABLE_TONE = register("disabletone");
        ENABLE_SPEECH = register("enablespeech");
        DISABLE_SPEECH = register("disablespeech");
        PIZDEC = register("pizdec");
        MAIN_QUIT = register("main_quit");
        MAIN_INIT = register("main_init");
        MAIN_NOISE = register("main_noise");
        TIMER_LOW_DEV = register("timerlowdev");
        FRIEND_ADD = register("friendadd");
        FRIEND_REMOVE = register("friendremove");
        FRAG_SFX = register("fragsfx");
    }

    private static SoundEvent register(String name) {
        Identifier id = Identifier.fromNamespaceAndPath("mentality", name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}