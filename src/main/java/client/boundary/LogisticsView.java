package client.boundary;

import client.control.EquipmentRow;
import client.control.ResourceClientController;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Function;

/** The equipment table, and the form that updates the selected item. */
public class LogisticsView {

    private final Parent root;
    private final ResourceClientController controller;

    private final TableView<EquipmentRow> table = new TableView<>();
    private final ComboBox<String> statusBox = new ComboBox<>();
    private final TextField stationField = new TextField();
    private final Button updateButton = new Button("Update");
    private final Label selectedLabel = new Label();
    private final Label message = new Label();

    // The row as it was when the user selected it. Its version is sent with the update.
    private EquipmentRow selected;

    public LogisticsView(ResourceClientController controller) {
        this.controller = controller;

        Label title = new Label("CrisisSync - Equipment");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");

        addColumn("ID", EquipmentRow::id, 60);
        addColumn("Equipment Type", EquipmentRow::type, 160);
        addColumn("Status", EquipmentRow::status, 110);
        addColumn("Station ID", EquipmentRow::stationId, 90);
        addColumn("Engine Hours", EquipmentRow::engineHours, 110);
        addColumn("Last Status Update", EquipmentRow::lastUpdate, 170);
        addColumn("Version", EquipmentRow::version, 80);
        table.getSelectionModel().selectedItemProperty().addListener((o, old, row) -> {
            if (row != null) {
                select(row);
            }
        });

        Button loadButton = new Button("Load Equipment");
        loadButton.setOnAction(e -> controller.loadEquipment());
        statusBox.getItems().setAll(controller.getStatuses());
        stationField.setPromptText("Station ID");
        updateButton.setOnAction(e -> update());
        message.setWrapText(true);

        VBox layout = new VBox(15, title, loadButton, table, selectedLabel,
                new HBox(10, new Label("Status:"), statusBox),
                new HBox(10, new Label("Station:"), stationField),
                updateButton, message);
        layout.setPadding(new Insets(20));
        VBox.setVgrow(table, Priority.ALWAYS);
        root = layout;
        select(null);

        controller.setOnEquipmentLoaded(this::showEquipment);
        controller.setOnSuccess(() -> finish("Equipment updated successfully", "green"));
        controller.setOnError(error -> finish(error, "red"));
        controller.setOnConflict(this::showConflict);
        controller.subscribeToUpdates();
        controller.loadEquipment();
    }

    private void addColumn(String name, Function<EquipmentRow, Object> value, double width) {
        TableColumn<EquipmentRow, Object> column = new TableColumn<>(name);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        table.getColumns().add(column);
    }

    // A live update replaces the table, but not the form the user is filling.
    private void showEquipment(List<EquipmentRow> equipment) {
        table.getSelectionModel().clearSelection();
        table.getItems().setAll(equipment);
    }

    private void select(EquipmentRow row) {
        selected = row;
        updateButton.setDisable(row == null);
        statusBox.setValue(row == null ? null : row.status());
        stationField.setText(row == null ? "" : String.valueOf(row.stationId()));
        selectedLabel.setText(row == null ? "Select equipment to edit"
                : "Equipment ID: " + row.id() + " | Expected Version: " + row.version());
    }

    private void update() {
        try {
            int stationId = Integer.parseInt(stationField.getText().trim());
            updateButton.setDisable(true);
            controller.updateEquipment(selected.id(), statusBox.getValue(), stationId, selected.version());
        } catch (NumberFormatException e) {
            showMessage("Invalid station ID", "red");
        }
    }

    // After an answer from the server the user selects again, to work on the current version.
    private void finish(String text, String color) {
        table.getSelectionModel().clearSelection();
        select(null);
        showMessage(text, color);
    }

    private void showConflict(String text) {
        finish(text, "red");
        Alert alert = new Alert(Alert.AlertType.WARNING, text);
        alert.initOwner(root.getScene().getWindow());
        alert.setTitle("Conflict Alert");
        alert.setHeaderText("Conflict: your update was not saved");
        alert.show();
    }

    private void showMessage(String text, String color) {
        message.setStyle("-fx-font-weight: bold; -fx-text-fill: " + color + ";");
        message.setText(text);
    }

    public Parent getRoot() {
        return root;
    }
}
