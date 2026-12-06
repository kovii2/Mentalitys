package cr7.mentality.kitty.module;

import cr7.mentality.kitty.module.settings.SettingHolder;
import cr7.mentality.kitty.module.settings.impl.BindSetting;
import lombok.Getter;
import lombok.Setter;
import cr7.mentality.Client;
import cr7.mentality.IMinecraft;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventListener;
import cr7.mentality.kitty.display.hud.impl.NotificationHud;
import cr7.mentality.kitty.module.impl.utility.ClientSounds;
import cr7.mentality.auxiliary.math.Animation;

@Getter
@Setter
public abstract class Module extends SettingHolder implements EventListener<Event>, IMinecraft {
    private final String name;
    private final String description;
    private final Category category;
    private final BindSetting bind;
    private boolean state;

    private String subCategory = null;

    private boolean expanded;
    private boolean binding;
    private boolean hidden;

    private final Animation expandAnim = new Animation(0.0F, 0.16F);
    private final Animation bindAnim = new Animation(0.0F, 0.14F);
    private final Animation posXAnim = new Animation(0.0F, 0.22F);
    private final Animation posYAnim = new Animation(0.0F, 0.22F);
    private boolean posInitialized = false;

    public void updatePosition(float targetX, float targetY) {
        if (!posInitialized) {
            posXAnim.setValue(targetX);
            posYAnim.setValue(targetY);
            posInitialized = true;
        }
        posXAnim.setTarget(targetX);
        posYAnim.setTarget(targetY);
        posXAnim.update();
        posYAnim.update();
    }

    public void resetPositionInit() {
        this.posInitialized = false;
    }

    private long shakeStartTime = -1L;


    public Module(String name, String description, Category category) {
        this(name, description, category, BindSetting.UNBOUND);
    }

    public Module(String name, String description, Category category, int defaultKey) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.bind = new BindSetting("Keybind", defaultKey);
    }

    public Module(String name, String description, Category category, String subCategory) {
        this(name, description, category, BindSetting.UNBOUND);
        this.subCategory = subCategory;
    }

    public Module sub(String subCategory) {
        this.subCategory = subCategory;
        return this;
    }

    public boolean hasSubCategory() {
        return subCategory != null && !subCategory.trim().isEmpty();
    }

    public boolean isEnabled() {
        return this.state;
    }

    public boolean isCosmetic() {
        return this.category == Category.COSMETICS;
    }

    public void setEnabled(boolean enabled) {
        setState(enabled);
    }

    public void toggle() {
        setState(!this.state);
    }

    public void setState(boolean state) {
        if (this.state != state) {
            this.state = state;
            if (state) {
                Client.getInstance().getEventManager().register(this);
                onEnable();
            } else {
                Client.getInstance().getEventManager().unregister(this);
                onDisable();
            }

            if (!this.isCosmetic() && !this.name.equalsIgnoreCase("ClickGui") && !this.name.equalsIgnoreCase("Interface")) {
                NotificationHud.onModuleToggle(this.name, state);
                ClientSounds.playToggleSound(state);
            }
        }
    }

    public boolean hasDescription() {
        return description != null && !description.trim().isEmpty();
    }

    public void triggerShake() {
        if (System.currentTimeMillis() - shakeStartTime > 400L) {
            this.shakeStartTime = System.currentTimeMillis();
        }
    }

    public float getShakeOffset() {
        if (shakeStartTime <= 0L) return 0.0F;
        long elapsed = System.currentTimeMillis() - shakeStartTime;
        if (elapsed > 350L) {
            shakeStartTime = -1L;
            return 0.0F;
        }
        float progress = 1.0F - (elapsed / 350.0F);
        return (float) (Math.sin(elapsed * 0.06D) * 3.0F * progress);
    }

    protected void onEnable() {}
    protected void onDisable() {}
    @Override
    public void onEvent(Event event) {}
}