package client.boundary;

import client.control.ClientSessionController;
import client.control.ResourceClientController;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Connection screen: the server's IP and port. Then the equipment screen. */
public class PrototypeConnectView {

    private final ClientSessionController session;
    private final BorderPane root = new BorderPane();
    private final TextField hostField = new TextField();
    private final TextField portField = new TextField("5555");
    private final Button connectButton = new Button("Connect");
    private final Label message = new Label();
    private final VBox connectForm;

    public PrototypeConnectView(ClientSessionController session) {
        this.session = session;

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

        session.setOnConnected(this::showEquipment);
        session.setOnError(this::showConnectForm);
    }

    private void connect() {
        String host = hostField.getText().trim();
        if (host.isEmpty()) {
            message.setText("Enter the server IP address");
            return;
        }
        try {
            int port = Integer.parseInt(portField.getText().trim());
            message.setText("");
            connectButton.setDisable(true);
            session.connect(host, port);
        } catch (NumberFormatException e) {
            message.setText("Invalid port number");
        }
    }

    private void showEquipment() {
        Button disconnectButton = new Button("Disconnect");
        disconnectButton.setOnAction(e -> {
            session.disconnect();
            showConnectForm("Disconnected");
        });
        HBox bar = new HBox(12, new Label("CONNECTED to " + hostField.getText().trim()), disconnectButton);
        bar.setPadding(new Insets(8, 20, 0, 20));
        root.setTop(bar);
        root.setCenter(new LogisticsView(new ResourceClientController(session)).getRoot());
    }

    private void showConnectForm(String reason) {
        root.setTop(null);
        root.setCenter(connectForm);
        connectButton.setDisable(false);
        message.setText(reason);
    }

    public Parent getRoot() {
        return root;
    }
}
