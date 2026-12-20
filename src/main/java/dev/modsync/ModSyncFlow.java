package dev.modsync;

import dev.modsync.screen.ConfirmPlanScreen;
import dev.modsync.screen.FaultsWarningScreen;
import dev.modsync.screen.MessageScreen;
import dev.modsync.screen.ProgressScreen;
import dev.modsync.screen.TrustServerScreen;
import dev.modsync.screen.WarningScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

public final class ModSyncFlow {
    private static final String HOTWIRE_MOD_ID = "hotwire";
    private static final String HOTWIRE_MODRINTH_URL = "https://modrinth.com/mod/irenehotwire";

    private ModSyncFlow() {
    }

    /**
     * Called from MultiplayerScreenMixin before connecting.
     * Returns true if ModSync intercepted the connection attempt.
     */
    public static boolean interceptConnect(Screen parent, ServerInfo entry) {
        if (entry == null || entry.address == null || entry.address.isBlank()) {
            return false;
        }

        ModSyncClient.reloadConfig();
        ModSyncConfig config = ModSyncClient.getConfig();
        String host = ModSyncConfig.extractHost(entry.address);
        if (host.isEmpty()) {
            return false;
        }

        String manifestUrl = config.buildManifestUrl(entry.address);
        MinecraftClient client = MinecraftClient.getInstance();

        // Fetch manifest first; if ModSyncServer is not running / unreachable, connect normally.
        ProgressScreen progress = new ProgressScreen(
                parent,
                Text.literal("ModSync"),
                () -> "Checking " + host + " for mod manifest...",
                () -> 0.0f
        );
        client.setScreen(progress);

        ManifestFetcher.fetchServerDerivedAsync(manifestUrl).whenComplete((manifest, error) -> client.execute(() -> {
            if (progress.isCancelled()) {
                return;
            }
            if (error != null) {
                Throwable cause = error.getCause() != null ? error.getCause() : error;
                ModSyncClient.LOGGER.info("No ModSync manifest at {} ({}); connecting normally.",
                        manifestUrl, cause.getMessage());
                connectNow(client, parent, entry);
                return;
            }
            if (manifest == null || manifest.isEmpty()) {
                connectNow(client, parent, entry);
                return;
            }

            if (!FabricLoader.getInstance().isModLoaded(HOTWIRE_MOD_ID)) {
                client.setScreen(new MessageScreen(
                        parent,
                        Text.literal("Hotwire Required"),
                        List.of(
                                "This server publishes a ModSync mod list.",
                                "Install Hotwire from Modrinth to sync mods automatically.",
                                "URL: " + HOTWIRE_MODRINTH_URL
                        ),
                        Text.literal("Open Modrinth"),
                        () -> Util.getOperatingSystem().open(HOTWIRE_MODRINTH_URL)
                ));
                return;
            }

            if (!config.isTrusted(host)) {
                List<String> previewLines = new ArrayList<>();
                previewLines.add("Server reports " + manifest.size() + " required Modrinth mod(s):");
                for (ManifestEntry m : manifest) {
                    String ver = m.hasVersionNumber() ? " " + m.versionNumber()
                            : (m.hasPinnedVersion() ? " [" + m.versionId() + "]" : "");
                    previewLines.add(" - " + m.displayName() + ver);
                }
                client.setScreen(new TrustServerScreen(
                        parent,
                        host,
                        manifestUrl,
                        previewLines,
                        () -> {
                            config.markTrusted(host);
                            beginHotwireSync(client, parent, entry, manifest);
                        },
                        () -> client.setScreen(parent)
                ));
                return;
            }

            beginHotwireSync(client, parent, entry, manifest);
        }));

        return true;
    }

    private static void beginHotwireSync(
            MinecraftClient client,
            Screen parent,
            ServerInfo entry,
            List<ManifestEntry> manifest
    ) {
        // Opening prompt MUST be shown before any change/planning.
        // If showPrompt() returns true, Hotwire opened its prompt screen; stop here.
        if (HotwireCompat.showOpeningPrompt()) {
            return;
        }

        // Downloads warning MUST be shown and accepted before planChange(),
        // because planChange() downloads added mods before accept().
        HotwireCompat.PromptData warning = HotwireCompat.findDownloadsWarning();
        if (warning != null) {
            client.setScreen(new WarningScreen(
                    parent,
                    warning.title(),
                    warning.lines(),
                    warning.waitSeconds(),
                    warning.acceptText(),
                    () -> {
                        warning.accept().run();
                        compareAndPlan(client, parent, entry, manifest);
                    },
                    () -> client.setScreen(parent)
            ));
            return;
        }

        compareAndPlan(client, parent, entry, manifest);
    }

    private static void compareAndPlan(
            MinecraftClient client,
            Screen parent,
            ServerInfo entry,
            List<ManifestEntry> manifest
    ) {
        List<HotwireCompat.InstalledMod> installed = HotwireCompat.getInstalledMods();
        Map<String, HotwireCompat.InstalledMod> installedMap = new HashMap<>();
        for (HotwireCompat.InstalledMod mod : installed) {
            installedMap.put(mod.id(), mod);
        }

        List<String> toEnable = new ArrayList<>();
        List<ManifestEntry> toAdd = new ArrayList<>();
        List<String> mismatches = new ArrayList<>();

        for (ManifestEntry required : manifest) {
            HotwireCompat.InstalledMod local = installedMap.get(required.modId());
            if (local == null) {
                toAdd.add(required);
            } else if (!local.on()) {
                toEnable.add(required.modId());
            } else if (required.hasVersionNumber()
                    && local.version() != null
                    && !local.version().isBlank()
                    && !local.version().equals(required.versionNumber())) {
                mismatches.add("Version mismatch for " + required.displayName()
                        + ": installed " + local.version()
                        + ", server wants " + required.versionNumber()
                        + " (Hotwire API cannot switch an installed mod to a specific version).");
            }
        }

        if (toEnable.isEmpty() && toAdd.isEmpty()) {
            if (mismatches.isEmpty()) {
                connectNow(client, parent, entry);
                return;
            }
            // Only version mismatches exist: show them honestly on the confirm screen.
            client.setScreen(new ConfirmPlanScreen(
                    parent,
                    List.of("Installed mods differ from the server's required versions:"),
                    mismatches,
                    false,
                    false,
                    () -> {},
                    () -> {},
                    () -> client.setScreen(parent)
            ));
            return;
        }

        ProgressScreen planningScreen = new ProgressScreen(
                parent,
                Text.literal("Preparing Mod Changes"),
                () -> HotwireCompat.getProgressSnapshot().status(),
                () -> HotwireCompat.getProgressSnapshot().fraction()
        );
        client.setScreen(planningScreen);

        HotwireCompat.planChanges(toEnable, toAdd).thenAccept(plan -> {
            if (planningScreen.isCancelled()) {
                plan.cancel().run();
                return;
            }
            List<String> blockers = new ArrayList<>(plan.blockers());
            blockers.addAll(mismatches);

            client.setScreen(new ConfirmPlanScreen(
                    parent,
                    plan.lines(),
                    blockers,
                    plan.canApply(),
                    plan.canWaitForNextStart(),
                    () -> applyPlan(client, parent, entry, plan, false),
                    () -> applyPlan(client, parent, entry, plan, true),
                    () -> {
                        plan.cancel().run();
                        client.setScreen(parent);
                    }
            ));
        });
    }

    private static void applyPlan(
            MinecraftClient client,
            Screen parent,
            ServerInfo entry,
            HotwireCompat.PlanView plan,
            boolean forNextStart
    ) {
        ProgressScreen applyScreen = new ProgressScreen(
                parent,
                Text.literal(forNextStart ? "Scheduling Mod Changes" : "Installing Mods"),
                () -> HotwireCompat.getProgressSnapshot().status(),
                () -> HotwireCompat.getProgressSnapshot().fraction()
        );
        applyScreen.setCancelable(false);
        client.setScreen(applyScreen);

        java.util.function.Consumer<HotwireCompat.ApplyOutcome> handler = outcome -> {
            if (forNextStart) {
                List<String> lines = new ArrayList<>();
                lines.add("Changes are queued for the next start.");
                lines.add("Please restart Minecraft before connecting to this server.");
                if (outcome.message() != null && !outcome.message().isBlank()) {
                    lines.add(outcome.message());
                }
                client.setScreen(new MessageScreen(parent, Text.literal("Restart Required"), lines));
                return;
            }

            if (outcome.isDone()) {
                if (!outcome.atNextStart().isEmpty()) {
                    List<String> lines = new ArrayList<>();
                    lines.add("Some changes require a restart before connecting:");
                    lines.add(String.join(", ", outcome.atNextStart()));
                    if (outcome.message() != null && !outcome.message().isBlank()) {
                        lines.add(outcome.message());
                    }
                    client.setScreen(new MessageScreen(parent, Text.literal("Restart Required"), lines));
                    return;
                }
                if (outcome.hasFaults()) {
                    List<String> lines = new ArrayList<>();
                    lines.add("Changes were applied, but Hotwire recorded faults.");
                    lines.add("A report was saved to hotwire/reports.");
                    if (outcome.message() != null && !outcome.message().isBlank()) {
                        lines.add(outcome.message());
                    }
                    client.setScreen(new FaultsWarningScreen(
                            parent,
                            lines,
                            () -> connectNow(client, parent, entry),
                            () -> client.setScreen(parent)
                    ));
                    return;
                }
                connectNow(client, parent, entry);
                return;
            }

            List<String> lines = new ArrayList<>();
            lines.add("Result: " + outcome.kind());
            if (outcome.message() != null && !outcome.message().isBlank()) {
                lines.add(outcome.message());
            } else {
                lines.add("Hotwire did not apply the requested changes.");
            }
            client.setScreen(new MessageScreen(parent, Text.literal("Cannot Connect"), lines));
        };

        if (forNextStart) {
            plan.acceptAtNextStart().accept(handler);
        } else {
            plan.accept().accept(handler);
        }
    }

    private static void connectNow(MinecraftClient client, Screen parent, ServerInfo entry) {
        ConnectScreen.connect(
                parent,
                client,
                ServerAddress.parse(entry.address),
                entry,
                false,
                null
        );
    }
}
