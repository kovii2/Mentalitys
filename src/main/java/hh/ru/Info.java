package hh.ru;


import net.minecraft.client.multiplayer.ServerData;

import static cr7.mentality.IMinecraft.mc;

public class Info {
    public static final String NAME = "Sosiski";
    public static final String Version = "dev";
    public static final String User = "Kvass";
    public static String getIP() {
        if (mc.level == null) {return " В Меню";}
        if (mc.isLocalServer()) {return " В СолоМире";}
        ServerData data = mc.getCurrentServer();
        if (data != null) {return " На серве:"+ data.ip;}
        return " В Меню";
    }
}
