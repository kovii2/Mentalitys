package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.display.hud.HudElement;
import cr7.mentality.kitty.display.hud.HudManager;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.UiSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

import java.util.List;

public final class Interface extends Module {

    public final SliderSetting scale = slider("Scale", 1.0F, 0.5F, 1.5F, 0.05F);
    public final SliderSetting proz = slider("Alpha", 0.6F, 0.0F, 1.0F, 0.1F);
    public final SliderSetting saturation = slider("Saturation", 0.0F, 0.0F, 1.0F, 0.05F).visible(()->proz.get()>0);

    public final UiSetting elements = register(new UiSetting(
            "Elements",
            List.of("Watermark", "Info", "Target HUD", "Keybinds", "Potions", "Notifications", "Armor Hud", "Music"),
            "Watermark", "Info", "Target HUD", "Keybinds", "Potions", "Notifications", "Armor Hud", "Scoreboard",
            "Music", "Cooldowns", "Staff", "ArrayList"
    ));

    public Interface() {
        super("Interface", "Интерфейс", Category.RENDER);
        sub("Display");
        setHidden(true);
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public void toggle() {
    }

    @Override
    public void setEnabled(boolean enabled) {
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
        manager.setSnappingEnabled(true);
        manager.setCollisionsEnabled(true);
        manager.setShowGuidelines(true);
        manager.setHudScale(this.scale.getValue());
        manager.setHudalpha(this.proz.get());
        manager.setHudSaturation(this.saturation.get());

        for (HudElement el : manager.getElements()) {
            el.setEnabled(isElementEnabled(el));
        }
    }

    public void applyHudState() {
        updateHudState();
    }

    public boolean isElementEnabled(HudElement element) {
        return element != null && this.elements.isEnabled(resolveModeName(element.getName()));
    }

    public void toggleElement(HudElement element) {
        if (element == null) return;
        this.elements.toggle(resolveModeName(element.getName()));
        updateHudState();
    }

    private String resolveModeName(String name) {
        String compact = name.replace(" ", "");
        if (compact.equalsIgnoreCase("ArmorHud")) return "Armor Hud";
        if (compact.equalsIgnoreCase("TargetHud")) return "Target HUD";
        if (name.equalsIgnoreCase("HotKeys")) return "Keybinds";
        return name;
    }
}
