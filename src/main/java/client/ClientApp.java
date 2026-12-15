package client;

import client.boundary.LoginView;
import client.control.ClientSessionController;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Starts the CrisisSync client with the login screen. */
public class ClientApp extends Application {

    private final ClientSessionController session = new ClientSessionController();

    @Override
    public void start(Stage stage) {
        stage.setTitle("CrisisSync - Client");
        stage.setMinWidth(600);
        stage.setMinHeight(500);
        stage.setScene(new Scene(new LoginView(session).getRoot(), 800, 650));
        stage.show();
    }

    @Override
    public void stop() {
        session.disconnect();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
