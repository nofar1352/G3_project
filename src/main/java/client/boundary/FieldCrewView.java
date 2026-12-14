package client.boundary;

import client.control.ResourceClientController;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

public class FieldCrewView {

    private Parent root;
    private final ResourceClientController controller;

    public FieldCrewView(ResourceClientController controller) {

        this.controller = controller;

        Label title = new Label("CrisisSync - Field Crew");

        title.setStyle(
                "-fx-font-size: 24px; -fx-font-weight: bold;");

        TextField resourceField = new TextField();
        resourceField.setPromptText("Enter resource ID");

        Button reportButton = new Button("Report Failure");

        Label message = new Label();
        message.setWrapText(true);

        reportButton.setOnAction(event -> {

            try {
                int id = Integer.parseInt(
                        resourceField.getText().trim());

                if (id <= 0) {
                    throw new NumberFormatException();
                }

                reportFailure(id);

            } catch (NumberFormatException e) {

                message.setStyle("-fx-text-fill: red;");
                message.setText("Invalid resource ID");
            }
        });

        controller.setOnSuccess(() -> {

            message.setStyle("-fx-text-fill: green;");
            message.setText("Failure reported successfully");
        });

        controller.setOnError(error -> {

            message.setStyle("-fx-text-fill: red;");
            message.setText(error);
        });

        VBox layout = new VBox(
                15,
                title,
                new Label("Resource ID:"),
                resourceField,
                reportButton,
                message
        );

        layout.setPadding(new Insets(20));

        root = layout;
    }

    public void reportFailure(int id) {
        controller.reportFailure(id);
    }

    public Parent getRoot() {
        return root;
    }
}