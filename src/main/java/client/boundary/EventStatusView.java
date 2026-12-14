package client.boundary;

import client.control.EventClientController;
import common.entity.EventType;

import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.util.Objects;

public class EventStatusView {

    private final Parent root;
    private final EventClientController controller;
    private final Label statusLabel;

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

        statusLabel = new Label("Waiting for event updates...");
        statusLabel.setWrapText(true);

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
                eventIdField,
                statusButton,
                cancelButton,
                closeButton,
                new Separator(),
                statusLabel
        );

        layout.setPadding(new Insets(20));

        this.root = layout;

        controller.subscribeToUpdates();
    }

    public void renderStatus(String update) {

        statusLabel.setText(update);
        statusLabel.setStyle("-fx-text-fill: green;");
    }

    private void showError(String error) {

        statusLabel.setText(error);
        statusLabel.setStyle("-fx-text-fill: red;");
    }

    public Parent getRoot() {

        return root;
    }
}