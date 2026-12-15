package client;

import common.entity.AuditLogEntry;
import common.entity.ResourceStatus;
import common.entity.EventType;
import common.entity.CrewMember;
import common.entity.Equipment;
import java.util.function.Consumer;
import common.protocol.Messages;

import il.ac.braude.ocsfplus.client.EnhancedClient;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import il.ac.braude.ocsfplus.protocol.ResponseStatus;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * CrisisSync OCSF client.
 *
 * - Host and port come from the login screen.
 * - Asynchronous client-server communication.
 * - Non-OK responses become ServerRejectedException.
 * - Server pushes reach registered listeners.
 */
public class CrisisClient extends EnhancedClient {

    public static class ServerRejectedException
            extends RuntimeException {

        private final ResponseStatus status;

        public ServerRejectedException(
                ResponseStatus status, String message) {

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

    // ------------------------------------------------
    // Session
    // ------------------------------------------------

    // Returns the logged-in user's ID and role.
    public CompletableFuture<Messages.LoginResponse> login(
            String username, String password) {

        return request(
                Messages.LOGIN,
                new Messages.LoginRequest(username, password)
        ).thenApply(response ->
                response.payloadAs(Messages.LoginResponse.class));
    }

    public CompletableFuture<Void> logout() {

        return request(Messages.LOGOUT, null)
                .thenApply(response -> null);
    }

    // ------------------------------------------------
    // Reservation
    // ------------------------------------------------

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<Integer>> getAvailableResources() {

        return request(Messages.GET_AVAILABLE_RESOURCES, null)
                .thenApply(response ->
                        (List<Integer>) response.payloadAs(ArrayList.class));
    }

    // "301 | Ambulance | Station 1" for each available resource.
    @SuppressWarnings("unchecked")
    public CompletableFuture<List<String>> getAvailableDetails() {
        return request(Messages.GET_AVAILABLE_DETAILS, null)
                .thenApply(response ->
                        (List<String>) response.payloadAs(ArrayList.class));
    }

    public CompletableFuture<Boolean> reservePackage(
            int taskId, List<Integer> resourceIds) {
        return sendRequest(
                Messages.RESERVE_PACKAGE,
                new Messages.ReserveRequest(taskId, resourceIds)
        ).thenApply(response -> {
            if (response.isOk()) {
                return true;
            }
            if (response.getStatus() == ResponseStatus.CONFLICT) {
                return false;
            }
            throw rejected(response);
        });
    }

    // Failed allocation or replacement: the server's explanation is in the exception.
    public CompletableFuture<Boolean> allocatePackage(
            int taskId, String criterion) {
        return request(Messages.ALLOCATE_PACKAGE,
                new Messages.AllocateRequest(taskId, criterion))
                .thenApply(response -> true);
    }

    public CompletableFuture<Boolean> replaceResource(
            int taskId, int failedResourceId, int replacementId) {
        return request(Messages.REPLACE_RESOURCE,
                new Messages.ReplaceRequest(
                        taskId, failedResourceId, replacementId))
                .thenApply(response -> true);
    }

    // ------------------------------------------------
    // Task tree planning
    // ------------------------------------------------

    // Returns the new task's ID.
    public CompletableFuture<Integer> createTask(
            int eventId, String name, int estimatedMinutes,
            List<String> requirements, List<Integer> predecessorIds) {
        return request(Messages.CREATE_TASK,
                new Messages.CreateTaskRequest(eventId, name,
                        estimatedMinutes, requirements, predecessorIds))
                .thenApply(response ->
                        response.payloadAs(Integer.class));
    }

    // Returns the task's status after the change.
    public CompletableFuture<String> changeDependencies(
            int taskId, List<Integer> predecessorIds) {
        return request(Messages.CHANGE_DEPENDENCIES,
                new Messages.DependenciesRequest(taskId, predecessorIds))
                .thenApply(response ->
                        response.payloadAs(String.class));
    }

    // ------------------------------------------------
    // Administration and history
    // ------------------------------------------------

    public CompletableFuture<Integer> saveAccount(
            Messages.AccountRequest account) {
        return request(Messages.SAVE_ACCOUNT, account)
                .thenApply(response ->
                        response.payloadAs(Integer.class));
    }

    public CompletableFuture<Void> loadInitialData(String json) {
        return request(Messages.LOAD_INITIAL_DATA, json)
                .thenApply(response -> null);
    }

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<Messages.EventSummary>> listEvents(
            Messages.EventFilter filter) {
        return request(Messages.LIST_EVENTS, filter)
                .thenApply(response ->
                        (List<Messages.EventSummary>)
                                response.payloadAs(ArrayList.class));
    }

    public CompletableFuture<Messages.EventHistory> getEventHistory(
            int eventId) {
        return request(Messages.GET_EVENT_HISTORY, eventId)
                .thenApply(response ->
                        response.payloadAs(Messages.EventHistory.class));
    }

    // Events in which the logged-in crew member was assigned to a task.
    @SuppressWarnings("unchecked")
    public CompletableFuture<List<Integer>> getMyEvents() {
        return request(Messages.GET_MY_EVENTS, null)
                .thenApply(response ->
                        (List<Integer>) response.payloadAs(ArrayList.class));
    }

    // ------------------------------------------------
    // Task completion and cancellation
    // ------------------------------------------------

    public CompletableFuture<Void> completeTask(int taskId) {

        return request(Messages.COMPLETE_TASK, taskId)
                .thenApply(response -> null);
    }

    public CompletableFuture<Integer> countCancellation(int taskId) {

        return request(Messages.COUNT_CANCELLATION, taskId)
                .thenApply(response ->
                        response.payloadAs(Integer.class));
    }

    public CompletableFuture<Integer> cancelTask(int taskId) {

        return request(Messages.CANCEL_TASK, taskId)
                .thenApply(response ->
                        response.payloadAs(Integer.class));
    }

    // ------------------------------------------------
    // Audit log
    // ------------------------------------------------

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<AuditLogEntry>> getAuditLog(
            int limit) {

        return request(Messages.GET_AUDIT_LOG, limit)
                .thenApply(response ->
                        (List<AuditLogEntry>)
                                response.payloadAs(ArrayList.class));
    }

    // ------------------------------------------------
    // Live updates (Observer)
    // ------------------------------------------------

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<String>> getReportNames() {
        return request(Messages.LIST_REPORTS, null)
                .thenApply(response -> (List<String>) response.payloadAs(ArrayList.class));
    }

    public CompletableFuture<common.entity.ReportTable> getReport(String name, java.time.YearMonth month) {
        return request(Messages.VIEW_REPORT, new Messages.ReportRequest(name, month))
                .thenApply(response -> response.payloadAs(common.entity.ReportTable.class));
    }

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<Messages.AccountSummary>> listAccounts() {
        return request(Messages.LIST_ACCOUNTS,null).thenApply(r -> (List<Messages.AccountSummary>) r.payloadAs(ArrayList.class));
    }
    public void onTasksUpdated(Runnable listener) {

        onPush(Messages.TASKS_UPDATED,
                envelope -> listener.run());
    }

    public void onResourcesUpdated(Runnable listener) {

        onPush(Messages.RESOURCES_UPDATED,
                envelope -> listener.run());
    }
    public void onEquipmentFailure(
            Consumer<Messages.EquipmentFailureNotification> listener) {

        onPush(Messages.EQUIPMENT_FAILURE,
                envelope -> listener.accept(
                        envelope.payloadAs(
                                Messages.EquipmentFailureNotification.class)
                ));
    }

    // ------------------------------------------------
    // Resource management
    // ------------------------------------------------

    public CompletableFuture<Void> updateStatus(
            int id, ResourceStatus status) {

        return request(
                Messages.UPDATE_RESOURCE_STATUS,
                new Messages.UpdateStatusRequest(id, status)
        ).thenApply(response -> null);
    }

    public CompletableFuture<Void> moveEquipment(
            int id, int stationId) {

        return request(
                Messages.MOVE_EQUIPMENT,
                new Messages.MoveEquipmentRequest(id, stationId)
        ).thenApply(response -> null);
    }

    public CompletableFuture<Void> startShift(
            int id, boolean available) {

        return request(
                Messages.START_SHIFT,
                new Messages.StartShiftRequest(id, available)
        ).thenApply(response -> null);
    }

    public CompletableFuture<Void> reportFailure(int id) {

        return request(Messages.REPORT_FAILURE, id)
                .thenApply(response -> null);
    }

    public CompletableFuture<List<Equipment>> getAllEquipment() {

        return request(Messages.GET_ALL_EQUIPMENT, null)
                .thenApply(response -> {

                    List<?> payload =
                            response.payloadAs(ArrayList.class);

                    return payload.stream()
                            .map(Equipment.class::cast)
                            .toList();
                });
    }

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<CrewMember>> getAllCrew() {
        return request(Messages.GET_ALL_CREW, null)
                .thenApply(response ->
                        (List<CrewMember>) response.payloadAs(ArrayList.class));
    }

    // Vacation or illness of any crew member (Logistics Officer).
    public CompletableFuture<Void> updateCrewAvailability(
            int crewMemberId, boolean available) {
        return request(Messages.UPDATE_CREW_AVAILABILITY,
                new Messages.StartShiftRequest(crewMemberId, available))
                .thenApply(response -> null);
    }

    public CompletableFuture<Void> updateEquipment(
            int id,
            ResourceStatus status,
            int stationId,
            int expectedVersion) {

        return request(
                Messages.UPDATE_EQUIPMENT,
                new Messages.UpdateEquipmentRequest(
                        id,
                        status,
                        stationId,
                        expectedVersion
                )
        ).thenApply(response -> null);
    }

    public CompletableFuture<Void> updateUsage(
            int taskId,
            int usageId,
            BigDecimal usageHours,
            BigDecimal consumableCost) {

        return request(
                Messages.UPDATE_USAGE,
                new Messages.UpdateUsageRequest(
                        taskId,
                        usageId,
                        usageHours,
                        consumableCost
                )
        ).thenApply(response -> null);
    }

    // ------------------------------------------------
    // Event management
    // ------------------------------------------------

    public CompletableFuture<Integer> openEvent(
            String name, EventType type, String location,
            Double latitude, Double longitude) {

        return request(
                Messages.OPEN_EVENT,
                new Messages.OpenEventRequest(
                        name, type, location, latitude, longitude)
        ).thenApply(response ->
                response.payloadAs(Integer.class));
    }

    public CompletableFuture<Void> cancelEvent(int eventId) {

        return request(Messages.CANCEL_EVENT, eventId)
                .thenApply(response -> null);
    }

    public CompletableFuture<Boolean> closeEvent(int eventId) {

        return request(Messages.CLOSE_EVENT, eventId)
                .thenApply(response ->
                        response.payloadAs(Boolean.class));
    }

    public CompletableFuture<String> getEventStatus(int eventId) {

        return request(Messages.GET_EVENT_STATUS, eventId)
                .thenApply(response ->
                        response.payloadAs(String.class));
    }

    // ------------------------------------------------
    // Helpers
    // ------------------------------------------------

    private CompletableFuture<MessageEnvelope> request(
            Messages action, Serializable payload) {

        return sendRequest(action, payload)
                .thenApply(response -> {

                    if (!response.isOk()) {
                        throw rejected(response);
                    }

                    return response;
                });
    }

    private static ServerRejectedException rejected(
            MessageEnvelope response) {

        return new ServerRejectedException(
                response.getStatus(),
                response.getErrorMessage()
        );
    }
    @SuppressWarnings("unchecked")
    public CompletableFuture<List<Integer>> getEventsByCommander(
            int commanderId) {

        return request(
                Messages.GET_EVENTS_BY_COMMANDER,
                commanderId
        ).thenApply(response ->
                (List<Integer>) response.payloadAs(ArrayList.class));
    }

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<String>> getUsageByTask(
            int taskId) {

        return request(Messages.GET_USAGE_BY_TASK, taskId)
                .thenApply(response ->
                        (List<String>) response.payloadAs(
                                ArrayList.class));
    }
}
