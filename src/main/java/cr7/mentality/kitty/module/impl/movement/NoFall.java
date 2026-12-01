package cr7.mentality.kitty.module.impl.movement;

import cr7.mentality.auxiliary.network.NetworkUtils;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.PacketEvent;
import cr7.mentality.enjoy.event.list.PlayerInputEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

public class NoFall extends Module {

    public final ModeSetting mode = mode("Mode", "Test2", "Test1", "Test2");

    private boolean sendingPacket = false;

    private int ticksToJump = 0;
    private boolean falling = false;
    private boolean jumping = false;
    private long lastFallBackTime = 0;

    private double lastFallDistance;
    private int spoofTicks = -1;
    private int retryCount;
    private boolean receivedTeleport;
    private boolean receivedVelocity;
    private boolean forceJump;
    private int pendingCancels;
    private boolean sentMovePacket;

    public NoFall() {
        super("NoFall", "Отменяет урон от падения", Category.MOVEMENT);
        sub("Rage");
    }

    @Override
    public void onEnable() {
        resetTest1();
        resetTest2();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        resetTest1();
        resetTest2();
        super.onDisable();
    }

    private void resetTest1() {
        ticksToJump = 0;
        falling = false;
        jumping = false;
        lastFallBackTime = 0;
    }

    private void resetTest2() {
        spoofTicks = -1;
        retryCount = 0;
        receivedTeleport = false;
        receivedVelocity = false;
        forceJump = false;
        pendingCancels = 0;
        sentMovePacket = false;
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (!inGame() || player() == null || !event.isPre()) return;
        LocalPlayer player = player();

        if (mode.is("Test1")) {
            falling = player.fallDistance > 3.0F;

            if (ticksToJump > 0) {
                ticksToJump--;
            }

            if (System.currentTimeMillis() - lastFallBackTime > 300) {
                jumping = false;
                ticksToJump = 0;
            }
        }

        if (mode.is("Test2")) {
            this.forceJump = false;
            if (this.isSpoofing()) {
                if (this.receivedTeleport && (this.receivedVelocity || ++this.retryCount > 2)) {
                    this.forceJump = player.onGround();
                    this.resetSpoof();
                    this.lastFallDistance = player.fallDistance;
                    return;
                }

                if (++this.spoofTicks > 12) {
                    this.resetSpoof();
                }
            }

            this.lastFallDistance = player.fallDistance;
        }
    }

    @EventTarget
    public void onInput(PlayerInputEvent event) {
        if (!inGame() || player() == null) return;
        Input current = event.getKeyPresses();
        if (current == null) return;

        if (mode.is("Test1")) {
            if (jumping || ticksToJump == 2) {
                event.setKeyPresses(new Input(
                        current.forward(),
                        current.backward(),
                        current.left(),
                        current.right(),
                        false,
                        current.shift(),
                        current.sprint()
                ));
            } else if (ticksToJump == 1) {
                event.setKeyPresses(new Input(
                        current.forward(),
                        current.backward(),
                        current.left(),
                        current.right(),
                        true,
                        current.shift(),
                        current.sprint()
                ));
            }
        }

        if (mode.is("Test2")) {
            if (this.forceJump) {
                event.setKeyPresses(new Input(
                        current.forward(),
                        current.backward(),
                        current.left(),
                        current.right(),
                        true,
                        current.shift(),
                        current.sprint()
                ));
            }
        }
    }

    @EventTarget
    public void onPacket(PacketEvent event) {
        if (!inGame() || player() == null) return;
        LocalPlayer player = player();

        if (event.isReceive()) {
            Packet<?> packet = event.getPacket();
            if (packet instanceof ClientboundLoginPacket || packet instanceof ClientboundRespawnPacket) {
                resetTest1();
                resetTest2();
                return;
            }
        }

        if (mode.is("Test1")) {
            if (event.isSend()) {
                if (event.getPacket() instanceof ServerboundMovePlayerPacket movePacket) {
                    if (sendingPacket) return;

                    if (falling && movePacket.isOnGround() && ticksToJump == 0) {
                        sendingPacket = true;
                        try {
                            NetworkUtils.sendSilentPacket(new ServerboundMovePlayerPacket.StatusOnly(true, false));
                        } finally {
                            sendingPacket = false;
                        }
                        lastFallBackTime = System.currentTimeMillis();
                        jumping = true;
                    }
                }
            } else if (event.isReceive()) {
                if (event.getPacket() instanceof ClientboundPlayerPositionPacket) {
                    if (jumping) {
                        ticksToJump = 2;
                        jumping = false;
                    }
                }
            }
        }

        if (mode.is("Test2")) {
            if (event.isReceive()) {
                Packet<?> packet = event.getPacket();

                if (packet instanceof ClientboundPlayerPositionPacket) {
                    mc.execute(() -> {
                        if (isSpoofing()) {
                            receivedTeleport = true;
                            receivedVelocity = false;
                        }
                    });
                } else if (packet instanceof ClientboundSetEntityMotionPacket velocityPacket) {
                    mc.execute(() -> {
                        if (receivedTeleport && velocityPacket.id() == player.getId()) {
                            receivedVelocity = true;
                        }
                    });
                }
            } else if (event.isSend()) {
                Packet<?> packet = event.getPacket();

                if (packet instanceof ServerboundMovePlayerPacket) {
                    if (sendingPacket) return;

                    this.sentMovePacket = true;

                    if (this.isSpoofing()) {
                        event.cancel();
                    } else if (this.shouldSpoofGround(player)) {
                        event.cancel();

                        sendingPacket = true;
                        try {
                            if (this.hasNearbyProjectiles(player)) {
                                NetworkUtils.sendSilentPacket(this.createGroundPacket(player.getY() + 0.25));
                                this.startSpoof();
                            } else {
                                NetworkUtils.sendSilentPacket(new ServerboundMovePlayerPacket.StatusOnly(true, player.horizontalCollision));
                                NetworkUtils.sendSilentPacket(ServerboundClientTickEndPacket.INSTANCE);
                                NetworkUtils.sendSilentPacket(this.createGroundPacket(player.getY()));
                                this.pendingCancels = Math.min(4, this.pendingCancels + 1);
                                this.startSpoof();
                            }
                        } finally {
                            sendingPacket = false;
                        }
                    }
                } else if (packet instanceof ServerboundClientTickEndPacket) {
                    if (!this.sentMovePacket && this.pendingCancels > 0) {
                        this.pendingCancels--;
                        event.cancel();
                    }
                    this.sentMovePacket = false;
                }
            }
        }
    }


    private boolean shouldSpoofGround(LocalPlayer player) {
        if (player.onGround() || player.isPassenger() || player.isFallFlying() ||
                player.isInWater() || player.isInLava() || player.getAbilities().flying || player.getAbilities().invulnerable) {
            return false;
        }

        double safeDistance = 3.0;
        try {
            safeDistance = player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
        } catch (Throwable ignored) {}

        return this.lastFallDistance > safeDistance && (player.yo - player.getY() > 0.05);
    }

    private boolean hasNearbyProjectiles(LocalPlayer player) {
        if (mc.level == null) return false;
        return !mc.level.getEntities(
                player,
                player.getBoundingBox().inflate(5.5),
                entity -> entity instanceof AbstractBoat || entity instanceof Shulker
        ).isEmpty();
    }

    private ServerboundMovePlayerPacket createGroundPacket(double y) {
        LocalPlayer player = player();
        return new ServerboundMovePlayerPacket.Pos(
                player.getX(),
                y,
                player.getZ(),
                true,
                player.horizontalCollision
        );
    }

    private boolean isSpoofing() {
        return this.spoofTicks >= 0;
    }

    private void startSpoof() {
        this.resetSpoof();
        this.spoofTicks = 0;
    }

    private void resetSpoof() {
        this.spoofTicks = -1;
        this.retryCount = 0;
        this.receivedTeleport = false;
        this.receivedVelocity = false;
    }
}