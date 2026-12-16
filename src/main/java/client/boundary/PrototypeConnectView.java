package client.boundary;

import client.control.ClientSessionController;
import client.control.ResourceClientController;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Login screen: the server's IP and port, username and password. Then the equipment screen. */
public class PrototypeConnectView {

    private final ClientSessionController session;
    private final BorderPane root = new BorderPane();
    private final TextField hostField = new TextField();
    private final TextField portField = new TextField("5555");
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final Button loginButton = new Button("Login");
    private final Label message = new Label();
    private final VBox loginForm;

    public PrototypeConnectView(ClientSessionController session) {
        this.session = session;

        Label title = new Label("CrisisSync Prototype");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");
        hostField.setPromptText("Server IP address, e.g. 192.168.1.10");
        usernameField.setPromptText("Enter username");
        passwordField.setPromptText("Enter password");
        loginButton.setDefaultButton(true);
        loginButton.setOnAction(e -> login());
        message.setWrapText(true);
        message.setStyle("-fx-text-fill: red;");

        loginForm = new VBox(10, title,
                new Label("Server IP"), hostField,
                new Label("Port"), portField,
                new Label("Username"), usernameField,
                new Label("Password"), passwordField, loginButton, message);
        loginForm.setPadding(new Insets(30));
        loginForm.setMaxWidth(420);
        root.setCenter(loginForm);

        session.setOnLoginSuccess(this::showEquipment);
        session.setOnError(this::showLoginForm);
    }

    private void login() {
        String host = hostField.getText().trim();
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        if (host.isEmpty() || username.isEmpty() || password.isEmpty()) {
            message.setText("Fill in all the fields");
            return;
        }
        try {
            int port = Integer.parseInt(portField.getText().trim());
            message.setText("");
            loginButton.setDisable(true);
            session.login(host, port, username, password);
        } catch (NumberFormatException e) {
            message.setText("Invalid port number");
        }
    }

    private void showEquipment() {
        Button disconnectButton = new Button("Disconnect");
        disconnectButton.setOnAction(e -> {
            session.disconnect();
            showLoginForm("Disconnected");
        });
        HBox bar = new HBox(12, new Label("CONNECTED as " + usernameField.getText().trim()), disconnectButton);
        bar.setPadding(new Insets(8, 20, 0, 20));
        root.setTop(bar);
        root.setCenter(new LogisticsView(new ResourceClientController(session)).getRoot());
    }

    private void showLoginForm(String reason) {
        root.setTop(null);
        root.setCenter(loginForm);
        passwordField.clear();
        loginButton.setDisable(false);
        message.setText(reason);
    }

    public Parent getRoot() {
        return root;
    }
}
