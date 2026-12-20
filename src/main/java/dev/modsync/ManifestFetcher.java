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
            .connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private ManifestFetcher() {
    }

    /**
     * Fetches a server-derived manifest URL (http://<server-host>:<port>/modsync.json).
     * Plain HTTP is strictly allowed ONLY for this server-derived URL.
     */
    public static CompletableFuture<List<ManifestEntry>> fetchServerDerivedAsync(String url) {
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Invalid manifest URL: " + url, e));
        }
        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("Unsupported manifest URL scheme: " + scheme));
        }

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json")
                .header("User-Agent", "ModSync/1.1.0")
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
            String projectId = readString(obj, "projectId");
            String slug = readString(obj, "slug");
            String versionId = readString(obj, "versionId");
            if (versionId.isEmpty()) {
                versionId = readString(obj, "version");
            }
            String versionNumber = readString(obj, "versionNumber");
            if (modId.isEmpty() || (projectId.isEmpty() && slug.isEmpty())) {
                throw new IllegalStateException("Manifest entry at index " + i + " is missing modId or projectId/slug.");
            }
            entries.add(new ManifestEntry(modId, projectId, slug, versionId, versionNumber));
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
