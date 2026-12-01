package cr7.mentality.enjoy.event.list;

import cr7.mentality.enjoy.event.Event;
import lombok.Getter;
import net.minecraft.world.InteractionHand;

@Getter
public final class ItemsUseEvent extends Event {

    private final Stage stage;
    private final InteractionHand hand;
    public ItemsUseEvent(Stage stage) {
        this(stage, null);
    }

    public ItemsUseEvent(Stage stage, InteractionHand hand) {
        this.stage = stage;
        this.hand = hand;
    }

    public enum Stage {
        Start,
        Use
    }
}