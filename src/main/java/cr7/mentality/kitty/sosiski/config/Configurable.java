package cr7.mentality.kitty.sosiski.config;

import com.google.gson.JsonObject;

public interface Configurable {


    default String getConfigKey() {
        return getClass().getSimpleName().toLowerCase();
    }

    JsonObject saveConfig();


    void loadConfig(JsonObject json);
}