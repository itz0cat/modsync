package dev.modsync;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class ManifestFetcher {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private ManifestFetcher() {
    }

    public static CompletableFuture<List<ManifestEntry>> fetchAsync(String url) {
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Invalid manifest URL: " + url, e));
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("Manifest URL must use HTTPS: " + url));
        }

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .header("User-Agent", "ModSync/1.0.1")
                .GET()
                .build();

        return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    int status = response.statusCode();
                    if (status < 200 || status >= 300) {
                        throw new IllegalStateException("Manifest request failed with HTTP " + status);
                    }
                    return parse(response.body());
                });
    }

    private static List<ManifestEntry> parse(String json) {
        JsonElement root = JsonParser.parseString(json);
        if (!root.isJsonArray()) {
            throw new IllegalStateException("Manifest JSON must be an array.");
        }
        JsonArray array = root.getAsJsonArray();
        List<ManifestEntry> entries = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            JsonElement element = array.get(i);
            if (!element.isJsonObject()) {
                throw new IllegalStateException("Manifest entry at index " + i + " is not an object.");
            }
            JsonObject obj = element.getAsJsonObject();
            String modId = readString(obj, "modId");
            String slug = readString(obj, "slug");
            String version = readString(obj, "version");
            if (modId.isEmpty() || slug.isEmpty()) {
                throw new IllegalStateException("Manifest entry at index " + i + " is missing modId or slug.");
            }
            entries.add(new ManifestEntry(modId, slug, version));
        }
        return entries;
    }

    private static String readString(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        return obj.get(key).getAsString().trim();
    }
}
