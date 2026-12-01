package cr7.mentality.auxiliary.render.world.module;

public interface IItemPhysicsState {
    boolean mentality$isOnGround();
    void mentality$setOnGround(boolean onGround);
    int mentality$getEntityId();
    void mentality$setEntityId(int id);
}