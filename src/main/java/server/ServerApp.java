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

/** Starts the CrisisSync server with its monitor window. Optional argument: --port=5556 */
public class ServerApp extends Application {

    private CrisisServer server;

    @Override
    public void start(Stage stage) {
        if (!DatabasePasswordDialog.ensureConnected(
                new DatabaseAccessController(DatabaseConfig.getUrl()))) {
            Platform.exit();
            return;
        }
        ServerMonitorView view = new ServerMonitorView();
        ServerMonitorController controller = new ServerMonitorController();
        controller.setOnUpdate(() -> Platform.runLater(() -> {
            view.displayConnections(controller.getClients());
            view.displayLogs(controller.getLogs());
        }));
        view.setOnRejectSettlement(controller::simulateSettlementRejection);
        stage.setTitle("CrisisSync - Server");
        stage.setScene(new Scene(view.getRoot(), 800, 600));
        stage.show();

        int port = Integer.parseInt(getParameters().getNamed()
                .getOrDefault("port", String.valueOf(CrisisServer.DEFAULT_PORT)));
        server = new CrisisServer(port);
        server.setServerEvents(controller);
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
