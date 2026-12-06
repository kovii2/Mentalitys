package cr7.mentality.kitty.module.impl.movement.speed;

import cr7.mentality.Client;
import cr7.mentality.auxiliary.client.clients.Targets;
import cr7.mentality.auxiliary.player.MoveUtility;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.impl.combat.AuraModule;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;
import cr7.mentality.kitty.module.settings.impl.choice.Choice;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class SpeedTargetSpeed extends Choice {

    public final SliderSetting targetSpeedValue = slider("Скорость", 8.0F, 1.0F, 20.0F, 0.1F);
    public final SliderSetting targetSpeedRange = slider("Дистанция", 4.0F, 1.0F, 12.0F, 0.1F);
    public final CheckBox targetSpeedRequireMoving = checkbox("Только в движении", true);

    public final CheckBox overtake = checkbox("Перегон", false);
    public final SliderSetting overtakeTicks = slider("Тиков перегона", 10.0F, 1.0F, 50.0F, 1.0F, overtake::getValue);

    public SpeedTargetSpeed() {
        super("Target Speed");
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof PlayerTickEvent tick && tick.getPhase() == PlayerTickEvent.Phase.PRE) {
            handleTargetSpeed();
        }
    }

    private void handleTargetSpeed() {
        if (mc.player == null || mc.level == null) return;

        if (Client.INSTANCE == null || Client.INSTANCE.moduleManager == null) return;
        AuraModule aura = (AuraModule) Client.INSTANCE.moduleManager.getAuraModule();
       if (aura == null || !aura.isEnabled()) {
           return;
       }

        LivingEntity target = Targets.getCurrentTarget();
        if (target == null || !target.isAlive() || target.isDeadOrDying() || target.isRemoved()) {
            return;
        }

        if (target instanceof Player player && Targets.isFriend(player)) {
            return;
        }

        double dx = target.getX() - mc.player.getX();
        double dz = target.getZ() - mc.player.getZ();
        double distSq = dx * dx + dz * dz;
        double maxRangeSq = targetSpeedRange.getValue() * targetSpeedRange.getValue();

        if (distSq > maxRangeSq) {
            return;
        }

        if (targetSpeedRequireMoving.getValue()) {
            if (!MoveUtility.isMoving()) {
                Vec3 vel = mc.player.getDeltaMovement();
                if (Math.hypot(vel.x, vel.z) < 0.01) {
                    return;
                }
            }
        }

        Vec3 targetPos = target.position();

        if (overtake.getValue()) {
            Vec3 targetVel = target.getDeltaMovement();
            float ticks = overtakeTicks.getValue();
            targetPos = targetPos.add(targetVel.x * ticks, 0.0D, targetVel.z * ticks);
        }

        Vec3 playerPos = mc.player.position();
        double toX = targetPos.x - playerPos.x;
        double toZ = targetPos.z - playerPos.z;
        double len = Math.hypot(toX, toZ);

        if (len > 0.001D) {
            double finalSpeed = targetSpeedValue.getValue() * 0.01D;
            double addX = (toX / len) * finalSpeed;
            double addZ = (toZ / len) * finalSpeed;

            mc.player.setDeltaMovement(
                    mc.player.getDeltaMovement().add(addX, 0.0D, addZ)
            );
        }
    }
}