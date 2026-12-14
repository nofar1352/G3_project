package client.boundary;

import client.control.ResourceClientController;
import common.entity.Equipment;
import common.entity.ResourceStatus;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

import java.time.format.DateTimeFormatter;

public class LogisticsView {

    private Parent root;
    private final ResourceClientController controller;

    private int selectedEquipmentId = -1;
    private int expectedVersion = -1;

    private boolean refreshingTable = false;

    private final TextField stationField;

    public LogisticsView(ResourceClientController controller) {

        this.controller = controller;

        Label title = new Label("CrisisSync - Logistics");

        title.setStyle(
                "-fx-font-size: 24px; -fx-font-weight: bold;");

        // Equipment table
        TableView<Equipment> table = new TableView<>();

        TableColumn<Equipment, String> idColumn =
                new TableColumn<>("ID");

        idColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        String.valueOf(data.getValue().getId())));

        TableColumn<Equipment, String> typeColumn =
                new TableColumn<>("Equipment Type");

        typeColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getEquipmentType().name()));

        TableColumn<Equipment, String> stationColumn =
                new TableColumn<>("Station ID");

        stationColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        String.valueOf(
                                data.getValue().getCurrentStationId())));

        TableColumn<Equipment, String> statusColumn =
                new TableColumn<>("Status");

        statusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getStatus().name()));

        TableColumn<Equipment, String> hoursColumn =
                new TableColumn<>("Engine Hours");

        hoursColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        String.valueOf(
                                data.getValue().getEngineHours())));

        TableColumn<Equipment, String> versionColumn =
                new TableColumn<>("Version");

        versionColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        String.valueOf(
                                data.getValue().getVersion())));

        // Last status update column
        TableColumn<Equipment, String> lastUpdateColumn =
                new TableColumn<>("Last Status Update");

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

        lastUpdateColumn.setCellValueFactory(data -> {

            var lastUpdate =
                    data.getValue().getLastStatusUpdate();

            return new SimpleStringProperty(
                    lastUpdate == null
                            ? "-"
                            : lastUpdate.format(formatter));
        });

        lastUpdateColumn.setPrefWidth(180);

        table.getColumns().addAll(
                idColumn,
                typeColumn,
                stationColumn,
                statusColumn,
                hoursColumn,
                versionColumn,
                lastUpdateColumn
        );

        // Editing controls
        ComboBox<ResourceStatus> statusBox =
                new ComboBox<>();

        statusBox.getItems().addAll(
                ResourceStatus.Available,
                ResourceStatus.Reserved,
                ResourceStatus.OutOfService
        );

        stationField = new TextField();
        stationField.setPromptText("Station ID");

        Button saveButton = new Button("Save");
        saveButton.setDisable(true);

        Label selectedLabel =
                new Label("Select equipment to edit");

        Label message = new Label();
        message.setWrapText(true);

        // Select equipment and remember its original version
        table.getSelectionModel()
                .selectedItemProperty()
                .addListener((observable, oldValue, selected) -> {

                    if (refreshingTable || saveButton.isDisabled()
                            && selectedEquipmentId > 0) {
                        return;
                    }

                    if (selected != null) {

                        selectedEquipmentId = selected.getId();

                        expectedVersion = selected.getVersion();

                        statusBox.setValue(selected.getStatus());

                        stationField.setText(
                                String.valueOf(
                                        selected.getCurrentStationId()));

                        selectedLabel.setText(
                                "Equipment ID: " + selectedEquipmentId
                                        + " | Expected Version: "
                                        + expectedVersion);

                        saveButton.setDisable(false);
                    }
                });

        // Save status and station in one atomic operation
        saveButton.setOnAction(event -> {

            if (selectedEquipmentId <= 0
                    || statusBox.getValue() == null) {

                message.setStyle("-fx-text-fill: red;");
                message.setText("Please select equipment and status");

                return;
            }
            try {

                int stationId = Integer.parseInt(
                        stationField.getText().trim());

                if (stationId <= 0) {
                    throw new NumberFormatException();
                }

                saveButton.setDisable(true);
                table.setDisable(true);
                statusBox.setDisable(true);
                stationField.setDisable(true);

                message.setStyle("-fx-text-fill: black;");
                message.setText("Saving equipment...");

                editEquipment(
                        selectedEquipmentId,
                        statusBox.getValue()
                );

            } catch (NumberFormatException e) {

                message.setStyle("-fx-text-fill: red;");
                message.setText("Invalid station ID");
            }
        });

        // Receive equipment updates without overwriting the edit
        controller.setOnEquipmentLoaded(equipment -> {

            refreshingTable = true;

            try {

                table.setItems(
                        FXCollections.observableArrayList(equipment));

                table.getSelectionModel().clearSelection();

            } finally {

                refreshingTable = false;
            }
        });

        // Successful operation
        controller.setOnSuccess(() -> {

            message.setStyle("-fx-text-fill: green;");
            message.setText("Equipment updated successfully");

            selectedEquipmentId = -1;
            expectedVersion = -1;

            selectedLabel.setText("Select equipment to edit");

            statusBox.setValue(null);
            stationField.clear();

            table.getSelectionModel().clearSelection();

            table.setDisable(false);
            statusBox.setDisable(false);
            stationField.setDisable(false);
            saveButton.setDisable(true);

            controller.loadEquipment();
        });

        // Failed operation or conflict
        controller.setOnError(error -> {

            message.setStyle("-fx-text-fill: red;");
            message.setText(error);

            selectedEquipmentId = -1;
            expectedVersion = -1;

            selectedLabel.setText(
                    "Select equipment again before saving");

            statusBox.setValue(null);
            stationField.clear();

            table.getSelectionModel().clearSelection();

            table.setDisable(false);
            statusBox.setDisable(false);
            stationField.setDisable(false);
            saveButton.setDisable(true);
        });

        HBox statusRow = new HBox(
                10,
                new Label("Status:"),
                statusBox
        );

        HBox stationRow = new HBox(
                10,
                new Label("Station:"),
                stationField
        );

        VBox layout = new VBox(
                15,
                title,
                table,
                selectedLabel,
                statusRow,
                stationRow,
                saveButton,
                message
        );

        layout.setPadding(new Insets(20));

        VBox.setVgrow(table, Priority.ALWAYS);

        root = layout;

        // Automatic server updates
        controller.subscribeToUpdates();
        controller.loadEquipment();
    }

    public void editEquipment(int id, ResourceStatus status) {

        int stationId = Integer.parseInt(
                stationField.getText().trim());

        controller.updateEquipment(
                id,
                status,
                stationId,
                expectedVersion
        );
    }

    public Parent getRoot() {

        return root;
    }
}