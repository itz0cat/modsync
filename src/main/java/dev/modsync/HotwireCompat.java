package dev.modsync;

import dev.moon.hotwire.api.ApiStatus;
import dev.moon.hotwire.api.ChangeRequest;
import dev.moon.hotwire.api.HotwireApi;
import dev.moon.hotwire.api.ModState;
import dev.moon.hotwire.api.OpeningPrompt;
import dev.moon.hotwire.api.SwitchProgress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Isolates all references to dev.moon.hotwire.api.* so ModSync still loads cleanly
 * when Hotwire is not installed. Only call methods on this class after checking
 * FabricLoader.getInstance().isModLoaded("hotwire").
 */
final class HotwireCompat {
    private static final String DOWNLOAD_TAG = "modsync";

    private HotwireCompat() {
    }

    record InstalledMod(String id, String version, boolean on) {
    }

    record PromptData(
            String title,
            List<String> lines,
            int waitSeconds,
            String acceptText,
            Runnable accept
    ) {
    }

    record ApplyOutcome(
            String kind,
            String reason,
            String message,
            List<String> atNextStart
    ) {
        boolean isDone() {
            return "DONE".equals(kind);
        }

        boolean hasFaults() {
            return "FAULTS".equals(reason);
        }
    }

    record PlanView(
            List<String> lines,
            List<String> blockers,
            boolean canApply,
            boolean canWaitForNextStart,
            String reason,
            Consumer<Consumer<ApplyOutcome>> accept,
            Consumer<Consumer<ApplyOutcome>> acceptAtNextStart,
            Runnable cancel
    ) {
    }

    record ProgressSnapshot(String status, float fraction) {
    }

    /**
     * Calls api.showPrompt(). Returns true if Hotwire opened its prompt screen
     * (in which case the caller MUST stop and wait for the player to accept it).
     */
    static boolean showOpeningPrompt() {
        return HotwireApi.getInstance().showPrompt();
    }

    /**
     * Returns Hotwire's first-download warning if the player has not accepted it yet,
     * or null if already accepted.
     */
    static PromptData findDownloadsWarning() {
        OpeningPrompt warning = HotwireApi.getInstance().findDownloadsWarning();
        if (warning == null) {
            return null;
        }
        return new PromptData(
                warning.getTitle(),
                List.copyOf(warning.getLines()),
                warning.getWaitSeconds(),
                warning.getAcceptText(),
                warning::accept
        );
    }

    static List<InstalledMod> getInstalledMods() {
        List<ModState> mods = HotwireApi.getInstance().getMods();
        List<InstalledMod> result = new ArrayList<>(mods.size());
        for (ModState mod : mods) {
            result.add(new InstalledMod(mod.id(), mod.version(), mod.on()));
        }
        return result;
    }

    /**
     * Plans enabling disabled mods and adding missing mods from Modrinth.
     * Futures complete on the game thread; never calls .join().
     */
    static CompletableFuture<PlanView> planChanges(List<String> enableIds, List<ManifestEntry> toAdd) {
        ChangeRequest request = new ChangeRequest().tag(DOWNLOAD_TAG);
        for (String modId : enableIds) {
            request.on(modId);
        }
        for (ManifestEntry entry : toAdd) {
            String target = entry.addTarget();
            if (entry.hasPinnedVersion()) {
                request.add(target, entry.versionId());
            } else {
                request.add(target);
            }
        }
        return HotwireApi.getInstance().planChange(request).thenApply(plan -> new PlanView(
                List.copyOf(plan.getLines()),
                List.copyOf(plan.getBlockers()),
                plan.canApply(),
                plan.canWaitForNextStart(),
                String.valueOf(plan.getReason()),
                callback -> plan.accept().thenAccept(res -> callback.accept(new ApplyOutcome(
                        String.valueOf(res.kind()),
                        String.valueOf(res.reason()),
                        res.message(),
                        List.copyOf(res.atNextStart())
                ))),
                callback -> plan.acceptAtNextStart().thenAccept(res -> callback.accept(new ApplyOutcome(
                        String.valueOf(res.kind()),
                        String.valueOf(res.reason()),
                        res.message(),
                        List.copyOf(res.atNextStart())
                ))),
                plan::cancel
        ));
    }

    static ProgressSnapshot getProgressSnapshot() {
        HotwireApi api = HotwireApi.getInstance();
        ApiStatus status = api.getStatus();
        SwitchProgress progress = api.getProgress();

        String text;
        double frac;
        if (progress != null && progress.running()) {
            String step = progress.step();
            String subject = progress.subject();
            if (step != null && !step.isBlank()) {
                text = (subject != null && !subject.isBlank()) ? step + " (" + subject + ")" : step;
            } else {
                text = status != null && status.message() != null && !status.message().isBlank()
                        ? status.message()
                        : "Working...";
            }
            frac = progress.fraction();
        } else if (status != null) {
            text = status.message() != null && !status.message().isBlank()
                    ? status.message()
                    : String.valueOf(status.state());
            frac = status.progress();
        } else {
            text = "Working...";
            frac = 0.0;
        }

        float clamped = (float) Math.max(0.0, Math.min(1.0, frac));
        return new ProgressSnapshot(text, clamped);
    }
}
