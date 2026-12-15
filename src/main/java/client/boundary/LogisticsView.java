package client.boundary;

import client.control.EquipmentRow;
import client.control.ResourceClientController;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;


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
        TableView<EquipmentRow> table = new TableView<>();

        TableColumn<EquipmentRow, String> idColumn =
                new TableColumn<>("ID");

        idColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        String.valueOf(data.getValue().id())));

        TableColumn<EquipmentRow, String> typeColumn =
                new TableColumn<>("Equipment Type");

        typeColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().type()));

        TableColumn<EquipmentRow, String> stationColumn =
                new TableColumn<>("Station ID");

        stationColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        String.valueOf(
                                data.getValue().stationId())));

        TableColumn<EquipmentRow, String> statusColumn =
                new TableColumn<>("Status");

        statusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().status()));

        TableColumn<EquipmentRow, String> hoursColumn =
                new TableColumn<>("Engine Hours");

        hoursColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        String.valueOf(
                                data.getValue().engineHours())));

        TableColumn<EquipmentRow, String> versionColumn =
                new TableColumn<>("Version");

        versionColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        String.valueOf(
                                data.getValue().version())));

        // Last status update column
        TableColumn<EquipmentRow, String> lastUpdateColumn =
                new TableColumn<>("Last Status Update");

        lastUpdateColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().lastUpdate()));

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
        ComboBox<String> statusBox =
                new ComboBox<>();

        statusBox.getItems().addAll(controller.getEditableStatuses());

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

                        selectedEquipmentId = selected.id();

                        expectedVersion = selected.version();

                        statusBox.setValue(selected.status());

                        stationField.setText(
                                String.valueOf(
                                        selected.stationId()));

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

        Button loadButton = new Button("Load Equipment");
        loadButton.setOnAction(event -> controller.loadEquipment());

        VBox layout = new VBox(
                15,
                title,
                loadButton,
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

    public void editEquipment(int id, String status) {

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