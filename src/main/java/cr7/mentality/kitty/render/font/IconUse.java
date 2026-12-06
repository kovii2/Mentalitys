package cr7.mentality.kitty.render.font;

import lombok.Getter;

public enum IconUse {
    LOGO("a"),
    FIGHT("b"),
    MOVEMENT("c"),
    RENDER("d"),
    PLAYER("e"),
    MISC("f"),
    SCRIPT("g"),
    SEARCH("h"),
    CHECK("i"),
    DOWN("j"),
    UP("k"),
    CUBE("l"),
    GLOBE("m"),
    PERSONS("n"),
    GEAR("o"),
    EXIT("p"),
    ADD("q"),
    REFRESH("r"),
    MICROSOFT("s"),
    STAR("t"),
    CROSS("u"),
    HOME("v"),
    KEYBOARD("w"),
    COMPASS("x"),
    BACK("z"),
    INFO("A"),
    WARN("B"),
    POTION("C"),
    CLOCK("D"),
    SPUTNIK("E"),
    GROUP("F"),
    LINK("y"),
    KEYBIND("G"),
    ADDFRIEND("H"),
    REMOVEFRIEND("I"),
    STAFF("J"),
    ONMODULE("L"),
    OFFMODULE("K"),
    WORLD("M"),
    BPS("N"),
    TPS("O"),
    FPS("Q"),
    CORD("R"),
    PING("S"),

    CHEVRON_RIGHT_V2("1", true),
    TRANSFER_V2("2", true),
    DUPLICATE_V2("4", true),
    WINDOW_V2("3", true),
    GLOBE_V2("5", true),
    CUBE_V2("K", true),
    XZ_KUBICK_IN_AROW("6", true),
    DOMIV_V2("7", true),
    SWORDS_V2("8", true),
    FEATHER_V2("9", true),
    USER_V2(":", true),
    BELL_V2("H", true),
    GRID_2X2_V2("A", true),
    LAYERS_V2("B", true),
    GRID_V2(";", true),
    LIST_V2("D", true),
    CHECK_V2("S", true),
    APERTURE_V2("E", true),
    BADGE_V2("F", true),
    HEART_V2("O", true),
    HOME_V2("G", true),
    GEAR_V2("I", true),
    NETWORK_V2("J", true),
    CROSSHAIR_V2("L", true),
    CROSS_V2("M", true),
    COLOR_PICKER_V2("N", true),
    SHIELDS_V2("P", true),
    ARROW_DOWN_V2("Q", true),
    CHEVRON_UP_V2("R", true),
    CHEVRON_DOWN_V2("T", true);

    @Getter
    public final String glyph;
    public final boolean alt;

    IconUse(String glyph) {this(glyph, false);}

    IconUse(String glyph, boolean alt) {
        this.glyph = glyph;
        this.alt = alt;
    }

    @Override
    public String toString() {return this.glyph;}
}