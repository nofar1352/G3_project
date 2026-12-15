package server.boundary;

import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import server.control.DatabaseAccessController;

/** Asks for the MySQL password when the server cannot connect with the configured one. */
public final class DatabasePasswordDialog {

    private DatabasePasswordDialog() {
    }

    // False if the user gave up: the server must not start.
    public static boolean ensureConnected(DatabaseAccessController controller) {
        String error = controller.check();
        while (error != null) {
            PasswordField password = new PasswordField();
            password.setPromptText("MySQL password");
            Label reason = new Label(error);
            reason.setWrapText(true);

            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("CrisisSync - Server");
            dialog.setHeaderText("Connect to MySQL");
            dialog.getDialogPane().setContent(new VBox(10, reason, password));
            dialog.getDialogPane().setPrefWidth(430);
            dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            Platform.runLater(password::requestFocus);

            if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                return false;
            }
            controller.usePassword(password.getText());
            error = controller.check();
        }
        return true;
    }
}
