package client.control;

import client.CrisisClient;
import common.entity.Equipment;
import common.entity.ResourceStatus;
import javafx.application.Platform;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.math.BigDecimal;

public class ResourceClientController {

    private final ClientSessionController sessionController;

    private Runnable onSuccess = () -> {};
    private Consumer<String> onError = message -> {};
    private Consumer<List<Equipment>> onEquipmentLoaded = list -> {};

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

    public void loadEquipment() {

        CrisisClient client = sessionController.getClient();

        if (client == null || !sessionController.isConnected()
                || sessionController.getUserId() <= 0) {

            Platform.runLater(() ->
                    onError.accept("Not logged in to server"));

            return;
        }

        CompletableFuture
                .supplyAsync(client::getAllEquipment)
                .thenCompose(future -> future)
                .whenComplete((equipment, error) -> {

                    Platform.runLater(() -> {

                        if (error == null) {
                            onEquipmentLoaded.accept(equipment);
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

        if (client == null || !sessionController.isConnected()
                || sessionController.getUserId() <= 0) {

            Platform.runLater(() ->
                    onError.accept("Not logged in to server"));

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
            Consumer<List<Equipment>> callback) {

        this.onEquipmentLoaded =
                Objects.requireNonNull(callback);
    }

    public void updateEquipment(
            int id,
            ResourceStatus status,
            int stationId,
            int expectedVersion) {

        if (id <= 0 || status == null
                || stationId <= 0 || expectedVersion < 0) {

            onError.accept("Invalid equipment details");
            return;
        }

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
}