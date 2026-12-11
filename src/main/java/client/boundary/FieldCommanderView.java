package client.boundary;

import client.control.TaskClientController;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Field Commander screen: report completion of the assigned Active task.
 * Talks only to TaskClientController (ECB: boundary -> control).
 */
public class FieldCommanderView {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Parent root;
    private final TaskClientController controller;

    private final TextField taskIdField = new TextField();
    private final Button completeButton = new Button("Report Task Completion");
    private final Label result = new Label();
    private final Label updates = new Label("No updates yet");

    public FieldCommanderView(TaskClientController controller) {
        this.controller = Objects.requireNonNull(controller);
        controller.setFieldCommanderView(this);

        taskIdField.setPromptText("Task ID");

        completeButton.setOnAction(e -> {
            try {
                int taskId = Integer.parseInt(taskIdField.getText().trim());
                controller.completeTask(taskId);
            } catch (NumberFormatException ex) {
                showCompletionError("Enter a valid task ID");
            }
        });

        root = new VBox(8,
                new Label("Field Commander"),
                taskIdField,
                completeButton,
                result,
                updates);
    }

    public Parent getRoot() {
        return root;
    }

    // ------------------------------------------------------------------
    // Called by TaskClientController (possibly from a network thread)
    // ------------------------------------------------------------------

    // Disable the button while a request is pending, so it is not sent twice.
    public void setBusy(boolean busy) {
        onFx(() -> completeButton.setDisable(busy));
    }

    public void showCompletionSuccess(String message) {
        onFx(() -> {
            result.setStyle("-fx-text-fill: green;");
            result.setText(message);
            taskIdField.clear();
        });
    }

    public void showCompletionError(String message) {
        onFx(() -> {
            result.setStyle("-fx-text-fill: red;");
            result.setText(message);
        });
    }

    // Live update pushed by the server.
    public void showTasksUpdated() {
        onFx(() -> updates.setText("Tasks updated by the server at " + LocalTime.now().format(TIME)));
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
