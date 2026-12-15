package client.boundary;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Task tree of one event. Every task has a colored badge with its status,
 * and an Active task that passed its estimated duration is marked as OVERDUE.
 */
public class TaskTree {

    private static final Map<String, String> COLORS = Map.of(
            "Blocked", "#6b7280",
            "Ready", "#1d4ed8",
            "Active", "#b45309",
            "Completed", "#15803d",
            "Cancelled", "#111827");
    private static final String OVERDUE_COLOR = "#b91c1c";

    /** What the user clicked: the task, and the resource if a resource line was clicked. */
    public record Selection(int taskId, String title, String status,
                            Integer failedEquipment, Integer resourceId) {
    }

    // One line of the tree. Only a task line has a status.
    private static final class Row {
        final String text;
        Row task;
        int taskId;
        Integer failedEquipment;
        Integer resourceId;
        String status;
        long estimatedMinutes = Long.MAX_VALUE;
        long elapsedMinutes;
        boolean exceeded;

        Row(String text) {
            this.text = text;
        }
    }

    private final TreeView<Row> tree = new TreeView<>();
    private final Map<Integer, TreeItem<Row>> tasks = new LinkedHashMap<>();
    private final Map<Integer, Set<Integer>> predecessors = new HashMap<>();
    private Consumer<Selection> onSelect = selection -> { };
    private boolean refreshing;
    private long receivedAt = System.nanoTime();

    public TaskTree() {
        tree.setPrefHeight(280);
        tree.setCellFactory(view -> new TaskCell());
        tree.getSelectionModel().selectedItemProperty().addListener((o, old, item) -> notifySelection());
        show("");

        // Elapsed time advances on the local clock: the server is not asked again.
        Timeline clock = new Timeline(new KeyFrame(Duration.seconds(20), e -> tree.refresh()));
        clock.setCycleCount(Animation.INDEFINITE);
        tree.sceneProperty().addListener((property, before, scene) -> {
            if (scene == null) {
                clock.stop();
            } else {
                clock.play();
            }
        });
    }

    public Parent getRoot() {
        return tree;
    }

    // Called with null when no task is selected, and again when the selected task changes.
    public void setOnSelect(Consumer<Selection> onSelect) {
        this.onSelect = Objects.requireNonNull(onSelect);
    }

    public List<Selection> getTasks() {
        return tasks.values().stream().map(item -> selection(item.getValue())).toList();
    }

    public Set<Integer> getPredecessors(int taskId) {
        return predecessors.getOrDefault(taskId, Set.of());
    }

    private static Selection selection(Row row) {
        Row task = row.task;
        return task == null ? null
                : new Selection(task.taskId, task.text, task.status, task.failedEquipment, row.resourceId);
    }

    private void notifySelection() {
        if (!refreshing) {
            TreeItem<Row> item = tree.getSelectionModel().getSelectedItem();
            onSelect.accept(item == null ? null : selection(item.getValue()));
        }
    }

    // statusText: the event status, as sent by the server. The selected task stays selected.
    public void show(String statusText) {
        receivedAt = System.nanoTime();
        TreeItem<Row> before = tree.getSelectionModel().getSelectedItem();
        Row selected = before == null ? null : before.getValue().task;
        TreeItem<Row> root = item("Tasks", null);
        tasks.clear();
        predecessors.clear();
        TreeItem<Row> current = null;

        for (String rawLine : statusText.split("\\R")) {
            String line = rawLine.trim();

            if (line.equals("Task dependencies:")) {
                current = null;
            } else if (line.matches("Task \\d+ -> Task \\d+")) {
                String[] ids = line.replace("Task ", "").split(" -> ");
                TreeItem<Row> predecessor = tasks.get(Integer.valueOf(ids[0]));
                TreeItem<Row> successor = tasks.get(Integer.valueOf(ids[1]));
                if (predecessor != null && successor != null) {
                    predecessor.getChildren().add(
                            item("Successor: " + successor.getValue().text, successor.getValue()));
                    predecessors.computeIfAbsent(Integer.valueOf(ids[1]), key -> new HashSet<>())
                            .add(Integer.valueOf(ids[0]));
                }
            } else if (line.matches("Task \\d+:.*")) {
                current = item(line, null);
                Row task = current.getValue();
                task.task = task;
                task.taskId = Integer.parseInt(line.substring(5, line.indexOf(':')));
                tasks.put(task.taskId, current);
            } else if (current != null && !line.isEmpty()) {
                addDetail(current, line);
            }
        }
        root.getChildren().setAll(tasks.values());
        refreshing = true;
        tree.setRoot(root);
        if (selected != null && tasks.containsKey(selected.taskId)) {
            tree.getSelectionModel().select(tasks.get(selected.taskId));
        } else {
            tree.getSelectionModel().clearSelection();
        }
        refreshing = false;
        notifySelection();
    }

    private static void addDetail(TreeItem<Row> task, String line) {
        Row row = task.getValue();
        if (line.startsWith("Status: ")) {
            row.status = line.substring(8);
        } else if (line.matches("Estimated: \\d+ min")) {
            row.estimatedMinutes = minutes(line);
        } else if (line.matches("Elapsed: \\d+ min")) {
            row.elapsedMinutes = minutes(line);
        } else if (line.startsWith("Time exceeded:")) {
            row.exceeded = true;
        } else {
            TreeItem<Row> detail = item(line, row);
            if (line.matches("Resource: \\d+ .*")) {
                detail.getValue().resourceId = Integer.valueOf(line.split(" ")[1]);
            } else if (line.startsWith("Replacement needed: equipment ")) {
                row.failedEquipment = Integer.valueOf(line.substring(30).split(",")[0].trim());
            }
            task.getChildren().add(detail);
        }
    }

    private static long minutes(String line) {
        return Long.parseLong(line.replaceAll("\\D", ""));
    }

    // task: the task this line belongs to.
    private static TreeItem<Row> item(String text, Row task) {
        TreeItem<Row> item = new TreeItem<>(new Row(text));
        item.getValue().task = task;
        item.setExpanded(true);
        return item;
    }

    private final class TaskCell extends TreeCell<Row> {

        @Override
        protected void updateItem(Row row, boolean empty) {
            super.updateItem(row, empty);
            setText(null);
            setGraphic(null);
            if (empty || row == null) {
                return;
            }
            if (row.status == null) {
                setText(row.text);
                return;
            }

            boolean active = row.status.equals("Active");
            long elapsed = row.elapsedMinutes
                    + (active ? (System.nanoTime() - receivedAt) / 60_000_000_000L : 0);
            // Both parts of the elapsed time are rounded down, so reaching the estimate is enough.
            boolean overdue = row.exceeded || active && elapsed >= row.estimatedMinutes;

            Label name = new Label(row.text);
            name.setStyle("-fx-font-weight: bold;" + (overdue ? " -fx-text-fill: " + OVERDUE_COLOR + ";" : ""));
            HBox line = new HBox(8, badge(row.status, COLORS.getOrDefault(row.status, "#6b7280")), name,
                    new Label(time(row, elapsed)));
            if (overdue) {
                line.getChildren().add(1, badge("OVERDUE", OVERDUE_COLOR));
            }
            setGraphic(line);
        }

        private String time(Row row, long elapsed) {
            String estimated = row.estimatedMinutes == Long.MAX_VALUE ? "" : row.estimatedMinutes + " min";
            return row.status.equals("Active") || row.status.equals("Completed")
                    ? elapsed + " of " + estimated
                    : estimated;
        }

        private Label badge(String text, String color) {
            Label badge = new Label(text);
            badge.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 4; -fx-text-fill: white;"
                    + " -fx-font-weight: bold; -fx-padding: 1 6 1 6;");
            return badge;
        }
    }
}
