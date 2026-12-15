package client.boundary;

import client.control.ResourceClientController;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

public class FieldCrewView {

    private final TextField resourceField = new TextField();
    private Parent root;
    private final ResourceClientController controller;

    public FieldCrewView(ResourceClientController controller) {

        this.controller = controller;

        Label title = new Label("CrisisSync - Field Crew");

        title.setStyle(
                "-fx-font-size: 24px; -fx-font-weight: bold;");

        resourceField.setPromptText("Enter resource ID (or click it in the task tree)");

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
            message.setText("Operation completed successfully");
        });

        controller.setOnError(error -> {

            message.setStyle("-fx-text-fill: red;");
            message.setText(error);
        });
        TextField crewIdField = new TextField();
        crewIdField.setPromptText("Enter crew member ID");

        CheckBox availableCheckBox = new CheckBox("Available");

        Button shiftButton = new Button("Update Shift Availability");

        shiftButton.setOnAction(event -> {
            try {
                int id = Integer.parseInt(
                        crewIdField.getText().trim());

                if (id <= 0) {
                    throw new NumberFormatException();
                }

                controller.startShift(
                        id, availableCheckBox.isSelected());

            } catch (NumberFormatException e) {
                message.setStyle("-fx-text-fill: red;");
                message.setText("Invalid crew member ID");
            }
        });
        VBox layout = new VBox(
                15,
                title,
                new Label("Crew Member ID:"),
                crewIdField,
                availableCheckBox,
                shiftButton,
                new Separator(),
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

    // The resource clicked in the task tree.
    public void selectResource(int resourceId) {
        resourceField.setText(String.valueOf(resourceId));
    }

    public Parent getRoot() {
        return root;
    }
}