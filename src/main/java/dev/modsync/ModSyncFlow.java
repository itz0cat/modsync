package dev.modsync;

import dev.modsync.screen.ConfirmPlanScreen;
import dev.modsync.screen.FaultsWarningScreen;
import dev.modsync.screen.MessageScreen;
import dev.modsync.screen.ProgressScreen;
import dev.modsync.screen.WarningScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
        Optional<String> manifestUrl = ModSyncClient.getConfig().findManifestUrl(entry.address);
        if (manifestUrl.isEmpty()) {
            return false;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (!FabricLoader.getInstance().isModLoaded(HOTWIRE_MOD_ID)) {
            client.setScreen(new MessageScreen(
                    parent,
                    Text.literal("Hotwire Required"),
                    List.of(
                            "This server uses ModSync to install required Modrinth mods.",
                            "Install Hotwire from Modrinth to join automatically.",
                            "URL: " + HOTWIRE_MODRINTH_URL
                    ),
                    Text.literal("Open Modrinth"),
                    () -> Util.getOperatingSystem().open(HOTWIRE_MODRINTH_URL)
            ));
            return true;
        }

        // Opening prompt MUST be shown before any change/planning.
        // If showPrompt() returns true, Hotwire opened its prompt screen; stop here.
        if (HotwireCompat.showOpeningPrompt()) {
            return true;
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
                        startSync(client, parent, entry, manifestUrl.get());
                    },
                    () -> client.setScreen(parent)
            ));
            return true;
        }

        startSync(client, parent, entry, manifestUrl.get());
        return true;
    }

    private static void startSync(MinecraftClient client, Screen parent, ServerInfo entry, String manifestUrl) {
        ProgressScreen progress = new ProgressScreen(
                parent,
                Text.literal("ModSync"),
                () -> "Fetching mod manifest for " + entry.address + "...",
                () -> 0.0f
        );
        client.setScreen(progress);

        ManifestFetcher.fetchAsync(manifestUrl).whenComplete((manifest, error) -> client.execute(() -> {
            if (progress.isCancelled()) {
                return;
            }
            if (error != null) {
                Throwable cause = error.getCause() != null ? error.getCause() : error;
                ModSyncClient.LOGGER.error("Failed to fetch manifest from {}: {}", manifestUrl, cause.getMessage());
                client.setScreen(new MessageScreen(
                        parent,
                        Text.literal("Manifest Error"),
                        List.of(
                                "Could not fetch the mod manifest for this server.",
                                cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName()
                        )
                ));
                return;
            }
            compareAndPlan(client, parent, entry, manifest);
        }));
    }

    private static void compareAndPlan(
            MinecraftClient client,
            Screen parent,
            ServerInfo entry,
            List<ManifestEntry> manifest
    ) {
        List<HotwireCompat.InstalledMod> installed = HotwireCompat.getInstalledMods();
        Map<String, Boolean> modStatus = new HashMap<>();
        for (HotwireCompat.InstalledMod mod : installed) {
            modStatus.put(mod.id(), mod.on());
        }

        List<String> toEnable = new ArrayList<>();
        List<ManifestEntry> toAdd = new ArrayList<>();
        for (ManifestEntry required : manifest) {
            Boolean isOn = modStatus.get(required.modId());
            if (isOn == null) {
                toAdd.add(required);
            } else if (!isOn) {
                toEnable.add(required.modId());
            }
        }

        if (toEnable.isEmpty() && toAdd.isEmpty()) {
            connectNow(client, parent, entry);
            return;
        }

        ProgressScreen planningScreen = new ProgressScreen(
                parent,
                Text.literal("Preparing Mod Changes"),
                () -> {
                    HotwireCompat.ProgressSnapshot snap = HotwireCompat.getProgressSnapshot();
                    return snap.status();
                },
                () -> HotwireCompat.getProgressSnapshot().fraction()
        );
        client.setScreen(planningScreen);

        HotwireCompat.planChanges(toEnable, toAdd).thenAccept(plan -> {
            if (planningScreen.isCancelled()) {
                plan.cancel().run();
                return;
            }
            client.setScreen(new ConfirmPlanScreen(
                    parent,
                    plan.lines(),
                    plan.blockers(),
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

            // REFUSED / FAILED / NEEDS_REOPEN (or unexpected state): show message and do NOT connect.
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
