package cr7.mentality.cc.utils.rocket;

import java.util.function.UnaryOperator;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class RocketUtil {
    public static final double MARGIN = 1.0E-4;
    public static final double RESIDUAL_FLOOR = 0.003;

    private RocketUtil() {}

    public static Vec3 rocket(Vec3 velocity, Vec3 look) {
        return velocity.scale(0.5).add(look.scale(0.85));
    }

    public static Vec3 threshold(Vec3 velocity, boolean modern) {
        boolean smallHorizontal = velocity.horizontalDistanceSqr() < 9.0E-6;
        return new Vec3(
                modern ? (smallHorizontal ? 0.0 : velocity.x) : (Math.abs(velocity.x) < 0.003 ? 0.0 : velocity.x),
                Math.abs(velocity.y) < 0.003 ? 0.0 : velocity.y,
                modern ? (smallHorizontal ? 0.0 : velocity.z) : (Math.abs(velocity.z) < 0.003 ? 0.0 : velocity.z)
        );
    }

    public static Vec3 travel(Vec3 velocity, Vec3 look, float pitch, double gravityY, double gravity, boolean slowFalling, boolean legacyTrig) {
        return travel(velocity, look, pitch, gravityY, gravity, slowFalling, legacyTrig, legacyTrig);
    }

    public static Vec3 travel(
            Vec3 velocity,
            Vec3 look,
            float pitch,
            double gravityY,
            double gravity,
            boolean slowFalling,
            boolean legacyTrig,
            boolean legacySlowGravity
    ) {
        float radians = pitch * (float) (Math.PI / 180.0);
        double horizontalLook = look.horizontalDistance();
        double speed = velocity.horizontalDistance();
        double lift = legacyTrig ? Mth.cos(radians) : Math.cos(radians);
        lift = lift * lift * Math.min(1.0, look.length() / 0.4);
        if (legacyTrig) {
            lift = (float) lift;
        }

        if (gravityY <= 0.0 && slowFalling) {
            gravity = legacySlowGravity ? 0.01 : Math.min(gravity, 0.01);
        }

        Vec3 result = velocity.add(0.0, gravity * (-1.0 + lift * 0.75), 0.0);
        if (result.y < 0.0 && horizontalLook > 0.0) {
            double conversion = result.y * -0.1 * lift;
            result = result.add(look.x * conversion / horizontalLook, conversion, look.z * conversion / horizontalLook);
        }

        if (radians < 0.0F && horizontalLook > 0.0) {
            double conversion = speed * -Mth.sin(radians) * 0.04;
            result = result.add(-look.x * conversion / horizontalLook, conversion * 3.2, -look.z * conversion / horizontalLook);
        }

        if (horizontalLook > 0.0) {
            result = result.add((look.x / horizontalLook * speed - result.x) * 0.1, 0.0, (look.z / horizontalLook * speed - result.z) * 0.1);
        }

        return result.multiply(0.99F, 0.98F, 0.99F);
    }

    public static double residual(double look, double lastLook, int rockets, double cap) {
        return Math.min(cap, Math.max(RESIDUAL_FLOOR, 0.5 * Math.abs(look - lastLook) * 0.85 * Math.min(rockets, 4)));
    }

    public static RocketResult select(RocketInput input, Double targetSpeed, UnaryOperator<Vec3> collide) {
        if (!finite(input.start())
                || !finite(input.look())
                || !finite(input.lastLook())
                || input.look().lengthSqr() < 1.0E-12
                || input.rockets() <= 0
                || !Double.isFinite(input.gravity())
                || !Double.isFinite(input.residualCap())) {
            return null;
        }

        Vec3 direction = input.look().normalize();
        Vec3 tolerance = new Vec3(
                Math.max(0.0, residual(input.look().x, input.lastLook().x, input.rockets(), input.residualCap()) + input.horizontalExtra() - MARGIN),
                Math.max(0.0, residual(input.look().y, input.lastLook().y, input.rockets(), input.residualCap()) + input.verticalExtra() - MARGIN),
                Math.max(0.0, residual(input.look().z, input.lastLook().z, input.rockets(), input.residualCap()) + input.horizontalExtra() - MARGIN)
        );
        RocketResult best = null;
        boolean skip = input.start().lengthSqr() < input.movementThreshold() * input.movementThreshold();

        for (int startIndex = 0; startIndex < (skip ? 3 : 1); startIndex++) {
            Vec3 start = startIndex == 0
                    ? threshold(input.start(), input.modernClamp())
                    : (startIndex == 1 ? Vec3.ZERO : new Vec3(0.0, input.start().y, 0.0));

            Vec3 extra = startIndex == 0
                    ? tolerance
                    : tolerance.add(
                    0.99 * input.movementThreshold() * 2.0 + input.movementThreshold(),
                    input.movementThreshold() * 2.0,
                    0.99 * input.movementThreshold() * 2.0 + input.movementThreshold()
            );

            for (int lookIndex = 0; lookIndex < 2; lookIndex++) {
                Vec3 boosted = start;
                Vec3 rocketLook = lookIndex == 0 ? input.look() : input.lastLook();

                for (int count = 0; count <= input.rockets(); count++) {
                    if (count > 0) {
                        boosted = rocket(boosted, rocketLook);
                    }

                    Vec3 centre = travel(
                            boosted, input.look(), input.pitch(), input.start().y, input.gravity(), input.slowFalling(), input.legacyTrig(), input.legacySlowGravity()
                    );
                    Vec3 min = centre.subtract(extra);
                    Vec3 max = centre.add(extra);
                    if (input.hardEntity()) {
                        min = new Vec3(Math.min(min.x, 0.0) - 0.05, Math.min(min.y, 0.0), Math.min(min.z, 0.0) - 0.05);
                        max = new Vec3(Math.max(max.x, 0.0) + 0.05, Math.max(max.y, 0.0), Math.max(max.z, 0.0) + 0.05);
                    }

                    Vec3 ray = targetSpeed == null && direction.horizontalDistanceSqr() > 0.01
                            ? alongHorizontalLook(direction, min, max)
                            : alongLook(direction, min, max, targetSpeed);
                    Vec3 velocity = ray != null ? ray : closestToLook(direction, min, max, targetSpeed);
                    Vec3 movement = collide.apply(velocity);

                    if (finite(movement)) {
                        Vec3 steeringMovement = steering(movement, direction);
                        Vec3 steeringDirection = steering(direction, direction);
                        boolean aligned = steeringMovement.lengthSqr() > 1.0E-12
                                && steeringMovement.dot(steeringDirection) > 0.0
                                && steeringMovement.cross(steeringDirection).lengthSqr() <= 1.0E-12;

                        RocketResult candidate = new RocketResult(velocity, movement, centre, min, max, aligned);
                        if (better(candidate, best, direction, targetSpeed)) {
                            best = candidate;
                        }

                        if (count > 0 && boosted.distanceToSqr(rocket(boosted, rocketLook)) < 1.0E-24) {
                            break;
                        }
                    }
                }

                if (input.look().distanceToSqr(input.lastLook()) < 1.0E-24) {
                    break;
                }
            }
        }

        return best;
    }

    public static Vec3 alongLook(Vec3 direction, Vec3 min, Vec3 max, Double targetSpeed) {
        double low = 0.0;
        double high = Double.POSITIVE_INFINITY;

        for (int axis = 0; axis < 3; axis++) {
            double component = axis == 0 ? direction.x : (axis == 1 ? direction.y : direction.z);
            double a = axis == 0 ? min.x : (axis == 1 ? min.y : min.z);
            double b = axis == 0 ? max.x : (axis == 1 ? max.y : max.z);
            if (Math.abs(component) < 1.0E-10) {
                if (a > 0.0 || b < 0.0) {
                    return null;
                }
            } else {
                low = Math.max(low, Math.min(a / component, b / component));
                high = Math.min(high, Math.max(a / component, b / component));
            }
        }

        return Double.isFinite(high) && !(high <= 0.0) && !(high < low)
                ? direction.scale(targetSpeed == null ? high : Mth.clamp(targetSpeed, low, high))
                : null;
    }

    public static Vec3 alongHorizontalLook(Vec3 direction, Vec3 min, Vec3 max) {
        double horizontal = direction.horizontalDistance();
        Vec3 heading = new Vec3(direction.x / horizontal, 0.0, direction.z / horizontal);
        Vec3 ray = alongLook(heading, new Vec3(min.x, Double.NEGATIVE_INFINITY, min.z), new Vec3(max.x, Double.POSITIVE_INFINITY, max.z), null);
        if (ray == null) {
            return null;
        }

        double desiredY = ray.horizontalDistance() * direction.y / horizontal;
        return new Vec3(ray.x, Mth.clamp(desiredY, min.y, max.y), ray.z);
    }

    public static Vec3 closestToLook(Vec3 direction, Vec3 min, Vec3 max, Double targetSpeed) {
        if (targetSpeed != null) {
            return clamp(direction.scale(targetSpeed), min, max);
        }

        if (!(direction.horizontalDistanceSqr() > 0.01)) {
            double low = 0.0;
            double high = Math.sqrt(Math.max(min.x * min.x, max.x * max.x) + Math.max(min.y * min.y, max.y * max.y) + Math.max(min.z * min.z, max.z * max.z)) + 1.0;

            for (int iteration = 0; iteration < 48; iteration++) {
                double t = (low + high) * 0.5;
                double x = direction.x * t;
                double y = direction.y * t;
                double z = direction.z * t;
                double derivative = (x - Mth.clamp(x, min.x, max.x)) * direction.x
                        + (y - Mth.clamp(y, min.y, max.y)) * direction.y
                        + (z - Mth.clamp(z, min.z, max.z)) * direction.z;
                if (derivative <= 1.0E-14) {
                    low = t;
                } else {
                    high = t;
                }
            }

            return clamp(direction.scale(low), min, max);
        } else {
            Vec3 best = null;
            double bestAlignment = -2.0;
            double bestProgress = Double.NEGATIVE_INFINITY;
            double horizontal = direction.horizontalDistance();

            for (int corner = 0; corner < 4; corner++) {
                double x = (corner & 1) == 0 ? min.x : max.x;
                double z = (corner & 2) == 0 ? min.z : max.z;
                double speed = Math.hypot(x, z);
                double progress = (x * direction.x + z * direction.z) / horizontal;
                double alignment = speed > 1.0E-10 ? progress / speed : -2.0;
                if (alignment > bestAlignment + 1.0E-12 || Math.abs(alignment - bestAlignment) <= 1.0E-12 && progress > bestProgress) {
                    bestAlignment = alignment;
                    bestProgress = progress;
                    best = new Vec3(x, Mth.clamp(progress * direction.y / horizontal, min.y, max.y), z);
                }
            }

            return best;
        }
    }

    public static boolean better(RocketResult candidate, RocketResult best, Vec3 direction, Double targetSpeed) {
        if (best == null) {
            return true;
        }

        if (targetSpeed != null) {
            return candidate.movement().distanceToSqr(direction.scale(targetSpeed)) < best.movement().distanceToSqr(direction.scale(targetSpeed));
        }

        if (candidate.aligned() != best.aligned()) {
            return candidate.aligned();
        }

        Vec3 movement = steering(candidate.movement(), direction);
        Vec3 bestMovement = steering(best.movement(), direction);
        Vec3 heading = steering(direction, direction).normalize();
        double speed = movement.length();
        double bestSpeed = bestMovement.length();
        double alignment = speed > 1.0E-10 ? movement.dot(heading) / speed : -2.0;
        double bestAlignment = bestSpeed > 1.0E-10 ? bestMovement.dot(heading) / bestSpeed : -2.0;
        return Math.abs(alignment - bestAlignment) > 1.0E-8 ? alignment > bestAlignment : movement.dot(heading) > bestMovement.dot(heading);
    }

    public static Vec3 steering(Vec3 movement, Vec3 direction) {
        return direction.horizontalDistanceSqr() > 0.01 ? new Vec3(movement.x, 0.0, movement.z) : movement;
    }

    public static Vec3 clamp(Vec3 v, Vec3 min, Vec3 max) {
        return new Vec3(Mth.clamp(v.x, min.x, max.x), Mth.clamp(v.y, min.y, max.y), Mth.clamp(v.z, min.z, max.z));
    }

    public static boolean finite(Vec3 v) {
        return v != null && Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z);
    }
}