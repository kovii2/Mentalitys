package cr7.mentality.enjoy.event.list;

import lombok.Getter;
import lombok.Setter;
import cr7.mentality.enjoy.event.Event;


@Getter
@Setter
public class PreMotionEvent extends Event {
    private double posX;
    private double posY;
    private double posZ;
    private float yaw;
    private float pitch;
    private boolean onGround;
    private boolean horizontalCollision;

    public PreMotionEvent set(double posX, double posY, double posZ, float yaw, float pitch, boolean onGround, boolean horizontalCollision) {
        this.setCancelled(false);
        this.posX = posX;
        this.posY = posY;
        this.posZ = posZ;
        this.yaw = yaw;
        this.pitch = pitch;
        this.onGround = onGround;
        this.horizontalCollision = horizontalCollision;
        return this;
    }
}