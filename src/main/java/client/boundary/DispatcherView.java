package client.boundary;
import client.control.ReservationClientController;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.util.List;
public class DispatcherView {
    private final Parent root;
    private final Label result = new Label();
    private final ReservationClientController controller;
    public DispatcherView() {
        controller = new ReservationClientController(this);
        TextField task = new TextField(); task.setPromptText("Task ID");
        TextField resources = new TextField(); resources.setPromptText("Resource IDs (comma separated)");
        Button reserveButton = new Button("Reserve");
        reserveButton.setOnAction(e -> {
            try { reserve(Integer.parseInt(task.getText().trim()), java.util.Arrays.stream(resources.getText().split(",")).map(String::trim).map(Integer::valueOf).toList()); }
            catch (RuntimeException ex) { showError(ex.getMessage()); }
        });
        root = new VBox(8, task, resources, reserveButton, result);
    }
    public ReservationClientController getController() { return controller; }
    public Parent getRoot() { return root; }
    private void display(String message) { if (Platform.isFxApplicationThread()) result.setText(message); else Platform.runLater(() -> result.setText(message)); }
    public void showResult(boolean success) { display(success ? "Reservation successful" : "Reservation failed"); }
    public void showError(String message) { display(message); }
    public void reserve(int taskId, List<Integer> resourceIds) { controller.reserve(taskId, resourceIds); }
    public void showConflict(String message) { display(message); }
    public void confirmCancellation(int count) { showCancellationCount(count); }
    public void cancelTask(int taskId) { throw new UnsupportedOperationException("TODO: TaskClientController integration"); }
    public void confirmCancel(int taskId, boolean confirmed) { if (confirmed) throw new UnsupportedOperationException("TODO: TaskClientController integration"); }
    public void showCancellationCount(int count) { display("Affected tasks: " + count); }
}
