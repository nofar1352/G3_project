package client.boundary;

import client.control.DispatcherDisplay;
import client.control.ReservationClientController;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntConsumer;

public class DispatcherView implements DispatcherDisplay {

    private final Parent root;
    private final CheckList availableResources = new CheckList(150);
    private final Label availabilityStatus = new Label("Availability not loaded");

    private IntConsumer cancellationCountRequest;
    private IntConsumer cancellationRequest;
    private Integer pendingCancellationTask;

    private final Label result = new Label();
    private final ReservationClientController controller;

    // Filled automatically when the server reports an equipment failure.
    private final Label failureAlert = new Label();
    private Integer reportedTask;
    private Integer reportedEquipment;

    private TaskTree.Selection selected;
    private final Label selectedLabel = new Label();
    private final ComboBox<String> criterion = new ComboBox<>();
    private final Button reserveButton = new Button("Reserve Checked Resources");
    private final Button allocateButton = new Button("Automatic Allocation");
    private final Button replaceButton = new Button();
    private final Button cancelButton = new Button("Cancel Task");

    public DispatcherView() {

        controller = new ReservationClientController(this);

        selectedLabel.setStyle("-fx-font-weight: bold;");
        result.setWrapText(true);
        result.setStyle("-fx-font-weight: bold;");
        failureAlert.setStyle("-fx-text-fill: red; -fx-font-weight: bold;");
        failureAlert.setWrapText(true);

        criterion.getItems().add("closest");
        criterion.setValue("closest");

        reserveButton.setOnAction(e ->
                reserve(selected.taskId(), availableResources.getChecked()));

        allocateButton.setOnAction(e ->
                controller.allocate(selected.taskId(), criterion.getValue()));

        cancelButton.setOnAction(e -> cancelTask(selected.taskId()));

        replaceButton.setOnAction(e -> {
            List<Integer> replacement = availableResources.getChecked();
            if (replacement.size() != 1) {
                showError("Check exactly one replacement in the available resources");
            } else {
                controller.replace(failedTask(), failedEquipment(), replacement.getFirst());
            }
        });

        root = new VBox(8,
                selectedLabel,
                new FlowPane(8, 8, allocateButton, criterion, reserveButton, replaceButton, cancelButton),
                result,
                availabilityStatus,
                availableResources.getRoot());
        selectTask(null);
    }

    // The task clicked in the task tree, or null. Only actions its state allows are enabled.
    public void selectTask(TaskTree.Selection task) {
        if (task == null || selected == null || task.taskId() != selected.taskId()) {
            result.setText("");
        }
        selected = task;
        String status = task == null ? "" : task.status();
        selectedLabel.setText(task == null
                ? "Click a task in the tree to work on it"
                : "Selected: " + task.title() + " (" + status + ")");
        reserveButton.setDisable(!status.equals("Ready"));
        allocateButton.setDisable(!status.equals("Ready"));
        cancelButton.setDisable(task == null || status.equals("Completed") || status.equals("Cancelled"));
        updateReplaceButton();
    }

    private boolean selectedNeedsReplacement() {
        return selected != null && selected.failedEquipment() != null;
    }

    // The selected task if it needs a replacement, otherwise the last reported failure.
    private Integer failedTask() {
        return selectedNeedsReplacement() ? Integer.valueOf(selected.taskId()) : reportedTask;
    }

    private Integer failedEquipment() {
        return selectedNeedsReplacement() ? selected.failedEquipment() : reportedEquipment;
    }

    private void updateReplaceButton() {
        replaceButton.setDisable(failedTask() == null);
        replaceButton.setText(failedTask() == null ? "Replace Failed Equipment"
                : "Replace Equipment " + failedEquipment() + " of Task " + failedTask());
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
    public void showAvailableResources(List<String> resources) {

        List<String> snapshot = List.copyOf(resources);

        onFx(() -> {
            Map<Integer, String> items = new LinkedHashMap<>();
            for (String line : snapshot) {
                items.put(Integer.valueOf(line.split("\\|")[0].trim()), line);
            }
            availableResources.setItems(items);

            availabilityStatus.setText(
                    "Available resources (check the ones to reserve): " + snapshot.size());
        });
    }

    // Clear outdated availability data when a refresh fails.
    @Override
    public void showAvailabilityError(String message) {

        onFx(() -> {
            availableResources.setItems(Map.of());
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

    @Override
    public void showEquipmentFailure(int taskId, int equipmentId) {
        onFx(() -> {
            reportedTask = taskId;
            reportedEquipment = equipmentId;
            updateReplaceButton();
            failureAlert.setText("Equipment " + equipmentId
                    + " failed. Replacement required for task " + taskId);
        });
    }

    @Override
    public void showReplacementDone() {
        onFx(() -> {
            failureAlert.setText("");
            reportedTask = null;
            reportedEquipment = null;
            availableResources.setChecked(List.of());
            updateReplaceButton();
        });
    }

    // Placed above the tabs, so it is seen from every Dispatcher screen.
    public Label getFailureAlert() {
        return failureAlert;
    }
}
