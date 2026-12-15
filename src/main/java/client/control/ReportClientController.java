package client.control;

import client.CrisisClient;
import javafx.application.Platform;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Management reports for the Administrator screen. Results arrive on the JavaFX thread. */
public class ReportClientController {

    /** unit: what the value of each row means. */
    public record Report(String name, String unit, List<ReportRow> rows) {
    }

    private final CrisisClient client;

    public ReportClientController(CrisisClient client) {
        this.client = Objects.requireNonNull(client);
    }

    // The server decides which reports exist, so a new report needs no change here.
    public void loadReportNames(Consumer<List<String>> onResult, Consumer<String> onError) {
        deliver(client.getReportNames(), onResult, onError);
    }

    public void viewReport(String name, YearMonth month, Consumer<Report> onResult, Consumer<String> onError) {
        deliver(client.getReport(name, month).thenApply(report -> new Report(report.name(), report.unit(),
                report.rows().stream().map(r -> new ReportRow(r.group(), r.label(), r.value())).toList())),
                onResult, onError);
    }

    private static <T> void deliver(CompletableFuture<T> request, Consumer<T> onResult, Consumer<String> onError) {
        request.whenComplete((result, error) -> Platform.runLater(() -> {
            if (error != null) {
                onError.accept(ClientErrors.messageOf(error));
            } else {
                onResult.accept(result);
            }
        }));
    }
}
