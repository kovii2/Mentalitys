package cr7.mentality.enjoy.event.list;

import cr7.mentality.enjoy.event.Event;
import lombok.Generated;
import net.minecraft.world.inventory.ContainerInput;

public class ClickEvent extends Event {
    public final int containerId;
    public final int slot;
    public final int button;
    public final ContainerInput containerInput;
    public final Type type;
    public static boolean skip;

    @Generated
    public int getContainerId() {
        return this.containerId;
    }

    @Generated
    public int getSlot() {
        return this.slot;
    }

    @Generated
    public int getButton() {
        return this.button;
    }

    @Generated
    public ContainerInput getContainerInput() {
        return this.containerInput;
    }

    @Generated
    public Type getType() {
        return this.type;
    }

    @Generated
    public ClickEvent(int containerId, int slot, int button, ContainerInput containerInput, Type type) {
        this.containerId = containerId;
        this.slot = slot;
        this.button = button;
        this.containerInput = containerInput;
        this.type = type;
    }
    public enum Type {
        PRE,
        POST;
    }

}

