package client.boundary;

import client.control.AdministrationClientController;
import client.control.AuditClientController;
import client.control.ClientSessionController;
import client.control.EventClientController;
import client.control.ReportClientController;
import client.control.ResourceClientController;
import client.control.TaskClientController;
import client.control.TaskPlanningClientController;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.concurrent.CompletableFuture;

public class LoginView {

    private Parent root;

    private final ClientSessionController controller;
    private final Label statusLabel;
    private final Button loginButton;

    public LoginView(ClientSessionController controller) {

        this.controller = controller;

        Label title = new Label("CrisisSync");

        title.setStyle(
                "-fx-font-size: 28px; -fx-font-weight: bold;");

        Label subtitle =
                new Label("Emergency Management System");

        TextField hostField = new TextField("127.0.0.1");
        TextField portField = new TextField("5555");

        TextField usernameField = new TextField();
        usernameField.setPromptText("Enter username");

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Enter password");

        loginButton = new Button("Login");
        loginButton.setMaxWidth(Double.MAX_VALUE);

        statusLabel = new Label();
        statusLabel.setWrapText(true);

        loginButton.setOnAction(event -> {

            try {

                int port = Integer.parseInt(
                        portField.getText().trim());

                login(
                        usernameField.getText().trim(),
                        passwordField.getText(),
                        hostField.getText().trim(),
                        port
                );

            } catch (NumberFormatException e) {

                statusLabel.setStyle("-fx-text-fill: red;");
                statusLabel.setText("Invalid port number");
            }
        });

        controller.setOnLoginSuccess(id -> {

            statusLabel.setStyle("-fx-text-fill: green;");

            statusLabel.setText(
                    "Login successful. User ID: " + id);

            loginButton.setDisable(false);

            passwordField.clear();

            navigateToRoleView();
        });

        controller.setOnError(message -> {

            statusLabel.setStyle("-fx-text-fill: red;");
            statusLabel.setText(message);

            loginButton.setDisable(false);
        });

        VBox layout = new VBox(10);

        layout.setPadding(new Insets(30));
        layout.setAlignment(Pos.CENTER_LEFT);
        layout.setMaxWidth(400);

        layout.getChildren().addAll(
                title,
                subtitle,
                new Label("Server IP Address"),
                hostField,
                new Label("Port"),
                portField,
                new Label("Username"),
                usernameField,
                new Label("Password"),
                passwordField,
                loginButton,
                statusLabel
        );

        VBox container = new VBox(layout);
        container.setAlignment(Pos.CENTER);

        root = container;
    }

    public void login(String username, String password,
                      String host, int port) {

        if (username == null || username.isBlank()
                || password == null || password.isBlank()
                || host == null || host.isBlank()
                || port < 1 || port > 65535) {

            statusLabel.setStyle("-fx-text-fill: red;");

            statusLabel.setText(
                    "Please enter valid login details");

            return;
        }

        loginButton.setDisable(true);

        statusLabel.setStyle("-fx-text-fill: black;");
        statusLabel.setText("Connecting to server...");

        CompletableFuture.runAsync(() -> {

            controller.connect(host, port);
            controller.login(username, password);

        }).exceptionally(error -> {

            Platform.runLater(() -> {

                Throwable cause = error.getCause() != null
                        ? error.getCause() : error;

                statusLabel.setStyle("-fx-text-fill: red;");
                statusLabel.setText(cause.getMessage());

                loginButton.setDisable(false);
            });

            return null;
        });
    }

    private void navigateToRoleView() {

        String role = controller.getRoleName();

        if (role == null || root.getScene() == null) {

            statusLabel.setStyle("-fx-text-fill: red;");
            statusLabel.setText("Cannot open user screen");

            return;
        }

        Parent nextView;

        switch (role) {

            case "LogisticsOfficer" -> {

                ResourceClientController resourceController =
                        new ResourceClientController(controller);

                LogisticsView view =
                        new LogisticsView(resourceController);

                TabPane tabs = new TabPane(
                        new Tab("Equipment", view.getRoot()),
                        new Tab("Crew", scrollable(new CrewAvailabilityView(
                                new ResourceClientController(controller)).getRoot())));
                tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
                nextView = tabs;
            }

            case "Dispatcher" -> {

                EventClientController eventController =
                        new EventClientController(controller);

                nextView = dispatcherScreen(eventController);
            }

            case "FieldCrewMember" -> {

                ResourceClientController resourceController =
                        new ResourceClientController(controller);

                FieldCrewView view =
                        new FieldCrewView(resourceController);

                MyEventsView myEvents = new MyEventsView(new EventClientController(controller));
                myEvents.setOnSelect(selection -> {
                    if (selection.resourceId() != null) {
                        view.selectResource(selection.resourceId());
                    }
                });

                nextView = scrollable(new VBox(8, myEvents.getRoot(), view.getRoot()));
            }

            case "FieldCommander" -> {

                TaskClientController taskController =
                        new TaskClientController(controller.getClient());

                FieldCommanderView view =
                        new FieldCommanderView(taskController);

                FailureReportView failures = new FailureReportView(
                        new ResourceClientController(controller));
                MyEventsView myEvents = new MyEventsView(new EventClientController(controller));
                myEvents.setOnSelect(selection -> {
                    view.selectTask(selection.taskId());
                    if (selection.resourceId() != null) {
                        failures.selectResource(selection.resourceId());
                    }
                });

                nextView = scrollable(new VBox(8, myEvents.getRoot(), view.getRoot(), failures.getRoot()));
            }

            case "Administrator" -> nextView = new AdministratorView(
                    new ReportClientController(controller.getClient()),
                    new AdministrationClientController(controller.getClient()),
                    new AuditClientController(controller.getClient())).getRoot();

            default -> {

                statusLabel.setStyle("-fx-text-fill: red;");
                statusLabel.setText("Unsupported user role");

                return;
            }
        }

        root.getScene().setRoot(nextView);
    }

    // Dispatcher: events with all their task actions, and task planning.
    private Parent dispatcherScreen(EventClientController eventController) {

        DispatcherView taskView = new DispatcherView();

        taskView.getController().connect(controller.getClient());

        new TaskClientController(controller.getClient())
                .connectDispatcher(taskView);

        Tab events = new Tab("Events", scrollable(
                new EventStatusView(eventController, taskView).getRoot()));

        Tab planning = new Tab("Task Planning", scrollable(
                new TaskPlanningView(new TaskPlanningClientController(
                        controller.getClient())).getRoot()));
        TabPane tabs = new TabPane(events, planning);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        return new VBox(taskView.getFailureAlert(), tabs);
    }

    // Long screens stay usable in a small window.
    private static Parent scrollable(Parent content) {

        VBox padded = new VBox(content);
        padded.setPadding(new Insets(20));

        ScrollPane scroll = new ScrollPane(padded);
        scroll.setFitToWidth(true);
        return scroll;
    }

    public Parent getRoot() {

        return root;
    }
}