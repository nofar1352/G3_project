package client.control;

import client.CrisisClient;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

public class ReservationClientController {

    private final DispatcherDisplay view;

    private BiFunction<Integer, List<Integer>,
            CompletableFuture<Boolean>> reserveRequest;

    private BiFunction<Integer, String,
            CompletableFuture<Boolean>> allocateRequest;

    private interface ReplaceRequest {
        CompletableFuture<Boolean> send(int taskId, int failedId, int replacementId);
    }

    private ReplaceRequest replaceRequest;

    private Supplier<CompletableFuture<List<String>>>
            availabilityRequest;

    public ReservationClientController(DispatcherDisplay view) {
        this.view = Objects.requireNonNull(view);
    }

    // Connect the screen to the logged-in client, with live availability.
    public void connect(CrisisClient client) {
        connect(client::reservePackage, client::allocatePackage);
        replaceRequest = client::replaceResource;
        client.onEquipmentFailure(failure ->
                view.showEquipmentFailure(failure.taskId(), failure.equipmentId()));
        connectAvailability(client::getAvailableDetails);
        client.onResourcesUpdated(this::refreshAvailability);
        refreshAvailability();
    }

    // Bind request handlers to the shared OCSF protocol.
    public void connect(
            BiFunction<Integer, List<Integer>,
                    CompletableFuture<Boolean>> reserveRequest,
            BiFunction<Integer, String,
                    CompletableFuture<Boolean>> allocateRequest) {

        this.reserveRequest =
                Objects.requireNonNull(reserveRequest);

        this.allocateRequest =
                Objects.requireNonNull(allocateRequest);
    }

    // Bind the availability query when the shared protocol is ready.
    public void connectAvailability(
            Supplier<CompletableFuture<List<String>>> request) {

        availabilityRequest = Objects.requireNonNull(request);
    }

    // Refresh available resources without blocking the GUI.
    public void refreshAvailability() {

        var request = availabilityRequest;

        if (request == null) {
            view.showAvailabilityError(
                    "Availability connection not configured");
            return;
        }

        CompletableFuture.supplyAsync(request)
                .thenCompose(Function.identity())
                .thenApply(List::copyOf)
                .whenComplete((ids, error) -> {

                    if (error != null) {

                        view.showAvailabilityError(
                                "Unable to refresh availability");

                    } else {

                        view.showAvailableResources(ids);
                    }
                });
    }

    // Validate and send a manual reservation request.
    public void reserve(int taskId, List<Integer> resourceIds) {

        if (reserveRequest == null) {
            view.showError("Server connection not configured");
            return;
        }

        if (taskId <= 0) {
            view.showError("Invalid task ID");
            return;
        }

        if (resourceIds == null
                || resourceIds.isEmpty()
                || resourceIds.stream().anyMatch(
                id -> id == null || id <= 0)
                || new HashSet<>(resourceIds).size()
                != resourceIds.size()) {

            view.showError("Invalid resource selection");
            return;
        }

        // Preserve the selected resources before asynchronous execution.
        List<Integer> selectedResources = List.copyOf(resourceIds);

        send(() -> reserveRequest.apply(taskId, selectedResources));
    }

    // Validate and send an automatic allocation request.
    public void allocate(int taskId, String criterion) {

        if (allocateRequest == null) {
            view.showError("Server connection not configured");
            return;
        }

        if (taskId <= 0) {
            view.showError("Invalid task ID");
            return;
        }

        if (criterion == null || criterion.isBlank()) {
            view.showError("Invalid allocation criterion");
            return;
        }

        send(() -> allocateRequest.apply(taskId, criterion));
    }

    // Replace equipment that failed during an Active task.
    public void replace(int taskId, int failedId, int replacementId) {

        if (replaceRequest == null) {
            view.showError("Server connection not configured");
            return;
        }

        send(() -> replaceRequest.send(taskId, failedId, replacementId)
                .thenApply(ok -> {
                    view.showReplacementDone();
                    return ok;
                }));
    }

    // Execute requests asynchronously to avoid blocking the GUI.
    private void send(
            Supplier<CompletableFuture<Boolean>> request) {

        CompletableFuture.supplyAsync(request)
                .thenCompose(Function.identity())
                .whenComplete((ok, error) -> {

                    if (error != null) {

                        Throwable cause = error;
                        while (cause instanceof CompletionException
                                && cause.getCause() != null) {

                            cause = cause.getCause();
                        }

                        String message = cause.getMessage();
                        view.showError(
                                message == null || message.isBlank()
                                        ? "Request failed"
                                        : message);

                    } else if (Boolean.TRUE.equals(ok)) {

                        handleSuccess();

                    } else {

                        handleConflict(
                                "Reservation conflict or rejected request");
                    }
                });
    }

    // Notify the view about a rejected request and refresh availability.
    public void handleConflict(String message) {

        view.showConflict(message);
        refreshAvailability();
    }

    // Notify the view about a successful request and refresh availability.
    public void handleSuccess() {

        view.showResult(true);

        if (availabilityRequest != null) {
            refreshAvailability();
        }
    }
}