package client.control;

import client.CrisisClient;
import common.entity.EventStatus;
import common.entity.EventType;
import common.protocol.Messages;
import java.util.Arrays;
import java.util.List;
import javafx.application.Platform;

import java.util.Objects;
import java.util.function.Consumer;

public class EventClientController {

    private final ClientSessionController sessionController;

    private int currentEventId = -1;

    private Consumer<String> onUpdate = update -> {};
    private Consumer<String> onError = error -> {};

    public EventClientController(
            ClientSessionController sessionController) {

        this.sessionController =
                Objects.requireNonNull(sessionController);
    }

    // Event types for the screen, which does not use entities.
    public List<String> getEventTypes() {
        return Arrays.stream(EventType.values()).map(Enum::name).toList();
    }

    // Coordinates may be blank, but automatic allocation needs them.
    public void openEvent(String name, String typeName, String location,
                          String latitude, String longitude) {
        openEvent(name,
                typeName == null ? null : EventType.valueOf(typeName),
                location,
                coordinate(latitude),
                coordinate(longitude));
    }

    private static Double coordinate(String text) {
        try {
            return text.isBlank() ? null : Double.valueOf(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Latitude and longitude must be numbers", e);
        }
    }

    public void openEvent(String name,
                          EventType type,
                          String location,
                          Double latitude,
                          Double longitude) {

        CrisisClient client = sessionController.getClient();

        client.openEvent(name, type, location, latitude, longitude)
                .thenAccept(eventId ->
                        Platform.runLater(() -> {

                            currentEventId = eventId;

                            handleUpdate(
                                    "Event " + eventId + " opened");

                            refreshStatus();
                        }))
                .exceptionally(this::handleError);
    }

    public void cancelEvent(int eventId) {

        CrisisClient client = sessionController.getClient();

        client.cancelEvent(eventId)
                .thenAccept(result ->
                        Platform.runLater(() -> {

                            currentEventId = eventId;

                            refreshStatus();
                        }))
                .exceptionally(this::handleError);
    }

    public void closeEvent(int eventId) {

        CrisisClient client = sessionController.getClient();

        client.closeEvent(eventId)
                .thenAccept(closed ->
                        Platform.runLater(() -> {

                            if (closed) {

                                currentEventId = eventId;

                                refreshStatus();

                            } else {

                                onError.accept(
                                        "Event cannot be closed");
                            }
                        }))
                .exceptionally(this::handleError);
    }

    public void requestStatus(int eventId) {

        currentEventId = eventId;

        CrisisClient client = sessionController.getClient();

        client.getEventStatus(eventId)
                .thenAccept(status ->
                        Platform.runLater(() -> {

                            if (currentEventId == eventId) {
                                handleUpdate(status);
                            }
                        }))
                .exceptionally(this::handleError);
    }

    public void handleUpdate(String update) {

        onUpdate.accept(update);
    }

    public void refreshStatus() {

        if (currentEventId > 0
                && sessionController.isConnected()) {

            requestStatus(currentEventId);
        }
    }

    public void subscribeToUpdates() {

        sessionController.getClient()
                .onResourcesUpdated(() ->
                        Platform.runLater(this::refreshStatus));
    }

    public void setOnUpdate(Consumer<String> onUpdate) {

        this.onUpdate = Objects.requireNonNull(onUpdate);
    }

    public void setOnError(Consumer<String> onError) {

        this.onError = Objects.requireNonNull(onError);
    }

    private Void handleError(Throwable error) {

        Throwable cause = error.getCause() != null
                ? error.getCause()
                : error;

        Platform.runLater(() ->
                onError.accept(cause.getMessage()));

        return null;
    }
    public void findEventsByCommander(
            int commanderId,
            Consumer<List<Integer>> onResult) {

        sessionController.getClient()
                .getEventsByCommander(commanderId)
                .thenAccept(eventIds ->
                        Platform.runLater(() ->
                                onResult.accept(eventIds)))
                .exceptionally(this::handleError);
    }

    // Events of the logged-in crew member: now, and after every server push.
    public void subscribeToMyEvents(Consumer<List<Integer>> onResult) {

        CrisisClient client = sessionController.getClient();

        Runnable load = () -> client.getMyEvents()
                .thenAccept(eventIds ->
                        Platform.runLater(() ->
                                onResult.accept(eventIds)))
                .exceptionally(this::handleError);

        client.onTasksUpdated(load);
        load.run();
    }

    // Open events now, and again after every change pushed by the server.
    public void subscribeToOpenEvents(Consumer<List<EventRow>> onResult) {

        CrisisClient client = sessionController.getClient();

        Runnable load = () -> client.listEvents(new Messages.EventFilter(
                        null, null, null, EventStatus.Open))
                .thenAccept(events -> {
                    List<EventRow> rows = events.stream().map(EventRow::of).toList();
                    Platform.runLater(() -> onResult.accept(rows));
                })
                .exceptionally(this::handleError);

        client.onTasksUpdated(load);
        load.run();
    }

    // The event shown now, or -1.
    public int getCurrentEventId() {
        return currentEventId;
    }
}
