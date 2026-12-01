package cr7.mentality.cc.utils;

import cr7.mentality.kitty.module.settings.EnumChoice;

public enum CorrectionMode implements EnumChoice {
    SILENT("Silent"),
    STRICT("Strict"),
    CLIENT("Client"),
    TARGET("Target");

    private final String title;

    CorrectionMode(String title) {
        this.title = title;
    }

    @Override
    public String getRenderName() {
        return title;
    }

    public static CorrectionMode fromString(String name) {
        if (name == null || name.equalsIgnoreCase("Default")) return null;
        for (CorrectionMode mode : values()) {
            if (mode.name().equalsIgnoreCase(name) || mode.title.equalsIgnoreCase(name)) {
                return mode;
            }
        }
        return null;
    }
}