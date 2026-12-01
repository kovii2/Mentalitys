package cr7.mentality.kitty.module;

import lombok.Getter;
import lombok.RequiredArgsConstructor;



@Getter
@RequiredArgsConstructor
public enum Category {
    COMBAT("Combat"),
    MOVEMENT("Movement"),
    RENDER("Render"),
    UTILITY("Utility"),
    COSMETICS("Cosmetics");

    private final String displayName;
}