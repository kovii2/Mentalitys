package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.enjoy.event.list.MoveEvent;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import lombok.Getter;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.UpdateVelocityEvent;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import net.minecraft.world.phys.Vec3;


@Getter
public class AirStuck extends Module {

    public final ModeSetting mode = mode("Mode", "CancelPacket", "Motion", "CancelPacket","Test");
    public final CheckBox sss = checkbox("TestMode",false).visible(()->mode.is("CancelPacket"));
    public AirStuck() {
        super("AirStuck", "Замораживает тебя как глыбу", Category.UTILITY);sub("Player");
    }
    private float yaws;
    private float pitchs;
    private float bodyYaws;
    private boolean state;
    private boolean releasing;
    Vec3 velocity = new Vec3(0.0, 0.0, 0.0);
    Vec3 pos = new Vec3(0.0, 0.0, 0.0);
    @EventTarget
    public void onTravel(UpdateVelocityEvent event) {
        if(!mode.is("Motion")) return;
        event.cancel();
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (!event.isSend()) return;

        if (event.is(ServerboundMovePlayerPacket.class)&& !sss.get() && mode.getValue().equalsIgnoreCase("CancelPacket")) {
            event.cancel();
        }
    }
    @EventTarget
    public void onMove(MoveEvent event){
        if (mc.player != null) {
            if ( !(mc.player.fallDistance < 0.1)) {
                if (!this.mode.is("Test") || !this.releasing) {this.save();
                    event.setX(0.0);
                    event.setY(0.0);
                    event.setZ(0.0);
                    event.setCancelled(true);
                    if (this.mode.is("CancelPacket") && this.sss.getValue() && mc.player.tickCount % 10 == 0) {mc.player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(mc.player.onGround(), mc.player.horizontalCollision));}
                    mc.player.setDeltaMovement(Vec3.ZERO);
                }
            }
        }
    }

    private void save() {
        boolean flag = this.state;
        float f = this.bodyYaws;
        float f2;
        if (!flag) {this.state = true;
            Vec3 vec3d = mc.player.getKnownMovement();this.pos = vec3d;
            LocalPlayer clientPlayerEntity = mc.player;boolean flag2 = mc.player.onGround();
            Vec3 vec3d2 = Vec3.ZERO;clientPlayerEntity.setOnGroundWithMovement(flag2, vec3d2);
            double d = mc.player.getDeltaMovement().x;
            double d2 = mc.player.getDeltaMovement().y;
            double d3 = mc.player.getDeltaMovement().z;
            Vec3 vec3d3 = new Vec3(d, d2, d3);this.velocity = vec3d3;
            LocalPlayer clientPlayerEntity2 = mc.player;
            Vec3 vec3d4 = Vec3.ZERO;clientPlayerEntity2.setDeltaMovement(vec3d4);
            float f3 = mc.player.getYRot();this.yaws = f3;float f4 = mc.player.getXRot();this.pitchs = f4;f2 = mc.player.yBodyRot;
        } else {f2 = f;}
        this.bodyYaws = f2;
    }
    @Override
    public void onDisable(){super.onDisable();   this.state = false;}

}