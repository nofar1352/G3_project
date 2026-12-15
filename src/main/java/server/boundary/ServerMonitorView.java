package server.boundary;

import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.scene.layout.Priority;

import java.util.List;
import java.util.function.Consumer;

public class ServerMonitorView {

    private Parent root;

    private final ListView<String> connectionsList;
    private final TextArea logArea;
    private final Label connectionCount;
    private final CheckBox rejectSettlement =
            new CheckBox("Simulate: the external system rejects settlements");
    private Consumer<Boolean> onRejectSettlement = reject -> { };

    public ServerMonitorView() {

        Label title = new Label("CrisisSync - Server Monitor");

        title.setStyle(
                "-fx-font-size: 24px; -fx-font-weight: bold;");

        connectionCount = new Label("Connected Clients: 0");

        Label connectionsTitle =
                new Label("Client Connections");

        connectionsList = new ListView<>();
        connectionsList.setPrefHeight(200);

        // Display connection status using colors
        connectionsList.setCellFactory(list -> new ListCell<>() {

            @Override
            protected void updateItem(String item, boolean empty) {

                super.updateItem(item, empty);

                if (empty || item == null) {

                    setText(null);
                    setStyle("");

                } else {

                    setText(item);

                    if (item.endsWith(" | DISCONNECTED")) {

                        setStyle("-fx-text-fill: red;");

                    } else if (item.endsWith(" | CONNECTED")) {

                        setStyle("-fx-text-fill: green;");

                    } else {

                        setStyle("");
                    }
                }
            }
        });

        rejectSettlement.setOnAction(e ->
                onRejectSettlement.accept(rejectSettlement.isSelected()));

        Label logTitle = new Label("Server Activity Log");

        logArea = new TextArea();
        logArea.setEditable(false);
        logArea.setWrapText(true);
        logArea.setPrefHeight(300);

        VBox layout = new VBox(15);

        layout.setPadding(new Insets(20));

        layout.getChildren().addAll(
                title,
                connectionCount,
                connectionsTitle,
                connectionsList,
                rejectSettlement,
                logTitle,
                logArea
        );

        VBox.setVgrow(connectionsList, Priority.ALWAYS);
        VBox.setVgrow(logArea, Priority.ALWAYS);

        root = layout;
    }

    public void displayConnections(List<String> clients) {

        connectionsList.getItems().setAll(clients);

        // Count only currently connected clients
        long connectedCount = clients.stream()
                .filter(client ->
                        client.endsWith(" | CONNECTED"))
                .count();

        connectionCount.setText(
                "Connected Clients: " + connectedCount);
    }

    public void displayLogs(List<String> logs) {

        logArea.setText(String.join("\n", logs));

        logArea.positionCaret(logArea.getLength());
    }

    public void setOnRejectSettlement(Consumer<Boolean> action) {
        onRejectSettlement = action;
    }

    public Parent getRoot() {

        return root;
    }
}