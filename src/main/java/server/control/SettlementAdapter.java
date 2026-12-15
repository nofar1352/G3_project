package server.control;

import java.math.BigDecimal;
import java.util.UUID;

public class SettlementAdapter {

    // Switched from the server window, to demonstrate a rejected settlement.
    private static volatile boolean rejectionSimulated =
            Boolean.parseBoolean(System.getenv("SETTLEMENT_REJECT"));

    private final boolean simulateRejection;

    public SettlementAdapter() {
        this(rejectionSimulated);
    }

    public SettlementAdapter(boolean simulateRejection) {
        this.simulateRejection = simulateRejection;
    }

    public static void setRejectionSimulated(boolean simulated) {
        rejectionSimulated = simulated;
    }

    public String submit(BigDecimal amount) {

        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException(
                    "Invalid settlement amount");
        }

        if (simulateRejection) {
            throw new IllegalStateException(
                    "Settlement rejected by external system");
        }

        return UUID.randomUUID().toString();
    }
}