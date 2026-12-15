package framework;

import client.ClientApp;
import javafx.application.Application;
import server.ServerApp;

/**
 * Development launcher only: the argument "server" (default) or "client" chooses
 * the application. All the code is in server.ServerApp and client.ClientApp.
 */
public class JavaFxRuntime {

    public static void main(String[] args) {
        String mode = args.length == 0 ? "server" : args[0].toLowerCase();
        switch (mode) {
            case "server" -> Application.launch(ServerApp.class, args);
            case "client" -> Application.launch(ClientApp.class, args);
            default -> throw new IllegalArgumentException("Unknown runtime mode: " + mode);
        }
    }
}
