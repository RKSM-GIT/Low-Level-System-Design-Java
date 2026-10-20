package fare;

import ticket.Ticket;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PeakHourFareStrategy implements FareStrategy {

    // 50% extra charge
    private static final BigDecimal PEAK_MULTIPLIER = new BigDecimal("1.5");

    private boolean isPeakHours(LocalDateTime time) {
        int hour = time.getHour();

        return (10 <= hour && hour <= 13) || (17 <= hour && hour <= 21);
    }

    @Override
    public BigDecimal calculateFare(Ticket ticket, BigDecimal inputFare) {
        return isPeakHours(ticket.getEntryTime())
                ? inputFare.multiply(PEAK_MULTIPLIER)
                : inputFare;
    }
}
