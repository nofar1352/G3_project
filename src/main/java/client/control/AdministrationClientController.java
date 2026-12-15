package client.control;

import client.CrisisClient;
import common.entity.EventStatus;
import common.entity.EventType;
import common.entity.UserRole;
import common.protocol.Messages;
import javafx.application.Platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Accounts, initial data and event history for the Administrator screen. */
public class AdministrationClientController {

    private final CrisisClient client;
    private Consumer<String> onError = message -> { };

    public AdministrationClientController(CrisisClient client) {
        this.client = Objects.requireNonNull(client);
    }

    public void setOnError(Consumer<String> onError) {
        this.onError = Objects.requireNonNull(onError);
    }

    public List<String> getRoles() {
        return names(UserRole.values());
    }

    public List<String> getEventTypes() {
        return names(EventType.values());
    }

    public List<String> getEventStatuses() {
        return names(EventStatus.values());
    }

    public void loadAccounts(Consumer<List<AccountRow>> onResult) {
        deliver(client.listAccounts().thenApply(accounts -> accounts.stream()
                .map(a -> new AccountRow(a.id(), a.username(), a.role().name(), a.crewMemberId()))
                .toList()), onResult);
    }

    // id null: new account. Blank password: keep the current one.
    public void saveAccount(Integer id, String username, String password, String role,
                            Integer crewMemberId, Consumer<Integer> onResult) {
        if (role == null) {
            onError.accept("Select a role");
            return;
        }
        deliver(client.saveAccount(new Messages.AccountRequest(
                id, username, password, UserRole.valueOf(role), crewMemberId)), onResult);
    }

    public void loadInitialData(Path file, Runnable onResult) {
        String json;
        try {
            json = Files.readString(file);
        } catch (IOException e) {
            onError.accept("Cannot read the file: " + e.getMessage());
            return;
        }
        deliver(client.loadInitialData(json), ignored -> onResult.run());
    }

    // A null value means "any".
    public void findEvents(LocalDate from, LocalDate to, String type, String status,
                           Consumer<List<EventRow>> onResult) {
        deliver(client.listEvents(new Messages.EventFilter(from, to,
                        type == null ? null : EventType.valueOf(type),
                        status == null ? null : EventStatus.valueOf(status)))
                .thenApply(events -> events.stream().map(EventRow::of).toList()), onResult);
    }

    public void loadHistory(int eventId, Consumer<String> onResult) {
        deliver(client.getEventHistory(eventId).thenApply(AdministrationClientController::describe), onResult);
    }

    private static String describe(Messages.EventHistory history) {
        EventRow event = EventRow.of(history.event());
        return "Event " + event.id() + ": " + event.name() + " [" + event.status() + "]"
                + "\nType: " + event.type() + "\nLocation: " + event.location()
                + "\nOpened: " + event.opened() + "\nEnded: " + event.ended()
                + "\n\nTasks and reserved resources:\n" + lines(history.tasks())
                + "\n\nSettlement: " + (history.settlement() == null ? "None" : history.settlement())
                + "\n\nTimeline:\n" + lines(history.timeline());
    }

    private static String lines(List<String> lines) {
        return lines.isEmpty() ? "None" : String.join("\n", lines);
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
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
