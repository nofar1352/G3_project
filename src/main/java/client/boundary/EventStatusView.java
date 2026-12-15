package client.boundary;

import client.control.EventClientController;
import common.entity.EventType;

import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Set;
import javafx.scene.layout.VBox;

import java.util.Objects;

public class EventStatusView {

    private final TreeView<String> taskTree;
    private final Parent root;
    private final EventClientController controller;
    private final TextArea statusLabel;

    public EventStatusView(EventClientController controller) {

        this.controller = Objects.requireNonNull(controller);

        Label title = new Label("CrisisSync - Event Management");

        title.setStyle(
                "-fx-font-size: 22px; -fx-font-weight: bold;");

        TextField nameField = new TextField();
        nameField.setPromptText("Event name");

        ComboBox<EventType> typeBox = new ComboBox<>();
        typeBox.getItems().setAll(EventType.values());
        typeBox.setPromptText("Select event type");

        TextField locationField = new TextField();
        locationField.setPromptText("Event location");

        Button openButton = new Button("Open Event");

        TextField eventIdField = new TextField();
        eventIdField.setPromptText("Event ID");

        Button statusButton = new Button("Get Status");
        Button cancelButton = new Button("Cancel Event");
        Button closeButton = new Button("Close Event");

        statusLabel = new TextArea("Waiting for event updates...");
        statusLabel.setWrapText(true);
        statusLabel.setEditable(false);
        statusLabel.setPrefRowCount(15);
        TreeItem<String> treeRoot = new TreeItem<>("Tasks");
        treeRoot.setExpanded(true);

        taskTree = new TreeView<>(treeRoot);
        taskTree.setPrefHeight(250);
        openButton.setOnAction(e -> {

            try {

                controller.openEvent(
                        nameField.getText(),
                        typeBox.getValue(),
                        locationField.getText()
                );

            } catch (RuntimeException ex) {

                showError(ex.getMessage());
            }
        });

        statusButton.setOnAction(e -> {

            try {

                int eventId =
                        Integer.parseInt(eventIdField.getText());

                controller.requestStatus(eventId);

            } catch (NumberFormatException ex) {

                showError("Invalid event ID");
            }
        });

        cancelButton.setOnAction(e -> {

            try {

                int eventId =
                        Integer.parseInt(eventIdField.getText());

                controller.cancelEvent(eventId);

            } catch (NumberFormatException ex) {

                showError("Invalid event ID");
            }
        });

        closeButton.setOnAction(e -> {

            try {

                int eventId =
                        Integer.parseInt(eventIdField.getText());

                controller.closeEvent(eventId);

            } catch (NumberFormatException ex) {

                showError("Invalid event ID");
            }
        });

        controller.setOnUpdate(this::renderStatus);
        controller.setOnError(this::showError);

        TextField commanderIdField = new TextField();
        commanderIdField.setPromptText("Field Commander ID");

        Button filterButton = new Button("Filter Events");

        ComboBox<Integer> filteredEvents = new ComboBox<>();
        filteredEvents.setPromptText("Select event");

        filterButton.setOnAction(e -> {
            try {
                int commanderId = Integer.parseInt(
                        commanderIdField.getText().trim());

                controller.findEventsByCommander(
                        commanderId,
                        eventIds -> {
                            filteredEvents.getItems().setAll(eventIds);

                            if (eventIds.isEmpty()) {
                                showError("No matching events");
                            }
                        });

            } catch (NumberFormatException ex) {
                showError("Invalid commander ID");
            }
        });

        filteredEvents.setOnAction(e -> {
            Integer eventId = filteredEvents.getValue();

            if (eventId != null) {
                eventIdField.setText(String.valueOf(eventId));
                controller.requestStatus(eventId);
            }
        });

        VBox layout = new VBox(
                12,
                title,
                new Label("Create New Event"),
                nameField,
                typeBox,
                locationField,
                openButton,
                new Separator(),
                new Label("Manage Existing Event"),
                commanderIdField,
                filterButton,
                filteredEvents,
                eventIdField,
                statusButton,
                cancelButton,
                closeButton,
                new Separator(),
                statusLabel,
                new Label("Task Tree"),
                taskTree

        );

        layout.setPadding(new Insets(20));

        this.root = layout;

        controller.subscribeToUpdates();
    }

    public void renderStatus(String update) {

        statusLabel.setText(update);
        statusLabel.setStyle("-fx-text-fill: green;");

        TreeItem<String> treeRoot = new TreeItem<>("Tasks");
        treeRoot.setExpanded(true);

        Map<Integer, TreeItem<String>> tasks =
                new LinkedHashMap<>();

        Set<Integer> dependentTasks = new HashSet<>();

        TreeItem<String> currentTask = null;
        boolean readingDependencies = false;

        for (String line : update.split("\\R")) {

            line = line.trim();

            if (line.equals("Task dependencies:")) {
                readingDependencies = true;
                continue;
            }

            if (!readingDependencies) {

                if (line.matches("Task \\d+:.*")) {

                    int taskId = Integer.parseInt(
                            line.substring(5, line.indexOf(':')));

                    currentTask = new TreeItem<>(line);
                    currentTask.setExpanded(true);

                    tasks.put(taskId, currentTask);

                } else if (currentTask != null
                        && (line.startsWith("Status:")
                        || line.startsWith("Resource:")
                        || line.startsWith("Time exceeded:"))) {

                    currentTask.getChildren().add(
                            new TreeItem<>(line));
                }

            } else if (line.matches("Task \\d+ -> Task \\d+")) {

                String[] parts = line.split(" -> ");

                int predecessorId =
                        Integer.parseInt(parts[0].substring(5));

                int successorId =
                        Integer.parseInt(parts[1].substring(5));

                if (tasks.containsKey(predecessorId)
                        && tasks.containsKey(successorId)) {

                    TreeItem<String> predecessor =
                            tasks.get(predecessorId);

                    TreeItem<String> successor =
                            tasks.get(successorId);

                    predecessor.getChildren().add(
                            new TreeItem<>("Successor: "
                                    + successor.getValue()));

                    dependentTasks.add(successorId);
                }
            }
        }

        treeRoot.getChildren().addAll(tasks.values());

        taskTree.setRoot(treeRoot);
    }
    private void showError(String error) {

        statusLabel.setText(error);
        statusLabel.setStyle("-fx-text-fill: red;");
    }
    public Parent getRoot() {
        return root;
    }

}