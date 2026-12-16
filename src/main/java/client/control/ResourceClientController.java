package client.control;

import client.CrisisClient;
import common.entity.Equipment;
import common.entity.ResourceStatus;
import javafx.application.Platform;

import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Loads and updates the equipment through the server. */
public class ResourceClientController {

    private static final DateTimeFormatter UPDATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final CrisisClient client;

    private Runnable onSuccess = () -> { };
    private Consumer<String> onError = message -> { };
    private Consumer<String> onConflict = message -> { };
    private Consumer<List<EquipmentRow>> onEquipmentLoaded = rows -> { };

    public ResourceClientController(ClientSessionController session) {
        client = session.getClient();
    }

    public List<String> getStatuses() {
        return Arrays.stream(ResourceStatus.values()).map(Enum::name).toList();
    }

    public void loadEquipment() {
        client.getAllEquipment().whenComplete((equipment, error) -> Platform.runLater(() -> {
            if (error != null) {
                onError.accept(ClientSessionController.messageOf(error));
            } else {
                onEquipmentLoaded.accept(equipment.stream()
                        .map(ResourceClientController::toRow).toList());
            }
        }));
    }

    public void updateEquipment(int id, String status, int stationId, int expectedVersion) {
        client.updateEquipment(id, ResourceStatus.valueOf(status), stationId, expectedVersion)
                .whenComplete((ignored, error) -> Platform.runLater(() -> {
                    if (error != null
                            && ClientSessionController.causeOf(error) instanceof CrisisClient.ConflictException) {
                        onConflict.accept(ClientSessionController.messageOf(error));
                    } else if (error != null) {
                        onError.accept(ClientSessionController.messageOf(error));
                    } else {
                        onSuccess.run();
                    }
                }));
    }

    // Reload the table whenever the server broadcasts a change.
    public void subscribeToUpdates() {
        client.onResourcesUpdated(this::loadEquipment);
    }

    // The screen gets display rows, never entities (ECB).
    private static EquipmentRow toRow(Equipment e) {
        return new EquipmentRow(
                e.getId(),
                e.getEquipmentType().name(),
                e.getCurrentStationId(),
                e.getStatus().name(),
                e.getEngineHours(),
                e.getVersion(),
                e.getLastStatusUpdate().format(UPDATE_TIME));
    }

    public void setOnSuccess(Runnable callback) {
        onSuccess = callback;
    }

    public void setOnError(Consumer<String> callback) {
        onError = callback;
    }

    public void setOnConflict(Consumer<String> callback) {
        onConflict = callback;
    }

    public void setOnEquipmentLoaded(Consumer<List<EquipmentRow>> callback) {
        onEquipmentLoaded = callback;
    }
}
