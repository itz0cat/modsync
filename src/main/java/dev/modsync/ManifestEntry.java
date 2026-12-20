package dev.modsync;

public record ManifestEntry(
        String modId,
        String projectId,
        String slug,
        String versionId,
        String versionNumber
) {
    public String addTarget() {
        if (projectId != null && !projectId.isBlank()) {
            return projectId;
        }
        return slug != null ? slug : "";
    }

    public boolean hasPinnedVersion() {
        return versionId != null && !versionId.isBlank();
    }

    public boolean hasVersionNumber() {
        return versionNumber != null && !versionNumber.isBlank();
    }

    public String displayName() {
        if (slug != null && !slug.isBlank()) {
            return modId + " (" + slug + ")";
        }
        return modId;
    }
}
