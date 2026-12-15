package client.control;

/** One row of a management report: plain values only. */
public record ReportRow(String group, String label, double value) {
}
