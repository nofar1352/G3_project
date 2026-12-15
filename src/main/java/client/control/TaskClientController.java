package client.control;

import client.CrisisClient;
import client.boundary.DispatcherView;
import client.boundary.FieldCommanderView;

import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.math.BigDecimal;

/**
 * Client-side control for the task life-cycle:
 * - completion reported by a Field Commander (FieldCommanderView)
 * - cancellation requested by a Dispatcher (DispatcherView)
 * Views talk only to this controller; only this controller talks to CrisisClient.
 */
public class TaskClientController {

    private final CrisisClient client;
    private FieldCommanderView commanderView;

    public TaskClientController(CrisisClient client) {
        this.client = Objects.requireNonNull(client);
        // Observer: the server pushes TASKS_UPDATED after every committed change.
        client.onTasksUpdated(this::tasksUpdated);
    }

    // ------------------------------------------------------------------
    // Field Commander: report task completion (FR-03)
    // ------------------------------------------------------------------

    public void setFieldCommanderView(FieldCommanderView view) {
        this.commanderView = Objects.requireNonNull(view);
    }

    public void completeTask(int taskId) {
        FieldCommanderView view = commanderView;
        if (taskId <= 0) {
            view.showCompletionError("Enter a valid task ID");
            return;
        }

        view.setBusy(true);
        client.completeTask(taskId).whenComplete((ignored, error) -> {
            view.setBusy(false);
            if (error == null) {
                view.showCompletionSuccess("Task " + taskId + " completed, resources released");
            } else {
                view.showCompletionError(messageOf(error));
            }
        });
    }

    // ------------------------------------------------------------------
    // Dispatcher: cancel a task after seeing how many tasks it affects
    // ------------------------------------------------------------------

    // Binds the cancellation buttons that DispatcherView already has.
    public void connectDispatcher(DispatcherView view) {
        view.connectCancellation(
                taskId -> requestCancellationCount(view, taskId),
                taskId -> cancelTask(view, taskId));
    }

    // Step 1: ask the server how many tasks will be cancelled.
    private void requestCancellationCount(DispatcherView view, int taskId) {
        client.countCancellation(taskId).whenComplete((count, error) -> {
            if (error == null) {
                view.confirmCancellation(count);   // view shows Yes/No dialog
            } else {
                view.showCancellationError(messageOf(error));
            }
        });
    }

    // Step 2: after the Dispatcher confirms, cancel for real.
    private void cancelTask(DispatcherView view, int taskId) {
        client.cancelTask(taskId).whenComplete((cancelled, error) -> {
            if (error == null) {
                view.showError(cancelled == 0
                        ? "Task " + taskId + " is already finished, nothing cancelled"
                        : cancelled + " task(s) cancelled");
            } else {
                view.showCancellationError(messageOf(error));
            }
        });
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private void tasksUpdated() {
        FieldCommanderView view = commanderView;
        if (view != null) {
            view.showTasksUpdated();
        }
    }

    // Turns a failed future into a message a user can read.
    private static String messageOf(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof CrisisClient.ServerRejectedException rejected) {
            return rejected.getMessage();
        }
        return "Connection problem: " + cause.getMessage();
    }

    public void loadUsageRecords(int taskId) {

        if (taskId <= 0) {
            commanderView.showCompletionError("Invalid task ID");
            return;
        }

        client.getUsageByTask(taskId)
                .whenComplete((records, error) -> {

                    if (error == null) {
                        commanderView.showUsageRecords(records);
                    } else {
                        commanderView.showCompletionError(
                                messageOf(error));
                    }
                });
    }

    public void updateUsage(
            int taskId,
            int usageId,
            BigDecimal usageHours,
            BigDecimal consumableCost) {

        client.updateUsage(
                taskId,
                usageId,
                usageHours,
                consumableCost
        ).whenComplete((ignored, error) -> {

            if (error == null) {
                commanderView.showUsageSuccess(
                        "Usage data saved successfully");

                loadUsageRecords(taskId);

            } else {
                commanderView.showCompletionError(
                        messageOf(error));
            }
        });
    }
}
