package client.control;

import client.CrisisClient;
import common.entity.AuditLogEntry;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletionException;

/**
 * Client-side control for the audit log (System Administrator only).
 * Asks the server for the newest entries and hands them to a screen.
 * The log refreshes itself whenever the server reports a change.
 */
public class AuditClientController {

    /**
     * What a screen must offer to show the audit log.
     * AdministratorView implements this, so this controller does not depend on it.
     */
    public interface AuditDisplay {
        void showAuditEntries(List<String> entries);
        void showAuditError(String message);
    }

    public static final int DEFAULT_LIMIT = 100;

    private final CrisisClient client;
    private AuditDisplay display;
    private boolean loadedOnce;

    public AuditClientController(CrisisClient client) {
        this.client = Objects.requireNonNull(client);
        // Observer: every committed change on the server adds audit rows.
        client.onTasksUpdated(this::refreshIfShown);
        client.onResourcesUpdated(this::refreshIfShown);
    }

    public void setDisplay(AuditDisplay display) {
        this.display = Objects.requireNonNull(display);
    }

    // Load the newest entries (e.g. when the Administrator opens the log or clicks Refresh).
    public void loadAuditLog() {
        AuditDisplay target = display;
        if (target == null) {
            return;
        }
        loadedOnce = true;
        client.getAuditLog(DEFAULT_LIMIT).whenComplete((entries, error) -> {
            if (error == null) {
                target.showAuditEntries(
                        entries.stream().map(AuditLogEntry::toString).toList());
            } else {
                target.showAuditError(messageOf(error));
            }
        });
    }

    // Refresh only if the log was already opened, so non-admin screens send nothing.
    private void refreshIfShown() {
        if (loadedOnce) {
            loadAuditLog();
        }
    }

    // Turns a failed future into a message a user can read.
    private static String messageOf(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof CrisisClient.ServerRejectedException rejected) {
            return rejected.getMessage();
        }
        return "Connection problem: " + cause.getMessage();
    }
}
