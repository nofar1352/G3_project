package server.control;

import server.dao.EventDao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public class SettlementController {

    private final EventDao eventDao;

    private final SettlementAdapter adapter =
            new SettlementAdapter(
                    Boolean.parseBoolean(
                            System.getenv("SETTLEMENT_REJECT")
                    )
            );

    public SettlementController(EventDao eventDao) {

        this.eventDao = Objects.requireNonNull(eventDao);
    }
    public String settle(int eventId) {

        BigDecimal amount = calculateCosts(eventId);

        String token = adapter.submit(amount);

        if (token == null || token.isBlank()) {

            throw new IllegalStateException(
                    "Settlement rejected");
        }

        eventDao.saveSettlement(eventId, amount, token);

        return token;
    }

    public BigDecimal calculateCosts(int eventId) {

        if (eventId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid event ID");
        }

        return eventDao.calculateCosts(eventId)
                .setScale(2, RoundingMode.HALF_UP);
    }
}