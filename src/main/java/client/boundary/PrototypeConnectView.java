package client.boundary;

import client.control.ClientSessionController;
import client.control.ResourceClientController;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/** Prototype client: enter the server's IP and port, then work with the equipment table. */
public class PrototypeConnectView {

    private final ClientSessionController session;
    private final BorderPane root = new BorderPane();
    private final TextField hostField = new TextField();
    private final TextField portField = new TextField("5555");
    private final Button connectButton = new Button("Connect");
    private final Label message = new Label();
    private final VBox connectForm;

    public PrototypeConnectView(ClientSessionController session) {
        this.session = Objects.requireNonNull(session);
        Label title = new Label("CrisisSync Prototype");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");
        hostField.setPromptText("Server IP address, e.g. 192.168.1.10");
        connectButton.setDefaultButton(true);
        connectButton.setOnAction(e -> connect());
        message.setWrapText(true);
        message.setStyle("-fx-text-fill: red;");
        connectForm = new VBox(10, title,
                new Label("Server IP"), hostField,
                new Label("Port"), portField, connectButton, message);
        connectForm.setPadding(new Insets(30));
        connectForm.setMaxWidth(420);
        root.setCenter(connectForm);

        // Server stopped or network lost: back to the connection form.
        session.setOnError(this::showConnectForm);
    }

    public Parent getRoot() {
        return root;
    }

    private void connect() {
        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            message.setText("Invalid port number");
            return;
        }
        connectButton.setDisable(true);
        message.setText("");
        CompletableFuture.runAsync(() -> session.connect(host, port))
                .whenComplete((ignored, error) -> Platform.runLater(() -> {
                    connectButton.setDisable(false);
                    if (error == null) {
                        showEquipment(host, port);
                    } else {
                        message.setText(error.getCause() == null
                                ? error.getMessage() : error.getCause().getMessage());
                    }
                }));
    }

    private void showEquipment(String host, int port) {
        LogisticsView equipment = new LogisticsView(new ResourceClientController(session));
        Button disconnectButton = new Button("Disconnect");
        disconnectButton.setOnAction(e -> {
            session.disconnect();
            showConnectForm("Disconnected");
        });
        HBox bar = new HBox(12, new Label("CONNECTED to " + host + ":" + port), disconnectButton);
        bar.setPadding(new Insets(8, 20, 0, 20));
        root.setTop(bar);
        root.setCenter(equipment.getRoot());
    }

    private void showConnectForm(String reason) {
        root.setTop(null);
        root.setCenter(connectForm);
        message.setText(reason);
    }
}
