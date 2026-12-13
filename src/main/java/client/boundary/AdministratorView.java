package client.boundary;
import client.control.ReportClientController;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.time.YearMonth;
public class AdministratorView extends VBox {
    private final ReportClientController controller;
    private final TextField month = new TextField(YearMonth.now().minusMonths(1).toString());
    private final TextArea results = new TextArea();
    private final Button generate = new Button("Generate report"), view = new Button("View report");
    public AdministratorView(ReportClientController controller) {
        this.controller = controller; setSpacing(10); results.setEditable(false);
        getChildren().addAll(new Label("Monthly SLA report (YYYY-MM)"),month,generate,view,results);
        Button utilization = new Button("View resource utilization"), accounts = new Button("View accounts");
        getChildren().addAll(utilization, accounts);
        utilization.setOnAction(e -> controller.viewUtilization().whenComplete((r,error) -> Platform.runLater(() -> {
            results.setText(error != null ? error.getMessage() : String.format("Reserved: %d / %d%nUtilization: %.2f%%",r.reservedResources(),r.totalResources(),r.utilizationPercent()));
        })));
        accounts.setOnAction(e -> controller.listAccounts().whenComplete((r,error) -> Platform.runLater(() -> {
            results.clear(); if (error != null) results.setText(error.getMessage());
            else r.forEach(a -> results.appendText(a.id()+" | "+a.username()+" | "+a.role()+"\n"));
        })));
        generate.setOnAction(e -> load(true)); view.setOnAction(e -> load(false));
    }
    private void load(boolean create) {
        YearMonth selected;
        try { selected=YearMonth.parse(month.getText().trim()); } catch (Exception e) { results.setText("Enter YYYY-MM"); return; }
        generate.setDisable(true); view.setDisable(true); results.clear();
        (create ? controller.generateReport(selected) : controller.viewReport(selected)).whenComplete((report,error) -> Platform.runLater(() -> {
            generate.setDisable(false); view.setDisable(false);
            if (error != null) { results.setText(error.getCause()==null ? error.getMessage() : error.getCause().getMessage()); return; }
            results.setText("Month: "+report.month()+"\n");
            if (report.averageDurations().isEmpty()) results.appendText("No completed events");
            report.averageDurations().forEach((type,hours) -> results.appendText(String.format("%s: %.2f hours%n",type,hours)));
        }));
    }
}
