package server.control;

import java.math.BigDecimal;
import java.util.UUID;

public class SettlementAdapter {

    private final boolean simulateRejection;

    public SettlementAdapter() {
        this(false);
    }

    public SettlementAdapter(boolean simulateRejection) {
        this.simulateRejection = simulateRejection;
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