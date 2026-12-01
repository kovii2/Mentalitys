package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

public class ExtraTab extends Module {

    public static ExtraTab INSTANCE;

    public final SliderSetting playersPerColumn = slider("Игроков в разделе", 30.0F, 15.0F, 40.0F, 1);
    public final SliderSetting maxColumns = slider("Макс. разделов", 4.0F, 1.0F, 7.0F, 1);


    public ExtraTab() {
        super("ExtraTab", "Настройка таба", Category.UTILITY);sub("Misc");
        INSTANCE = this;
    }

    public int getPlayersPerColumn() {
        return  playersPerColumn.getValue().intValue();
    }

    public int getMaxColumns() {
        return  maxColumns.getValue().intValue();
    }

    public long getMaxPlayers() {
        return (long) getPlayersPerColumn() * getMaxColumns();
    }

}