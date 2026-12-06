package cr7.mentality.auxiliary.render.state;

public interface IItemPhysicsState {
    boolean mentality$isOnGround();
    void mentality$setOnGround(boolean onGround);
    int mentality$getEntityId();
    void mentality$setEntityId(int id);
}