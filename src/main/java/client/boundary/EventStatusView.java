package client.boundary;

import client.control.EventClientController;
import client.control.EventRow;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Dispatcher screen: every open event, the live status of the selected one,
 * and all the actions on the event and on its tasks.
 */
public class EventStatusView {

    private final Parent root;
    private final EventClientController controller;
    private final TaskTree taskTree = new TaskTree();
    private final ListView<EventRow> events = new ListView<>();
    private final Label summary = new Label("Select an event");
    private final TextArea details = new TextArea();
    private final Label message = new Label();

    private List<EventRow> openEvents = List.of();
    // Null: show every open event.
    private Set<Integer> commanderEvents;

    // taskActions: reservation, allocation, replacement and cancellation of the selected task.
    public EventStatusView(EventClientController controller, DispatcherView taskActions) {

        this.controller = Objects.requireNonNull(controller);

        Label title = new Label("CrisisSync - Event Management");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        events.setPrefHeight(130);
        events.setMinHeight(130);
        events.setPlaceholder(new Label("No open events"));
        events.getSelectionModel().selectedItemProperty().addListener((o, old, row) -> {
            if (row != null && row.id() != controller.getCurrentEventId()) {
                message.setText("");
                controller.requestStatus(row.id());
            }
        });

        Button cancelButton = new Button("Cancel Event");
        cancelButton.setOnAction(e -> {
            EventRow event = selectedEvent();
            if (event != null && confirmed("Cancel event " + event.id() + " - " + event.name()
                    + " and all its unfinished tasks?")) {
                controller.cancelEvent(event.id());
            }
        });

        Button closeButton = new Button("Close Event");
        closeButton.setOnAction(e -> {
            EventRow event = selectedEvent();
            if (event != null) {
                controller.closeEvent(event.id());
            }
        });

        summary.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        message.setWrapText(true);
        details.setEditable(false);
        details.setPrefRowCount(12);
        TitledPane detailsPane = new TitledPane("Full details", details);
        detailsPane.setExpanded(false);

        taskTree.setOnSelect(taskActions::selectTask);
        controller.setOnUpdate(this::renderStatus);
        controller.setOnError(this::showError);

        TitledPane newEvent = new TitledPane("Open a new event", newEventForm());
        newEvent.setExpanded(false);

        root = new VBox(10,
                title,
                newEvent,
                new Label("Open events"),
                events,
                commanderFilter(),
                new FlowPane(8, 8, closeButton, cancelButton),
                message,
                new Separator(),
                summary,
                taskTree.getRoot(),
                taskActions.getRoot(),
                detailsPane);

        controller.subscribeToUpdates();
        controller.subscribeToOpenEvents(rows -> {
            openEvents = rows;
            showEvents();
        });
    }

    private Parent newEventForm() {
        TextField nameField = field("Event name");
        ComboBox<String> typeBox = new ComboBox<>();
        typeBox.getItems().setAll(controller.getEventTypes());
        typeBox.setPromptText("Select event type");
        TextField locationField = field("Event location");
        TextField latitudeField = field("Latitude, e.g. 32.91 (needed for automatic allocation)");
        TextField longitudeField = field("Longitude, e.g. 35.29");

        Button openButton = new Button("Open Event");
        openButton.setOnAction(e -> {
            try {
                message.setText("");
                controller.openEvent(nameField.getText(), typeBox.getValue(),
                        locationField.getText(), latitudeField.getText(), longitudeField.getText());
            } catch (RuntimeException ex) {
                showError(ex.getMessage());
            }
        });
        return new VBox(8, nameField, typeBox, locationField, latitudeField, longitudeField, openButton);
    }

    // Show only the events of one Field Commander.
    private Parent commanderFilter() {
        TextField commanderIdField = field("Field Commander ID");
        HBox.setHgrow(commanderIdField, Priority.ALWAYS);

        Button filterButton = new Button("Filter Events");
        filterButton.setOnAction(e -> {
            try {
                controller.findEventsByCommander(Integer.parseInt(commanderIdField.getText().trim()), ids -> {
                    commanderEvents = Set.copyOf(ids);
                    showEvents();
                });
            } catch (NumberFormatException ex) {
                showError("Invalid commander ID");
            }
        });

        Button allButton = new Button("Show All");
        allButton.setOnAction(e -> {
            commanderEvents = null;
            commanderIdField.clear();
            showEvents();
        });
        return new HBox(8, commanderIdField, filterButton, allButton);
    }

    // The list is refreshed by server pushes: the shown event stays selected.
    private void showEvents() {
        List<EventRow> rows = openEvents.stream()
                .filter(row -> commanderEvents == null || commanderEvents.contains(row.id())).toList();
        events.getItems().setAll(rows);
        selectCurrentEvent();
    }

    private void selectCurrentEvent() {
        events.getItems().stream().filter(row -> row.id() == controller.getCurrentEventId()).findFirst()
                .ifPresentOrElse(events.getSelectionModel()::select, events.getSelectionModel()::clearSelection);
    }

    private EventRow selectedEvent() {
        EventRow event = events.getSelectionModel().getSelectedItem();
        if (event == null) {
            showError("Select an open event");
        }
        return event;
    }

    private static boolean confirmed(String question) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.YES, ButtonType.NO);
        alert.setHeaderText(null);
        return alert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    public void renderStatus(String update) {

        message.setText("");
        details.setText(update);
        // The part before the tasks: details of the event and its progress.
        summary.setText(update.split("\\R\\R?Tasks:", 2)[0].replaceAll("\\R+", "\n").trim());
        taskTree.show(update);
        selectCurrentEvent();
    }

    private void showError(String error) {

        message.setStyle("-fx-text-fill: red; -fx-font-weight: bold;");
        message.setText(error);
    }

    private static TextField field(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        return field;
    }

    public Parent getRoot() {
        return root;
    }
}
