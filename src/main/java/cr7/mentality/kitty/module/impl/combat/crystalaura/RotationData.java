package cr7.mentality.kitty.module.impl.combat.crystalaura;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class RotationData {
    private float yaw;
    private float pitch;
    public RotationData(Vec3 target, Vec3 eyes) {
        double diffX = target.x - eyes.x;
        double diffY = target.y - eyes.y;
        double diffZ = target.z - eyes.z;
        double diffXZ = Math.sqrt(diffX * diffX + diffZ * diffZ);

        this.yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(diffZ, diffX)) - 90.0F);
        this.pitch = Mth.wrapDegrees((float) -Math.toDegrees(Math.atan2(diffY, diffXZ)));
    }

    public float getYaw() { return yaw; }
    public float getPitch() { return pitch; }
    public void setYaw(float yaw) { this.yaw = yaw; }
    public void setPitch(float pitch) { this.pitch = pitch; }

}