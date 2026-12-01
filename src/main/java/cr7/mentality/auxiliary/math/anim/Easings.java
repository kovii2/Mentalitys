package cr7.mentality.auxiliary.math.anim;

public final class Easings {

    public interface Easing {
        double ease(double value);
        default float easef(float value) { return (float) ease(value); }
    }

    public static final String[] NAMES = {
            "Linear", "QuadOut", "QuadInOut", "CircOut", "BackOut"
    };

    public static final Easing LINEAR = v -> v;
    public static final Easing QUAD_OUT = v -> 1.0D - Math.pow(1.0D - v, 2.0D);
    public static final Easing QUAD_IN_OUT = v -> v < 0.5D ? 2.0D * v * v : 1.0D - Math.pow(-2.0D * v + 2.0D, 2.0D) / 2.0D;
    public static final Easing CIRC_OUT = v -> Math.sqrt(1.0D - Math.pow(v - 1.0D, 2.0D));
    public static final Easing BACK_OUT = v -> 1.0D + 2.70158D * Math.pow(v - 1.0D, 3.0D) + 1.70158D * Math.pow(v - 1.0D, 2.0D);
    public static final Easing BACK_IN_OUT = d -> d < 0.5 ? Math.pow(2.0 * d, 2.0) * (7.189819 * d - 2.5949095) / 2.0 : (Math.pow(2.0 * d - 2.0, 2.0) * (3.5949095 * (d * 2.0 - 2.0) + 2.5949095) + 2.0) / 2.0;
    public static final Easing BOUNCE_OUT = d -> {
        if (d < 1.0 / 2.75) {return 7.5625 * Math.pow(d, 2.0);
        } else if (d < 2.0 / 2.75) {return 7.5625 * Math.pow(d - 1.5 / 2.75, 2.0) + 0.75;
        } else {return d < 2.5 / 2.75 ? 7.5625 * Math.pow(d - 2.25 / 2.75, 2.0) + 0.9375 : 7.5625 * Math.pow(d - 2.625 / 2.75, 2.0) + 0.984375;
        }
    };
    public static final Easing BOUNCE_IN_OUT = d -> d < 0.5 ? (1.0 - BOUNCE_OUT.ease(1.0 - 2.0 * d)) / 2.0 : (1.0 + BOUNCE_OUT.ease(2.0 * d - 1.0)) / 2.0;
    public static float ease(String name, float value) {
        if (name == null || name.equalsIgnoreCase("Linear")) return value;
        return switch (name) {
            case "QuadOut" -> QUAD_OUT.easef(value);
            case "QuadInOut" -> QUAD_IN_OUT.easef(value);
            case "CircOut" -> CIRC_OUT.easef(value);
            case "BackOut" -> BACK_OUT.easef(value);
            default -> value;
        };
    }
}