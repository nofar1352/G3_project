package client.boundary;

import client.control.CrewRow;
import client.control.ResourceClientController;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/** Logistics Officer: mark crew members as unavailable (vacation, illness) or available again. */
public class CrewAvailabilityView {

    private final ResourceClientController controller;
    private final Parent root;
    private final TableView<CrewRow> table = new TableView<>();
    private final Label message = new Label();

    public CrewAvailabilityView(ResourceClientController controller) {
        this.controller = Objects.requireNonNull(controller);
        Label title = new Label("CrisisSync - Crew Availability");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        addColumn("ID", row -> String.valueOf(row.id()));
        addColumn("Name", CrewRow::name);
        addColumn("Role", CrewRow::role);
        addColumn("Station ID", row -> String.valueOf(row.stationId()));
        addColumn("Status", CrewRow::status);
        addColumn("Availability", CrewRow::availability);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPrefHeight(380);

        Button unavailable = new Button("Mark Unavailable (vacation / illness)");
        unavailable.setOnAction(e -> update(false));
        Button available = new Button("Mark Available");
        available.setOnAction(e -> update(true));
        message.setWrapText(true);

        controller.setOnSuccess(() -> show("Crew availability updated", "green"));
        controller.setOnError(error -> show(error, "red"));

        root = new VBox(12, title, table, new HBox(8, unavailable, available), message);
        controller.subscribeToCrew(this::showCrew);
    }

    public Parent getRoot() {
        return root;
    }

    private void update(boolean available) {
        CrewRow selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            show("Select a crew member", "red");
        } else {
            controller.updateCrewAvailability(selected.id(), available);
        }
    }

    // Keep the selected crew member when the server pushes an update.
    private void showCrew(List<CrewRow> crew) {
        CrewRow selected = table.getSelectionModel().getSelectedItem();
        table.getItems().setAll(crew);
        if (selected != null) {
            crew.stream().filter(row -> row.id() == selected.id()).findFirst()
                    .ifPresent(table.getSelectionModel()::select);
        }
    }

    private void addColumn(String title, Function<CrewRow, String> value) {
        TableColumn<CrewRow, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        table.getColumns().add(column);
    }

    private void show(String text, String color) {
        message.setStyle("-fx-text-fill: " + color + ";");
        message.setText(text);
    }
}
