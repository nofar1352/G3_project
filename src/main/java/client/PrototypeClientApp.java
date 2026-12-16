package client;

import client.boundary.PrototypeConnectView;
import client.control.ClientSessionController;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Entry point of G3_Prototype_Client.jar. Contains no server or database code. */
public class PrototypeClientApp extends Application {

    private final ClientSessionController session = new ClientSessionController();

    @Override
    public void start(Stage stage) {
        stage.setTitle("CrisisSync Prototype - Client");
        stage.setScene(new Scene(new PrototypeConnectView(session).getRoot(), 900, 700));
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
