package server;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import server.boundary.DatabasePasswordDialog;
import server.boundary.ServerMonitorView;
import server.control.DatabaseAccessController;
import server.control.ServerMonitorController;
import server.dao.DatabaseConfig;

/** Entry point of G3_Prototype_Server.jar. Optional argument: the port. */
public class PrototypeServerApp extends Application {

    private static final int DEFAULT_PORT = 5555;

    private PrototypeServer server;

    @Override
    public void start(Stage stage) {
        if (!DatabasePasswordDialog.ensureConnected(
                new DatabaseAccessController(DatabaseConfig.getPrototypeUrl()))) {
            Platform.exit();
            return;
        }
        ServerMonitorView view = new ServerMonitorView();
        ServerMonitorController controller = new ServerMonitorController();
        controller.setOnUpdate(() -> Platform.runLater(() -> {
            view.displayConnections(controller.getClients());
            view.displayLogs(controller.getLogs());
        }));
        stage.setTitle("CrisisSync Prototype - Server");
        stage.setScene(new Scene(view.getRoot(), 800, 600));
        stage.show();

        int port = getParameters().getRaw().isEmpty()
                ? DEFAULT_PORT : Integer.parseInt(getParameters().getRaw().getFirst());
        server = new PrototypeServer(port, controller);
        try {
            server.listen();
        } catch (Exception e) {
            controller.log("Server startup failed: " + e.getMessage());
        }
    }

    @Override
    public void stop() throws Exception {
        if (server != null) {
            server.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
