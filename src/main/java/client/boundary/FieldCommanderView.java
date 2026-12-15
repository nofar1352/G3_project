package client.boundary;

import client.control.FieldCommanderDisplay;
import client.control.TaskClientController;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Separator;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.List;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Field Commander screen: report completion of the assigned Active task.
 * Talks only to TaskClientController (ECB: boundary -> control).
 */
public class FieldCommanderView implements FieldCommanderDisplay {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Parent root;
    private final TaskClientController controller;

    private final TextField taskIdField = new TextField();
    private final Button completeButton =
            new Button("Report Task Completion");

    private final Label result = new Label();
    private final Label updates = new Label("No updates yet");

    private final ComboBox<String> usageRecords = new ComboBox<>();
    private final TextField usageHoursField = new TextField();
    private final TextField consumableCostField = new TextField();

    private final Button loadUsageButton =
            new Button("Load Usage Records");

    private final Button saveUsageButton =
            new Button("Save Usage");

    private int loadedTaskId = -1;

    public FieldCommanderView(TaskClientController controller) {

        this.controller = Objects.requireNonNull(controller);
        controller.setFieldCommanderView(this);

        taskIdField.setPromptText("Task ID (or click it in the task tree)");
        usageHoursField.setPromptText("Engine Hours");
        consumableCostField.setPromptText("Consumable Cost");

        usageRecords.setPromptText("Select Usage Record");
        usageRecords.setMaxWidth(Double.MAX_VALUE);

        saveUsageButton.setDisable(true);

        taskIdField.textProperty().addListener(
                (observable, oldValue, newValue) -> {
                    loadedTaskId = -1;
                    usageRecords.getItems().clear();
                    saveUsageButton.setDisable(true);
                });

        loadUsageButton.setOnAction(e -> {
            try {
                int taskId = Integer.parseInt(
                        taskIdField.getText().trim());

                if (taskId <= 0) {
                    throw new NumberFormatException();
                }

                loadedTaskId = taskId;

                taskIdField.setDisable(true);
                loadUsageButton.setDisable(true);
                saveUsageButton.setDisable(true);
                completeButton.setDisable(true);

                controller.loadUsageRecords(taskId);

            } catch (NumberFormatException ex) {
                showCompletionError("Enter a valid task ID");
            }
        });

        saveUsageButton.setOnAction(e -> {
            try {
                String selected = usageRecords.getValue();

                if (selected == null) {
                    showCompletionError("Select a usage record");
                    return;
                }

                int taskId = Integer.parseInt(
                        taskIdField.getText().trim());

                if (taskId != loadedTaskId) {
                    showCompletionError("Load usage records first");
                    return;
                }

                int usageId = Integer.parseInt(
                        selected.split("\\|", 2)[0].trim());

                BigDecimal hours = new BigDecimal(
                        usageHoursField.getText().trim());

                BigDecimal cost = new BigDecimal(
                        consumableCostField.getText().trim());

                if (hours.signum() < 0 || cost.signum() < 0) {
                    showCompletionError(
                            "Hours and costs cannot be negative");
                    return;
                }

                taskIdField.setDisable(true);
                loadUsageButton.setDisable(true);
                saveUsageButton.setDisable(true);
                completeButton.setDisable(true);

                controller.updateUsage(
                        taskId, usageId, hours, cost);

            } catch (NumberFormatException ex) {
                showCompletionError(
                        "Enter valid hours and consumable cost");
            }
        });

        completeButton.setOnAction(e -> {
            try {
                int taskId = Integer.parseInt(
                        taskIdField.getText().trim());

                controller.completeTask(taskId);

            } catch (NumberFormatException ex) {
                showCompletionError("Enter a valid task ID");
            }
        });

        root = new VBox(8,
                new Label("Field Commander"),
                taskIdField,
                loadUsageButton,
                usageRecords,
                usageHoursField,
                consumableCostField,
                saveUsageButton,
                new Separator(),
                completeButton,
                result,
                updates);
    }

    // The task clicked in the task tree.
    public void selectTask(int taskId) {
        if (!taskIdField.isDisabled() && !taskIdField.getText().equals(String.valueOf(taskId))) {
            taskIdField.setText(String.valueOf(taskId));
        }
    }

    public Parent getRoot() {
        return root;
    }

    // ------------------------------------------------------------------
    // Called by TaskClientController (possibly from a network thread)
    // ------------------------------------------------------------------

    // Disable the button while a request is pending, so it is not sent twice.
    public void setBusy(boolean busy) {
        onFx(() -> {
            completeButton.setDisable(busy);
            taskIdField.setDisable(busy);
            loadUsageButton.setDisable(busy);
            saveUsageButton.setDisable(
                    busy || usageRecords.getItems().isEmpty());
        });
    }

    public void showCompletionSuccess(String message) {
        onFx(() -> {
            result.setStyle("-fx-text-fill: green;");
            result.setText(message);
            taskIdField.clear();
            usageRecords.getItems().clear();
            usageHoursField.clear();
            consumableCostField.clear();
            loadedTaskId = -1;
            setBusy(false);
        });
    }

    public void showCompletionError(String message) {
        onFx(() -> {
            result.setStyle("-fx-text-fill: red;");
            result.setText(message);
            setBusy(false);
        });
    }

    public void showUsageRecords(List<String> records) {
        onFx(() -> {
            usageRecords.getItems().setAll(records);
            usageRecords.getSelectionModel().clearSelection();
            setBusy(false);
        });
    }

    public void showUsageSuccess(String message) {
        onFx(() -> {
            result.setStyle("-fx-text-fill: green;");
            result.setText(message);
            usageHoursField.clear();
            consumableCostField.clear();
        });
    }

    // Live update pushed by the server.
    public void showTasksUpdated() {
        onFx(() -> updates.setText(
                "Tasks updated by the server at "
                        + LocalTime.now().format(TIME)));
    }

    // JavaFX controls may only be changed on the JavaFX Application Thread.
    private void onFx(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}