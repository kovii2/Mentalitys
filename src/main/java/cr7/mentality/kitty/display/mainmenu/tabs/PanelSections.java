package cr7.mentality.kitty.display.mainmenu.tabs;

import cr7.mentality.kitty.display.mainmenu.PanelLapState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


public final class PanelSections {

    private static final Map<PanelLapState.Tab, PanelTab> SECTIONS = new LinkedHashMap<>();

    static {
        register(new CosmeticsTab());
        register(new AutoBuyTab());
        register(new AccountsTab());
        register(new SettingsTab());
        register(new InterfaceTab());
    }

    private PanelSections() {
    }

    public static void register(PanelTab tab) {
        SECTIONS.put(tab.getTab(), tab);
    }

    public static PanelTab get(PanelLapState.Tab tab) {
        return SECTIONS.get(tab);
    }


    public static List<PanelTab> sidebarTabs() {
        return windowTabs();
    }


    public static List<PanelTab> windows() {
        return windowTabs();
    }

    private static List<PanelTab> windowTabs() {
        List<PanelTab> out = new ArrayList<>();
        for (PanelTab tab : SECTIONS.values()) {
            if (tab.isDropdownWindow()) out.add(tab);
        }
        return List.copyOf(out);
    }

    public static Collection<PanelTab> all() {
        return List.copyOf(SECTIONS.values());
    }
}
