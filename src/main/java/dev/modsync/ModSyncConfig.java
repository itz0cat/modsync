package dev.modsync;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;

public final class ModSyncConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("modsync.json");

    private final Map<String, String> servers;

    private ModSyncConfig(Map<String, String> servers) {
        this.servers = servers;
    }

    public static ModSyncConfig load() {
        if (!Files.exists(CONFIG_PATH)) {
            ModSyncConfig empty = new ModSyncConfig(new LinkedHashMap<>());
            empty.save();
            return empty;
        }
        try {
            String raw = Files.readString(CONFIG_PATH, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
            Map<String, String> map = new LinkedHashMap<>();
            if (root.has("servers") && root.get("servers").isJsonObject()) {
                JsonObject serversObj = root.getAsJsonObject("servers");
                for (Map.Entry<String, JsonElement> entry : serversObj.entrySet()) {
                    if (entry.getValue().isJsonPrimitive()) {
                        String key = normalizeAddress(entry.getKey());
                        String val = entry.getValue().getAsString().trim();
                        if (!key.isEmpty() && !val.isEmpty()) {
                            map.put(key, val);
                        }
                    }
                }
            }
            return new ModSyncConfig(map);
        } catch (Exception e) {
            ModSyncClient.LOGGER.error("Failed to read {}: {}", CONFIG_PATH, e.getMessage());
            return new ModSyncConfig(new LinkedHashMap<>());
        }
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            JsonObject root = new JsonObject();
            JsonObject serversObj = new JsonObject();
            for (Map.Entry<String, String> entry : servers.entrySet()) {
                serversObj.addProperty(entry.getKey(), entry.getValue());
            }
            root.add("servers", serversObj);
            Files.writeString(CONFIG_PATH, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ModSyncClient.LOGGER.error("Failed to write {}: {}", CONFIG_PATH, e.getMessage());
        }
    }

    public int serverCount() {
        return servers.size();
    }

    public Optional<String> findManifestUrl(String rawAddress) {
        if (rawAddress == null || rawAddress.isBlank()) {
            return Optional.empty();
        }
        String normalized = normalizeAddress(rawAddress);
        String direct = servers.get(normalized);
        if (direct != null) {
            return Optional.of(direct);
        }
        if (normalized.endsWith(":25565")) {
            String stripped = normalized.substring(0, normalized.length() - 6);
            String found = servers.get(stripped);
            if (found != null) {
                return Optional.of(found);
            }
        } else {
            String found = servers.get(normalized + ":25565");
            if (found != null) {
                return Optional.of(found);
            }
        }
        return Optional.empty();
    }

    private static String normalizeAddress(String address) {
        return address.trim().toLowerCase(Locale.ROOT);
    }
}
