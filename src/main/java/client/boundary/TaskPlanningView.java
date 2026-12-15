package client.boundary;

import client.control.EventRow;
import client.control.TaskPlanningClientController;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Dispatcher screen: add tasks to an open event and change task dependencies. */
public class TaskPlanningView {

    private final TaskPlanningClientController controller;
    private final Parent root;
    private final ComboBox<EventRow> events = new ComboBox<>();
    private final TextField nameField = field("Task name");
    private final TextField minutesField = field("Estimated duration (minutes)");
    private final CheckList predecessors = new CheckList(110);
    private final CheckList newPredecessors = new CheckList(110);
    private final Label changedTask = new Label();
    private final Button changeButton = new Button("Change Dependencies");
    private TaskTree.Selection selected;
    private int shownPredecessorsOf = -1;
    private final Map<String, Spinner<Integer>> quantities = new LinkedHashMap<>();
    private final TaskTree taskTree = new TaskTree();
    private final Label result = new Label();

    public TaskPlanningView(TaskPlanningClientController controller) {
        this.controller = Objects.requireNonNull(controller);
        controller.setCallbacks(message -> show(message, "green"), message -> show(message, "red"));

        events.setPromptText("Select an open event");
        events.setMaxWidth(Double.MAX_VALUE);
        events.setOnAction(e -> loadStatus());
        taskTree.setOnSelect(this::selectTask);
        selectTask(null);
        result.setWrapText(true);

        GridPane requirements = new GridPane(10, 5);
        int index = 0;
        for (String type : controller.getRequirementTypes()) {
            Spinner<Integer> quantity = new Spinner<>(0, 20, 0);
            quantity.setPrefWidth(75);
            quantities.put(type, quantity);
            requirements.add(new Label(type), index % 2 * 2, index / 2);
            requirements.add(quantity, index % 2 * 2 + 1, index / 2);
            index++;
        }

        Button createButton = new Button("Create Task");
        createButton.setOnAction(e -> createTask());
        changeButton.setOnAction(e -> changeDependencies());

        root = new VBox(8,
                events,
                taskTree.getRoot(),
                result,
                new Separator(),
                new Label("New task"),
                nameField, minutesField,
                new Label("Required resources (one Field Commander is always included)"),
                requirements,
                new Label("Predecessors (optional)"),
                predecessors.getRoot(), createButton,
                new Separator(),
                changedTask, newPredecessors.getRoot(), changeButton);

        controller.subscribeToOpenEvents(this::showEvents);
    }

    public Parent getRoot() {
        return root;
    }

    // Keep the selected event when the list is refreshed by a server push.
    private void showEvents(List<EventRow> rows) {
        EventRow selected = events.getValue();
        events.getItems().setAll(rows);
        events.setValue(selected == null ? null : rows.stream()
                .filter(row -> row.id() == selected.id()).findFirst().orElse(null));
        loadStatus();
    }

    private void loadStatus() {
        EventRow selected = events.getValue();
        if (selected == null) {
            showTasks("");
        } else {
            controller.loadStatus(selected.id(), this::showTasks);
        }
    }

    private void createTask() {
        EventRow event = events.getValue();
        if (event == null) {
            show("Select an event", "red");
            return;
        }
        Map<String, Integer> required = new LinkedHashMap<>();
        quantities.forEach((type, spinner) -> required.put(type, spinner.getValue()));
        try {
            controller.createTask(event.id(), nameField.getText(),
                    Integer.parseInt(minutesField.getText().trim()),
                    required, predecessors.getChecked());
        } catch (NumberFormatException e) {
            show("Enter the duration in minutes", "red");
        }
    }

    private void changeDependencies() {
        controller.changeDependencies(selected.taskId(), newPredecessors.getChecked());
    }

    private void showTasks(String statusText) {
        shownPredecessorsOf = -1;
        taskTree.show(statusText);
        Map<Integer, String> tasks = new LinkedHashMap<>();
        for (TaskTree.Selection task : taskTree.getTasks()) {
            if (!task.status().equals("Cancelled")) {
                tasks.put(task.taskId(), task.title() + " (" + task.status() + ")");
            }
        }
        predecessors.setItems(tasks);
        newPredecessors.setItems(tasks);
        showPredecessors();
    }

    // Only the dependencies of a Blocked task may change.
    private void selectTask(TaskTree.Selection task) {
        selected = task;
        boolean blocked = task != null && task.status().equals("Blocked");
        changeButton.setDisable(!blocked);
        changedTask.setText(blocked ? "Predecessors of " + task.title()
                : "To change dependencies, click a Blocked task in the tree");
        showPredecessors();
    }

    // Start from the current predecessors, so nothing is removed by mistake.
    private void showPredecessors() {
        int taskId = selected == null ? -1 : selected.taskId();
        if (taskId != shownPredecessorsOf) {
            newPredecessors.setChecked(taskTree.getPredecessors(taskId));
            shownPredecessorsOf = taskId;
        }
    }

    private static TextField field(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        return field;
    }

    private void show(String message, String color) {
        result.setStyle("-fx-text-fill: " + color + ";");
        result.setText(message);
    }
}
