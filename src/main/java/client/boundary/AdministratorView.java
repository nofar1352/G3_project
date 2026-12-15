package client.boundary;

import client.control.*;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.DateTimeException;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/** System Administrator screen: reports, accounts, initial data, event history and audit log. */
public class AdministratorView implements AuditClientController.AuditDisplay {

    private static final String ANY = "Any";

    private final Parent root;
    private final ReportClientController reports;
    private final AdministrationClientController administration;
    private final AuditClientController audit;
    private final Label message = new Label();
    private final ListView<String> auditEntries = new ListView<>();

    public AdministratorView(ReportClientController reports,
                             AdministrationClientController administration,
                             AuditClientController audit) {
        this.reports = reports;
        this.administration = administration;
        this.audit = audit;
        administration.setOnError(this::showError);
        audit.setDisplay(this);

        TabPane tabs = new TabPane(
                new Tab("Reports", reportsTab()),
                new Tab("Accounts", accountsTab()),
                new Tab("Event History", historyTab()),
                new Tab("Audit Log", auditTab()));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        message.setWrapText(true);
        message.setPadding(new Insets(6, 12, 6, 12));
        root = new VBox(tabs, message);
    }

    public Parent getRoot() {
        return root;
    }

    // ------------------------------------------------------------------
    // Reports
    // ------------------------------------------------------------------

    private Node reportsTab() {
        TextField month = new TextField(YearMonth.now().minusMonths(1).toString());
        ComboBox<String> report = new ComboBox<>();
        report.setPromptText("Select a report");
        reports.loadReportNames(names -> {
            report.getItems().setAll(names);
            report.getSelectionModel().selectFirst();
        }, this::showError);

        NumberAxis values = new NumberAxis();
        BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), values);
        chart.setAnimated(false);
        chart.setPrefHeight(430);

        TableView<ReportRow> table = new TableView<>();
        table.setPrefHeight(260);
        table.setPlaceholder(new Label("No data for this month"));
        addColumn(table, "Group", ReportRow::group);
        addColumn(table, "Type", ReportRow::label);
        addColumn(table, "Value", row -> String.format("%.2f", row.value()));

        Button view = new Button("View Report");
        view.setOnAction(e -> {
            if (report.getValue() == null) {
                showError("Select a report");
                return;
            }
            withMonth(month, value -> reports.viewReport(report.getValue(), value, result -> {
                table.getItems().setAll(result.rows());
                values.setLabel(result.unit());
                chart.setTitle(result.name() + " - " + value);
                showChart(chart, result.rows());
                showSuccess(result.name() + " report for " + value);
            }, this::showError));
        });
        return page(new Label("Month (YYYY-MM)"), month, new HBox(8, report, view), chart, table);
    }

    private static void showChart(BarChart<String, Number> chart, List<ReportRow> rows) {
        Map<String, XYChart.Series<String, Number>> series = new LinkedHashMap<>();
        for (ReportRow row : rows) {
            series.computeIfAbsent(row.group(), group -> {
                XYChart.Series<String, Number> created = new XYChart.Series<>();
                created.setName(group);
                return created;
            }).getData().add(new XYChart.Data<>(row.label(), row.value()));
        }
        chart.getData().setAll(series.values());
    }

    private void withMonth(TextField field, Consumer<YearMonth> action) {
        try {
            action.accept(YearMonth.parse(field.getText().trim()));
        } catch (DateTimeException e) {
            showError("Enter the month as YYYY-MM");
        }
    }

    // ------------------------------------------------------------------
    // Accounts and initial data
    // ------------------------------------------------------------------

    private Node accountsTab() {
        TableView<AccountRow> table = new TableView<>();
        table.setPrefHeight(230);
        addColumn(table, "ID", row -> String.valueOf(row.id()));
        addColumn(table, "Username", AccountRow::username);
        addColumn(table, "Role", AccountRow::role);
        addColumn(table, "Crew member", row -> row.crewMemberId() == null ? "-" : row.crewMemberId().toString());
        Runnable reload = () -> administration.loadAccounts(table.getItems()::setAll);

        TextField username = new TextField();
        username.setPromptText("Username");
        PasswordField password = new PasswordField();
        password.setPromptText("Password (leave empty to keep the current one)");
        ComboBox<String> role = new ComboBox<>();
        role.getItems().setAll(administration.getRoles());
        role.setPromptText("Role");
        TextField crewMember = new TextField();
        crewMember.setPromptText("Crew member ID (Field Commander and crew only)");

        table.getSelectionModel().selectedItemProperty().addListener((o, old, row) -> {
            username.setText(row == null ? "" : row.username());
            role.setValue(row == null ? null : row.role());
            crewMember.setText(row == null || row.crewMemberId() == null ? "" : row.crewMemberId().toString());
            password.clear();
        });

        Button newButton = new Button("New Account");
        newButton.setOnAction(e -> {
            table.getSelectionModel().clearSelection();
            username.clear();
            password.clear();
            role.setValue(null);
            crewMember.clear();
        });
        Button saveButton = new Button("Save Account");
        saveButton.setOnAction(e -> {
            AccountRow selected = table.getSelectionModel().getSelectedItem();
            try {
                administration.saveAccount(selected == null ? null : selected.id(),
                        username.getText(), password.getText(), role.getValue(),
                        crewMember.getText().isBlank() ? null : Integer.valueOf(crewMember.getText().trim()),
                        id -> {
                            showSuccess("Account " + id + " saved");
                            reload.run();
                        });
            } catch (NumberFormatException ex) {
                showError("Crew member ID must be a number");
            }
        });
        Button loadButton = new Button("Load Initial Data (JSON)...");
        loadButton.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON files", "*.json"));
            File file = chooser.showOpenDialog(root.getScene().getWindow());
            if (file != null) {
                administration.loadInitialData(file.toPath(), () -> {
                    showSuccess("Initial data loaded");
                    reload.run();
                });
            }
        });
        reload.run();
        return page(table, new Label("Select an account to edit it, or add a new one"),
                username, password, role, crewMember, new HBox(8, newButton, saveButton),
                new Separator(), new Label("Users, equipment and crew members"), loadButton);
    }

    // ------------------------------------------------------------------
    // Event history and audit log (read only)
    // ------------------------------------------------------------------

    private Node historyTab() {
        DatePicker from = new DatePicker();
        from.setPromptText("Opened from");
        DatePicker to = new DatePicker();
        to.setPromptText("Opened until");
        ComboBox<String> type = filter("Type", administration.getEventTypes());
        ComboBox<String> status = filter("Status", administration.getEventStatuses());

        TableView<EventRow> table = new TableView<>();
        table.setPrefHeight(220);
        addColumn(table, "ID", row -> String.valueOf(row.id()));
        addColumn(table, "Name", EventRow::name);
        addColumn(table, "Type", EventRow::type);
        addColumn(table, "Location", EventRow::location);
        addColumn(table, "Opened", EventRow::opened);
        addColumn(table, "Ended", EventRow::ended);
        addColumn(table, "Status", EventRow::status);
        TextArea details = new TextArea();
        details.setEditable(false);
        details.setPrefRowCount(16);
        table.getSelectionModel().selectedItemProperty().addListener((o, old, row) -> {
            if (row == null) {
                details.clear();
            } else {
                administration.loadHistory(row.id(), details::setText);
            }
        });

        Runnable search = () -> administration.findEvents(from.getValue(), to.getValue(),
                chosen(type), chosen(status), rows -> {
                    table.getItems().setAll(rows);
                    showSuccess(rows.size() + " event(s) found");
                });
        Button searchButton = new Button("Search");
        searchButton.setOnAction(e -> search.run());
        administration.findEvents(null, null, null, null, table.getItems()::setAll);
        return page(new HBox(8, from, to), new HBox(8, type, status, searchButton),
                table, new Label("Tasks, resources, settlement and timeline"), details);
    }

    private Node auditTab() {
        Button refresh = new Button("Show Latest Actions");
        refresh.setOnAction(e -> audit.loadAuditLog());
        auditEntries.setPrefHeight(450);
        return page(refresh, auditEntries);
    }

    @Override
    public void showAuditEntries(List<String> entries) {
        Platform.runLater(() -> auditEntries.getItems().setAll(entries));
    }

    @Override
    public void showAuditError(String error) {
        Platform.runLater(() -> showError(error));
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static ComboBox<String> filter(String name, List<String> values) {
        ComboBox<String> box = new ComboBox<>();
        box.setPromptText(name);
        box.getItems().add(ANY);
        box.getItems().addAll(values);
        return box;
    }

    private static String chosen(ComboBox<String> box) {
        return ANY.equals(box.getValue()) ? null : box.getValue();
    }

    private static <T> void addColumn(TableView<T> table, String title, Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        table.getColumns().add(column);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
    }

    private static Node page(Node... content) {
        VBox box = new VBox(10, content);
        box.setPadding(new Insets(16));
        ScrollPane scroll = new ScrollPane(box);
        scroll.setFitToWidth(true);
        return scroll;
    }

    private void showSuccess(String text) {
        message.setStyle("-fx-text-fill: green;");
        message.setText(text);
    }

    private void showError(String text) {
        message.setStyle("-fx-text-fill: red;");
        message.setText(text);
    }
}
