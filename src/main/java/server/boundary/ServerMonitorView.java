package server.boundary;

import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/** Server screen: connected clients (IP, host name, status) and the concurrency log. */
public class ServerMonitorView {

    private final Parent root;
    private final ListView<String> connections = new ListView<>();
    private final TextArea logArea = new TextArea();
    private final Label connectionCount = new Label("Connected Clients: 0");

    public ServerMonitorView() {
        Label title = new Label("CrisisSync - Server Monitor");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");

        // Green: connected. Red: disconnected.
        connections.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setStyle(empty ? "" : "-fx-text-fill: " + (isConnected(item) ? "green;" : "red;"));
            }
        });
        logArea.setEditable(false);
        logArea.setWrapText(true);

        VBox layout = new VBox(15, title, connectionCount,
                new Label("Client Connections"), connections,
                new Label("Server Activity Log"), logArea);
        layout.setPadding(new Insets(20));
        VBox.setVgrow(connections, Priority.ALWAYS);
        VBox.setVgrow(logArea, Priority.ALWAYS);
        root = layout;
    }

    private static boolean isConnected(String client) {
        return client.endsWith(" | CONNECTED");
    }

    public void displayConnections(List<String> clients) {
        connections.getItems().setAll(clients);
        connectionCount.setText("Connected Clients: "
                + clients.stream().filter(ServerMonitorView::isConnected).count());
    }

    public void displayLogs(List<String> logs) {
        logArea.setText(String.join("\n", logs));
        logArea.positionCaret(logArea.getLength());
    }

    public Parent getRoot() {
        return root;
    }
}
