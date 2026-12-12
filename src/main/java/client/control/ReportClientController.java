package client.control;
import client.CrisisClient;
import common.entity.MonthlySlaReport;
import java.time.YearMonth;
import java.util.concurrent.CompletableFuture;
public class ReportClientController {
    private final CrisisClient client;
    public ReportClientController(CrisisClient client) { this.client = client; }
    public CompletableFuture<common.entity.UtilizationReport> viewUtilization() { return client.getUtilizationReport(); }
    public CompletableFuture<java.util.List<common.protocol.Messages.AccountSummary>> listAccounts() { return client.listAccounts(); }
    public CompletableFuture<MonthlySlaReport> generateReport(YearMonth month) { return client.getSlaReport(month,true); }
    public CompletableFuture<MonthlySlaReport> viewReport(YearMonth month) { return client.getSlaReport(month,false); }
}
