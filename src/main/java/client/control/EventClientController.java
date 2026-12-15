package client.control;

import client.CrisisClient;
import common.entity.EventType;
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

    public void openEvent(String name,
                          EventType type,
                          String location) {

        CrisisClient client = sessionController.getClient();

        client.openEvent(name, type, location)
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
}