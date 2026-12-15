package client.control;

import client.CrisisClient;
import common.entity.CrewRole;
import common.entity.EquipmentType;
import common.entity.EventStatus;
import common.protocol.Messages;
import javafx.application.Platform;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Builds the task tree of an open event for the Dispatcher screen. */
public class TaskPlanningClientController {

    private final CrisisClient client;
    private Consumer<String> onMessage = message -> { };
    private Consumer<String> onError = message -> { };

    public TaskPlanningClientController(CrisisClient client) {
        this.client = Objects.requireNonNull(client);
    }

    public void setCallbacks(Consumer<String> onMessage, Consumer<String> onError) {
        this.onMessage = Objects.requireNonNull(onMessage);
        this.onError = Objects.requireNonNull(onError);
    }

    // The Field Commander is not listed: every package gets exactly one.
    public List<String> getRequirementTypes() {
        return Stream.concat(
                Arrays.stream(CrewRole.values()).filter(role -> role != CrewRole.FieldCommander),
                Arrays.stream(EquipmentType.values())).map(Enum::name).toList();
    }

    // Open events now, and again after every change pushed by the server.
    public void subscribeToOpenEvents(Consumer<List<EventRow>> onEvents) {
        client.onTasksUpdated(() -> loadOpenEvents(onEvents));
        loadOpenEvents(onEvents);
    }

    private void loadOpenEvents(Consumer<List<EventRow>> onEvents) {
        deliver(client.listEvents(new Messages.EventFilter(null, null, null, EventStatus.Open))
                .thenApply(events -> events.stream().map(EventRow::of).toList()), onEvents);
    }

    public void loadStatus(int eventId, Consumer<String> onStatus) {
        deliver(client.getEventStatus(eventId), onStatus);
    }

    // quantities: requirement type -> how many.
    public void createTask(int eventId, String name, int estimatedMinutes,
                           Map<String, Integer> quantities, List<Integer> predecessorIds) {
        List<String> requirements = new ArrayList<>();
        requirements.add(CrewRole.FieldCommander.name());
        quantities.forEach((type, count) -> {
            for (int i = 0; i < count; i++) {
                requirements.add(type);
            }
        });
        deliver(client.createTask(eventId, name, estimatedMinutes, requirements, predecessorIds),
                taskId -> onMessage.accept("Task " + taskId + " created"));
    }

    public void changeDependencies(int taskId, List<Integer> predecessorIds) {
        deliver(client.changeDependencies(taskId, predecessorIds),
                status -> onMessage.accept("Dependencies of task " + taskId + " updated. Status: " + status));
    }

    private <T> void deliver(CompletableFuture<T> request, Consumer<T> onResult) {
        request.whenComplete((result, error) -> Platform.runLater(() -> {
            if (error != null) {
                onError.accept(ClientErrors.messageOf(error));
            } else {
                onResult.accept(result);
            }
        }));
    }
}
