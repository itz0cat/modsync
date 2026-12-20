package dev.modsync;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ModSyncClient implements ClientModInitializer {
    public static final String MOD_ID = "modsync";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static ModSyncConfig config;

    @Override
    public void onInitializeClient() {
        config = ModSyncConfig.load();
        LOGGER.info("ModSync initialized ({} server mapping(s) loaded).", config.serverCount());
    }

    public static ModSyncConfig getConfig() {
        if (config == null) {
            config = ModSyncConfig.load();
        }
        return config;
    }

    public static void reloadConfig() {
        config = ModSyncConfig.load();
    }
}
