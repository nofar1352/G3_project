package client.boundary;

import client.control.DispatcherDisplay;
import client.control.ReservationClientController;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

public class DispatcherView implements DispatcherDisplay {

    private final Parent root;
    private final ListView<Integer> availableResources = new ListView<>();
    private final Label availabilityStatus = new Label("Availability not loaded");

    private IntConsumer cancellationCountRequest;
    private IntConsumer cancellationRequest;
    private Integer pendingCancellationTask;

    private final Label result = new Label();
    private final ReservationClientController controller;

    public DispatcherView() {

        controller = new ReservationClientController(this);

        TextField task = new TextField();
        task.setPromptText("Task ID");

        TextField resources = new TextField();
        resources.setPromptText("Resource IDs (comma separated)");

        Button reserveButton = new Button("Reserve");

        // Handle manual resource reservation.
        reserveButton.setOnAction(e -> {
            try {

                int taskId = Integer.parseInt(
                        task.getText().trim());

                List<Integer> resourceIds = Arrays.stream(
                                resources.getText().split(",", -1))
                        .map(String::trim)
                        .map(Integer::valueOf)
                        .toList();

                reserve(taskId, resourceIds);

            } catch (NumberFormatException ex) {
                showError("Enter valid task and resource IDs");
            }
        });

        // Select the automatic allocation criterion.
        ComboBox<String> criterion = new ComboBox<>();

        criterion.getItems().add("closest");
        criterion.setValue("closest");

        Button allocateButton =
                new Button("Automatic Allocation");

        // Handle automatic resource allocation.
        allocateButton.setOnAction(e -> {
            try {

                int taskId = Integer.parseInt(
                        task.getText().trim());

                controller.allocate(taskId, criterion.getValue());

            } catch (NumberFormatException ex) {
                showError("Enter a valid task ID");
            }
        });

        // Display and refresh available resources.
        Button refreshButton = new Button("Refresh Availability");

        refreshButton.setOnAction(
                e -> controller.refreshAvailability());

        availableResources.setPrefHeight(120);

        // Request task cancellation.
        Button cancelButton = new Button("Cancel Task");

        cancelButton.setOnAction(e -> {
            try {
                cancelTask(Integer.parseInt(task.getText().trim()));
            } catch (NumberFormatException ex) {
                showError("Enter a valid task ID");
            }
        });

        root = new VBox(
                8,
                task,
                resources,
                reserveButton,
                new Separator(),
                criterion,
                allocateButton,
                new Separator(),
                new Label("Available resource IDs"),
                availableResources,
                refreshButton,
                availabilityStatus,
                new Separator(),
                cancelButton,
                result
        );
    }

    public ReservationClientController getController() {
        return controller;
    }

    public Parent getRoot() {
        return root;
    }

    // Ensure that GUI updates run on the JavaFX Application Thread.
    private void display(String message) {

        if (Platform.isFxApplicationThread()) {
            result.setText(message);
        } else {
            Platform.runLater(() -> result.setText(message));
        }
    }

    @Override
    public void showResult(boolean success) {
        display(success
                ? "Reservation successful"
                : "Reservation failed");
    }

    @Override
    public void showError(String message) {
        display(message);
    }

    public void reserve(int taskId, List<Integer> resourceIds) {
        controller.reserve(taskId, resourceIds);
    }

    @Override
    public void showConflict(String message) {
        display(message);
    }

    // Bind non-blocking handlers supplied by TaskClientController during integration.
    public void connectCancellation(IntConsumer countRequest,
                                    IntConsumer cancelRequest) {

        cancellationCountRequest =
                Objects.requireNonNull(countRequest);

        cancellationRequest =
                Objects.requireNonNull(cancelRequest);
    }

    // Display the updated list of available resources.
    @Override
    public void showAvailableResources(List<Integer> ids) {

        List<Integer> snapshot = List.copyOf(ids);

        onFx(() -> {
            availableResources.getItems().setAll(snapshot);

            availabilityStatus.setText(
                    "Available resources: " + snapshot.size());
        });
    }

    // Clear outdated availability data when a refresh fails.
    @Override
    public void showAvailabilityError(String message) {

        onFx(() -> {
            availableResources.getItems().clear();
            availabilityStatus.setText(message);
        });
    }

    private void onFx(Runnable action) {

        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }

    // Request the number of tasks affected by cancellation.
    public void cancelTask(int taskId) {

        onFx(() -> {

            if (taskId <= 0) {

                showError("Invalid task ID");

            } else if (cancellationCountRequest == null
                    || cancellationRequest == null) {

                showError("Cancellation connection not configured");

            } else if (pendingCancellationTask != null) {

                showError("A cancellation request is already pending");

            } else {

                pendingCancellationTask = taskId;

                try {
                    cancellationCountRequest.accept(taskId);
                } catch (RuntimeException ex) {
                    showCancellationError(
                            "Unable to request cancellation count");
                }
            }
        });
    }

    // Called with the affected task count returned by the server.
    @Override
    public void confirmCancellation(int count) {

        onFx(() -> {

            showCancellationCount(count);

            if (pendingCancellationTask == null) {
                return;
            }

            int taskId = pendingCancellationTask;

            if (count <= 0) {
                confirmCancel(taskId, false);
                return;
            }

            Alert alert = new Alert(
                    Alert.AlertType.CONFIRMATION,
                    "Cancel task " + taskId
                            + "? Affected tasks: " + count,
                    ButtonType.YES,
                    ButtonType.NO
            );

            alert.setTitle("Confirm cancellation");
            alert.setHeaderText("Task cancellation");

            confirmCancel(
                    taskId,
                    alert.showAndWait().orElse(ButtonType.NO)
                            == ButtonType.YES
            );
        });
    }

    // Send the cancellation request only after user confirmation.
    public void confirmCancel(int taskId, boolean confirmed) {

        onFx(() -> {

            if (!Objects.equals(pendingCancellationTask, taskId)) {
                return;
            }

            pendingCancellationTask = null;

            if (confirmed && cancellationRequest != null) {

                try {
                    cancellationRequest.accept(taskId);
                } catch (RuntimeException ex) {
                    showCancellationError(
                            "Unable to send cancellation request");
                }
            }
        });
    }

    // The integration handler must report count-request failures here.
    public void showCancellationError(String message) {

        onFx(() -> {
            pendingCancellationTask = null;
            showError(message);
        });
    }

    public void showCancellationCount(int count) {
        display("Affected tasks: " + count);
    }

    public void showEquipmentFailure(int taskId, int equipmentId) {

        display("Equipment " + equipmentId
                + " failed. Replacement required for task "
                + taskId);
    }
}
