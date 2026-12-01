package cr7.mentality.kitty.module.settings;

public interface EnumChoice {

    default String getRenderName() {
        return ((Enum<?>) this).name();
    }


    default boolean isDefaultEnabled() {
        return false;
    }
}