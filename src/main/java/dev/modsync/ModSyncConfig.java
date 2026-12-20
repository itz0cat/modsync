package dev.modsync;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

public final class ModSyncConfig {
    public static final int DEFAULT_PORT = 25580;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("modsync.json");

    private int defaultPort;
    private final Map<String, Integer> ports;
    private final Set<String> trustedServers;

    private ModSyncConfig(int defaultPort, Map<String, Integer> ports, Set<String> trustedServers) {
        this.defaultPort = defaultPort;
        this.ports = ports;
        this.trustedServers = trustedServers;
    }

    public static ModSyncConfig load() {
        if (!Files.exists(CONFIG_PATH)) {
            ModSyncConfig defaults = new ModSyncConfig(DEFAULT_PORT, new LinkedHashMap<>(), new LinkedHashSet<>());
            defaults.save();
            return defaults;
        }
        try {
            String raw = Files.readString(CONFIG_PATH, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(raw).getAsJsonObject();

            int defaultPort = DEFAULT_PORT;
            if (root.has("defaultPort") && root.get("defaultPort").isJsonPrimitive()) {
                int p = root.get("defaultPort").getAsInt();
                if (p >= 1 && p <= 65535) {
                    defaultPort = p;
                }
            }

            Map<String, Integer> ports = new LinkedHashMap<>();
            if (root.has("ports") && root.get("ports").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("ports").entrySet()) {
                    if (entry.getValue().isJsonPrimitive()) {
                        String key = normalizeHost(entry.getKey());
                        int p = entry.getValue().getAsInt();
                        if (!key.isEmpty() && p >= 1 && p <= 65535) {
                            ports.put(key, p);
                        }
                    }
                }
            }

            Set<String> trusted = new LinkedHashSet<>();
            if (root.has("trustedServers") && root.get("trustedServers").isJsonArray()) {
                for (JsonElement el : root.getAsJsonArray("trustedServers")) {
                    if (el.isJsonPrimitive()) {
                        String host = normalizeHost(el.getAsString());
                        if (!host.isEmpty()) {
                            trusted.add(host);
                        }
                    }
                }
            }

            return new ModSyncConfig(defaultPort, ports, trusted);
        } catch (Exception e) {
            ModSyncClient.LOGGER.error("Failed to read {}: {}", CONFIG_PATH, e.getMessage());
            return new ModSyncConfig(DEFAULT_PORT, new LinkedHashMap<>(), new LinkedHashSet<>());
        }
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("defaultPort", defaultPort);

            JsonObject portsObj = new JsonObject();
            for (Map.Entry<String, Integer> entry : ports.entrySet()) {
                portsObj.addProperty(entry.getKey(), entry.getValue());
            }
            root.add("ports", portsObj);

            JsonArray trustedArr = new JsonArray();
            for (String host : trustedServers) {
                trustedArr.add(host);
            }
            root.add("trustedServers", trustedArr);

            Files.writeString(CONFIG_PATH, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ModSyncClient.LOGGER.error("Failed to write {}: {}", CONFIG_PATH, e.getMessage());
        }
    }

    public int serverCount() {
        return trustedServers.size();
    }

    public int getPortForHost(String host) {
        String key = normalizeHost(host);
        return ports.getOrDefault(key, defaultPort);
    }

    /**
     * Derives the plain-HTTP manifest URL for a server host:
     * http://<server host>:<port>/modsync.json
     */
    public String buildManifestUrl(String rawServerAddress) {
        String host = extractHost(rawServerAddress);
        int port = getPortForHost(host);
        String formattedHost = host.contains(":") && !host.startsWith("[") ? "[" + host + "]" : host;
        return "http://" + formattedHost + ":" + port + "/modsync.json";
    }

    public boolean isTrusted(String host) {
        return trustedServers.contains(normalizeHost(host));
    }

    public void markTrusted(String host) {
        String key = normalizeHost(host);
        if (!key.isEmpty()) {
            trustedServers.add(key);
            save();
        }
    }

    public static String extractHost(String rawAddress) {
        if (rawAddress == null) {
            return "";
        }
        String trimmed = rawAddress.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return "";
        }
        if (trimmed.startsWith("[")) {
            int close = trimmed.indexOf(']');
            if (close > 0) {
                return trimmed.substring(0, close + 1);
            }
            return trimmed;
        }
        int colon = trimmed.indexOf(':');
        if (colon > 0 && trimmed.indexOf(':', colon + 1) == -1) {
            return trimmed.substring(0, colon);
        }
        return trimmed;
    }

    private static String normalizeHost(String address) {
        return extractHost(address);
    }
}
