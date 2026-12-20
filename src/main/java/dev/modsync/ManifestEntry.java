package dev.modsync;

public record ManifestEntry(String modId, String slug, String version) {
    public boolean hasPinnedVersion() {
        return version != null && !version.isBlank();
    }
}
