package client;

import common.entity.AuditLogEntry;
import common.protocol.Messages;
import il.ac.braude.ocsfplus.client.EnhancedClient;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import il.ac.braude.ocsfplus.protocol.ResponseStatus;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * CrisisSync OCSF client.
 *
 * - Host and port come from the login screen (never hard-coded localhost).
 * - Every method returns a CompletableFuture immediately, so the JavaFX
 *   thread never waits for the network.
 * - A non-OK answer completes the future with a ServerRejectedException
 *   that carries the server's status and message.
 * - Server pushes (TASKS_UPDATED, RESOURCES_UPDATED) reach registered listeners.
 */
public class CrisisClient extends EnhancedClient {

    /** The server answered, but not with OK (conflict, not found, not allowed...). */
    public static class ServerRejectedException extends RuntimeException {
        private final ResponseStatus status;

        public ServerRejectedException(ResponseStatus status, String message) {
            super(message);
            this.status = status;
        }

        public ResponseStatus getStatus() {
            return status;
        }
    }

    public CrisisClient(String host, int port) {
        super(host, port);
    }

    // ------------------------------------------------------------------
    // Session
    // ------------------------------------------------------------------

    // Returns the logged-in user's id.
    public CompletableFuture<Integer> login(String username, String password) {
        return request(Messages.LOGIN, new Messages.LoginRequest(username, password))
                .thenApply(response -> response.payloadAs(Integer.class));
    }

    public CompletableFuture<Void> logout() {
        return request(Messages.LOGOUT, null).thenApply(response -> null);
    }

    // ------------------------------------------------------------------
    // Reservation (used by ReservationClientController)
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<Integer>> getAvailableResources() {
        return request(Messages.GET_AVAILABLE_RESOURCES, null)
                .thenApply(response -> (List<Integer>) response.payloadAs(ArrayList.class));
    }

    // true = reserved, false = conflict. Fits ReservationClientController.connect(...).
    public CompletableFuture<Boolean> reservePackage(int taskId, List<Integer> resourceIds) {
        return sendRequest(Messages.RESERVE_PACKAGE,
                        new Messages.ReserveRequest(taskId, resourceIds))
                .thenApply(response -> {
                    if (response.isOk()) {
                        return true;
                    }
                    if (response.getStatus() == ResponseStatus.CONFLICT) {
                        return false;
                    }
                    throw rejected(response);
                });
    }

    // ------------------------------------------------------------------
    // Task completion and cancellation
    // ------------------------------------------------------------------

    public CompletableFuture<Void> completeTask(int taskId) {
        return request(Messages.COMPLETE_TASK, taskId).thenApply(response -> null);
    }

    // How many tasks a cancellation would affect.
    public CompletableFuture<Integer> countCancellation(int taskId) {
        return request(Messages.COUNT_CANCELLATION, taskId)
                .thenApply(response -> response.payloadAs(Integer.class));
    }

    // How many tasks were actually cancelled.
    public CompletableFuture<Integer> cancelTask(int taskId) {
        return request(Messages.CANCEL_TASK, taskId)
                .thenApply(response -> response.payloadAs(Integer.class));
    }

    // ------------------------------------------------------------------
    // Audit log
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<AuditLogEntry>> getAuditLog(int limit) {
        return request(Messages.GET_AUDIT_LOG, limit)
                .thenApply(response -> (List<AuditLogEntry>) response.payloadAs(ArrayList.class));
    }

    // ------------------------------------------------------------------
    // Live updates pushed by the server (Observer)
    // ------------------------------------------------------------------

    public CompletableFuture<common.entity.MonthlySlaReport> getSlaReport(java.time.YearMonth month, boolean generate) {
        return request(generate ? Messages.GENERATE_SLA_REPORT : Messages.VIEW_SLA_REPORT, month)
                .thenApply(response -> response.payloadAs(common.entity.MonthlySlaReport.class));
    }

    public CompletableFuture<common.entity.UtilizationReport> getUtilizationReport() {
        return request(Messages.VIEW_UTILIZATION_REPORT,null).thenApply(r -> r.payloadAs(common.entity.UtilizationReport.class));
    }
    @SuppressWarnings("unchecked")
    public CompletableFuture<List<Messages.AccountSummary>> listAccounts() {
        return request(Messages.LIST_ACCOUNTS,null).thenApply(r -> (List<Messages.AccountSummary>) r.payloadAs(ArrayList.class));
    }
    public void onTasksUpdated(Runnable listener) {
        onPush(Messages.TASKS_UPDATED, envelope -> listener.run());
    }

    public void onResourcesUpdated(Runnable listener) {
        onPush(Messages.RESOURCES_UPDATED, envelope -> listener.run());
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    // Sends a request; a non-OK answer becomes a failed future.
    private CompletableFuture<MessageEnvelope> request(Messages action, Serializable payload) {
        return sendRequest(action, payload)
                .thenApply(response -> {
                    if (!response.isOk()) {
                        throw rejected(response);
                    }
                    return response;
                });
    }

    private static ServerRejectedException rejected(MessageEnvelope response) {
        return new ServerRejectedException(response.getStatus(), response.getErrorMessage());
    }
}
