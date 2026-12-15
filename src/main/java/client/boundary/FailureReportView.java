package client.boundary;

import client.control.ResourceClientController;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.util.Objects;

/** Field Commander: report equipment that failed during an Active task. */
public class FailureReportView {

    private final Parent root;
    private final TextField equipmentField = new TextField();

    public FailureReportView(ResourceClientController controller) {
        Objects.requireNonNull(controller);
        equipmentField.setPromptText("Failed equipment ID (or click it in the task tree)");
        Label message = new Label();
        message.setWrapText(true);

        controller.setOnSuccess(() -> {
            message.setStyle("-fx-text-fill: green;");
            message.setText("Failure reported. The dispatcher was notified");
        });
        controller.setOnError(error -> {
            message.setStyle("-fx-text-fill: red;");
            message.setText(error);
        });

        Button report = new Button("Report Equipment Failure");
        report.setOnAction(e -> {
            try {
                controller.reportFailure(Integer.parseInt(equipmentField.getText().trim()));
            } catch (NumberFormatException ex) {
                message.setStyle("-fx-text-fill: red;");
                message.setText("Enter a valid equipment ID");
            }
        });
        root = new VBox(8, new Separator(), new Label("Equipment failure"), equipmentField, report, message);
    }

    public void selectResource(int resourceId) {
        equipmentField.setText(String.valueOf(resourceId));
    }

    public Parent getRoot() {
        return root;
    }
}
