package client.control;

import client.CrisisClient;
import common.entity.Equipment;
import common.entity.ResourceStatus;
import javafx.application.Platform;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.math.BigDecimal;

public class ResourceClientController {

    private static final DateTimeFormatter UPDATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final ClientSessionController sessionController;

    private Runnable onSuccess = () -> {};
    private Consumer<String> onError = message -> {};
    private Consumer<List<EquipmentRow>> onEquipmentLoaded = list -> {};

    public ResourceClientController(
            ClientSessionController sessionController) {

        this.sessionController =
                Objects.requireNonNull(sessionController);
    }

    public void updateStatus(int id, ResourceStatus status) {

        execute(client -> client.updateStatus(id, status));
    }

    public void moveEquipment(int id, int stationId) {

        execute(client -> client.moveEquipment(id, stationId));
    }

    public void startShift(int id, boolean available) {

        execute(client -> client.startShift(id, available));
    }

    public void reportFailure(int id) {

        execute(client -> client.reportFailure(id));
    }

    // Statuses a Logistics Officer may choose.
    public List<String> getEditableStatuses() {
        return List.of(
                ResourceStatus.Available.name(),
                ResourceStatus.Reserved.name(),
                ResourceStatus.OutOfService.name());
    }

    // The screen gets display rows, never entities (ECB).
    private static List<EquipmentRow> toRows(List<Equipment> equipment) {
        return equipment.stream()
                .map(e -> new EquipmentRow(
                        e.getId(),
                        e.getEquipmentType().name(),
                        e.getCurrentStationId(),
                        e.getStatus().name(),
                        e.getEngineHours(),
                        e.getVersion(),
                        e.getLastStatusUpdate() == null
                                ? "-"
                                : e.getLastStatusUpdate().format(UPDATE_TIME)))
                .toList();
    }

    public void loadEquipment() {

        CrisisClient client = sessionController.getClient();

        if (client == null || !sessionController.isConnected()) {

            Platform.runLater(() ->
                    onError.accept("Not connected to server"));

            return;
        }

        CompletableFuture
                .supplyAsync(client::getAllEquipment)
                .thenCompose(future -> future)
                .whenComplete((equipment, error) -> {

                    Platform.runLater(() -> {

                        if (error == null) {
                            onEquipmentLoaded.accept(
                                    toRows(equipment));
                        } else {

                            Throwable cause =
                                    error.getCause() != null
                                            ? error.getCause()
                                            : error;

                            onError.accept(cause.getMessage());
                        }
                    });
                });
    }

    public void subscribeToUpdates() {

        CrisisClient client = sessionController.getClient();

        if (client == null || !sessionController.isConnected()) {

            throw new IllegalStateException("Not connected");
        }

        client.onResourcesUpdated(this::loadEquipment);
    }

    private void execute(
            Function<CrisisClient, CompletableFuture<Void>> action) {

        CrisisClient client = sessionController.getClient();

        if (client == null || !sessionController.isConnected()) {

            Platform.runLater(() ->
                    onError.accept("Not connected to server"));

            return;
        }

        CompletableFuture
                .supplyAsync(() -> action.apply(client))
                .thenCompose(future -> future)
                .whenComplete((result, error) -> {

                    Platform.runLater(() -> {

                        if (error == null) {
                            onSuccess.run();
                        } else {

                            Throwable cause =
                                    error.getCause() != null
                                            ? error.getCause()
                                            : error;

                            onError.accept(cause.getMessage());
                        }
                    });
                });
    }

    public void setOnSuccess(Runnable callback) {

        this.onSuccess = Objects.requireNonNull(callback);
    }

    public void setOnError(Consumer<String> callback) {

        this.onError = Objects.requireNonNull(callback);
    }

    public void setOnEquipmentLoaded(
            Consumer<List<EquipmentRow>> callback) {

        this.onEquipmentLoaded =
                Objects.requireNonNull(callback);
    }

    public void updateEquipment(
            int id,
            String statusName,
            int stationId,
            int expectedVersion) {

        if (id <= 0 || statusName == null
                || stationId <= 0 || expectedVersion < 0) {

            onError.accept("Invalid equipment details");
            return;
        }

        ResourceStatus status = ResourceStatus.valueOf(statusName);

        execute(client -> client.updateEquipment(
                id,
                status,
                stationId,
                expectedVersion
        ));
    }

    public void updateUsage(
            int taskId,
            int usageId,
            BigDecimal usageHours,
            BigDecimal consumableCost) {

        execute(client -> client.updateUsage(
                taskId,
                usageId,
                usageHours,
                consumableCost
        ));
    }

    // ------------------------------------------------------------------
    // Crew availability (Logistics Officer)
    // ------------------------------------------------------------------

    public void updateCrewAvailability(int crewMemberId, boolean available) {
        execute(client -> client.updateCrewAvailability(crewMemberId, available));
    }

    // The crew now, and again after every change pushed by the server.
    public void subscribeToCrew(Consumer<List<CrewRow>> onCrew) {
        CrisisClient client = sessionController.getClient();
        Runnable load = () -> client.getAllCrew().whenComplete((crew, error) ->
                Platform.runLater(() -> {
                    if (error != null) {
                        onError.accept(ClientErrors.messageOf(error));
                    } else {
                        onCrew.accept(crew.stream()
                                .map(c -> new CrewRow(c.getId(), c.getFullName(),
                                        c.getCrewRole().name(), c.getCurrentStationId(),
                                        c.getStatus().name(), c.getAvailability().name()))
                                .toList());
                    }
                }));
        client.onResourcesUpdated(load);
        load.run();
    }
}
