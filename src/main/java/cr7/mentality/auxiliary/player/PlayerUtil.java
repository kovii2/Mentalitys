package cr7.mentality.auxiliary.player;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;

public class PlayerUtil {
    public final Player player;
    public Vec3 pos;
    public Vec3 velocity;
    public AABB boundingBox;
    public float yaw;
    public float pitch;
    public boolean onGround;

    public PlayerUtil(Player player, Vec3 pos, Vec3 velocity, AABB boundingBox, float yaw, float pitch, boolean onGround) {
        this.player = player;
        this.pos = pos;
        this.velocity = velocity;
        this.boundingBox = boundingBox;
        this.yaw = yaw;
        this.pitch = pitch;
        this.onGround = onGround;
    }

    public static PlayerUtil projectionOtherPlayer(Player player, int ticks) {
        if (player == null) return null;
        PlayerUtil sim = new PlayerUtil(player, player.position(), player.getDeltaMovement(), player.getBoundingBox(), player.getYRot(), player.getXRot(), player.onGround());
        for (int i = 0; i < ticks; i++) {
            sim.tick();
        }
        return sim;
    }

    public void tick() {
        if (this.pos.y <= -70.0) return;
        double d = this.player.isNoGravity() ? 0.0 : this.player.getAttributeValue(Attributes.GRAVITY);
        BlockPos blockPos = BlockPos.containing(this.pos.x, this.boundingBox.minY - 0.5000001, this.pos.z);
        float friction = this.player.level().getBlockState(blockPos).getBlock().getFriction();
        float f = this.onGround ? friction * 0.91F : 0.91F;
        Vec3 movementInput = this.velocity;
        Vec3 adjusted = net.minecraft.world.entity.Entity.collideBoundingBox(this.player, movementInput, this.boundingBox, this.player.level(), Collections.emptyList());
        if (adjusted.lengthSqr() > 1.0E-7) {this.pos = this.pos.add(adjusted);this.boundingBox = this.boundingBox.move(adjusted);}
        this.onGround = movementInput.y != adjusted.y && movementInput.y < 0.0;
        double q = adjusted.y;
        if (!this.player.isNoGravity()) {q -= d;}
        this.velocity = new Vec3(adjusted.x * f, q * 0.98F, adjusted.z * f);
        AABB box = this.boundingBox.contract(0.001, 0.001, 0.001);
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(box.minX); x < Mth.ceil(box.maxX); x++) {
            for (int y = Mth.floor(box.minY); y < Mth.ceil(box.maxY); y++) {
                for (int z = Mth.floor(box.minZ); z < Mth.ceil(box.maxZ); z++) {
                    mutable.set(x, y, z);
                    BlockState state = this.player.level().getBlockState(mutable);
                    if (state.getBlock() instanceof WebBlock) {
                        this.velocity = this.velocity.multiply(0.25, 0.05, 0.25);
                    }
                }
            }
        }
    }
}
