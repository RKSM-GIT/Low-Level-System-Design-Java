package fare;

import ticket.Ticket;

import java.math.BigDecimal;

public class BaseFareStrategy implements FareStrategy {

    private static final BigDecimal SMALL_BASE = new BigDecimal("1.0");
    private static final BigDecimal MEDIUM_BASE = new BigDecimal("2.0");
    private static final BigDecimal LARGE_BASE = new BigDecimal("3.0");

    @Override
    public BigDecimal calculateFare(Ticket ticket, BigDecimal inputFare) {
        BigDecimal base = switch (ticket.getVehicle().getVehicleSize()) {
            case SMALL -> SMALL_BASE;
            case MEDIUM -> MEDIUM_BASE;
            case LARGE -> LARGE_BASE;
        };

        return inputFare.add(base.multiply(ticket.calculateParkingDuration()));
    }
}
