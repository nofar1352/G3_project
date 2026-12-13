package framework;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import client.boundary.LoginView;
import client.control.ClientSessionController;

import server.CrisisServer;
import server.boundary.ServerMonitorView;
import server.control.ServerMonitorController;

public class JavaFxRuntime extends Application {

    private Stage primaryStage;
    private CrisisServer server;
    private ClientSessionController sessionController;

    @Override
    public void start(Stage stage) {

        this.primaryStage = stage;

        initialize();

        String mode = getParameters().getRaw().isEmpty()
                ? "server"
                : getParameters().getRaw().getFirst();

        switch (mode.toLowerCase()) {

            case "server" -> loadView("ServerMonitorView");

            case "client" -> loadView("LoginView");

            default -> throw new IllegalArgumentException(
                    "Unknown runtime mode: " + mode);
        }

        showScene();
    }

    public void initialize() {

        primaryStage.setTitle("CrisisSync");
        primaryStage.setMinWidth(600);
        primaryStage.setMinHeight(500);
    }

    public void loadView(String path) {

        if ("ServerMonitorView".equals(path)) {

            ServerMonitorView view =
                    new ServerMonitorView();

            ServerMonitorController controller =
                    new ServerMonitorController();

            controller.setOnUpdate(() ->
                    Platform.runLater(() -> {

                        view.displayConnections(
                                controller.getClients());

                        view.displayLogs(
                                controller.getLogs());
                    })
            );

            primaryStage.setTitle("CrisisSync - Server");

            primaryStage.setScene(
                    new Scene(view.getRoot(), 800, 600));

            server = new CrisisServer(
                    CrisisServer.DEFAULT_PORT);

            server.setServerEvents(controller);

            try {

                server.listen();

            } catch (Exception e) {

                controller.log("Server startup failed: "
                        + e.getMessage());
            }

        } else if ("LoginView".equals(path)) {

            sessionController =
                    new ClientSessionController();

            LoginView view =
                    new LoginView(sessionController);

            primaryStage.setTitle("CrisisSync - Client");

            primaryStage.setScene(
                    new Scene(view.getRoot(), 800, 650));

        } else {

            throw new IllegalArgumentException(
                    "Unknown view: " + path);
        }
    }

    public void showScene() {

        primaryStage.show();
    }

    @Override
    public void stop() throws Exception {

        if (sessionController != null) {
            sessionController.disconnect();
        }

        if (server != null) {
            server.close();
        }
    }

    public static void main(String[] args) {

        launch(args);
    }
}