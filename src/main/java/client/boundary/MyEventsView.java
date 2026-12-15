package client.boundary;

import client.control.EventClientController;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Field Commander and crew: live status of the events they are assigned to. */
public class MyEventsView {

    private final Parent root;
    private final ComboBox<Integer> events = new ComboBox<>();
    private final TaskTree tasks = new TaskTree();

    public MyEventsView(EventClientController controller) {
        Objects.requireNonNull(controller);
        TextArea status = new TextArea("Select an event to see its tasks, then click a task or a resource");
        status.setEditable(false);
        status.setPrefRowCount(12);
        events.setPromptText("My events");
        events.setOnAction(e -> {
            if (events.getValue() != null) {
                controller.requestStatus(events.getValue());
            }
        });
        controller.setOnUpdate(update -> {
            status.setText(update);
            tasks.show(update);
        });
        controller.setOnError(status::setText);

        root = new VBox(8, new Label("My events"), events, tasks.getRoot(), status, new Separator());

        controller.subscribeToUpdates();
        controller.subscribeToMyEvents(this::showEvents);
    }

    // Called with the clicked task or resource line.
    public void setOnSelect(Consumer<TaskTree.Selection> onSelect) {
        tasks.setOnSelect(selection -> {
            if (selection != null) {
                onSelect.accept(selection);
            }
        });
    }

    public Parent getRoot() {
        return root;
    }

    // Changed only when needed, so the selection is not lost on every push.
    private void showEvents(List<Integer> eventIds) {
        if (!events.getItems().equals(eventIds)) {
            Integer selected = events.getValue();
            events.getItems().setAll(eventIds);
            events.setValue(eventIds.contains(selected) ? selected : null);
        }
    }
}
