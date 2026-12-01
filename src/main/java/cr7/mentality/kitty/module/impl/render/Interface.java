package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.MultiModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.util.List;

public final class Interface extends Module {

    public final MultiModeSetting elements = multiMode(
            "Elements",
            List.of("Watermark", "Info", "Target HUD", "Keybinds", "Potions", "Notifications", "Armor Hud",  "Music" ),
            "Watermark", "Info", "Target HUD", "Keybinds", "Potions", "Notifications", "Armor Hud", "Scoreboard", "Music","Cooldowns", "Staff", "ArrayList"
    );

    public final SliderSetting scale = slider("Scale", 1.0F, 0.5F, 1.5F, 0.05F);
    public final SliderSetting proz = slider("Alpha",0.6f,0,1,0.1f);
    public final SliderSetting saturation = slider("Saturation", 0.0F, 0.0F, 1.0F, 0.05F);
    public final CheckBox snapping = checkbox("Snapping", true);
    public final CheckBox collisions = checkbox("Collisions", true);
    public final CheckBox guidelines = checkbox("Guidelines", true);
    public Interface() {
        super("Interface", "Интерфейс", Category.RENDER);
        sub("Display");
    }

    @Override
    public void onEnable() {
        super.onEnable();
        updateHudState();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        updateHudState();
    }

    @EventTarget(priority = 1000)
    public void onRender2D(Render2DEvent event) {
        updateHudState();
    }

    private void updateHudState() {
        HudManager manager = HudManager.getInstance();
        manager.setSnappingEnabled(this.snapping.getValue());
        manager.setCollisionsEnabled(this.collisions.getValue());
        manager.setShowGuidelines(this.guidelines.getValue());
        manager.setHudScale(this.scale.getValue());
        manager.setHudalpha(this.proz.get());
        manager.setHudSaturation(this.saturation.get());
        boolean moduleActive = this.isEnabled();

        for (HudElement el : manager.getElements()) {
            if (!moduleActive) {
                el.setEnabled(false);
                continue;
            }

            String name = el.getName();
            boolean isElEnabled = this.elements.isEnabled(name)
                    || (name.equalsIgnoreCase("HotKeys") && this.elements.isEnabled("Keybinds"))
                    || (name.equalsIgnoreCase("Keybinds") && this.elements.isEnabled("HotKeys"))
                    || (name.replace(" ", "").equalsIgnoreCase("ArmorHud") && this.elements.isEnabled("Armor Hud"))
                    || (name.replace(" ", "").equalsIgnoreCase("TargetHud") && this.elements.isEnabled("Target HUD"))
                    || (name.equalsIgnoreCase("Tab") && this.elements.isEnabled("Tab"));

            el.setEnabled(isElEnabled);
        }
    }
}