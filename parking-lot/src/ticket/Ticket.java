package ticket;

import parkingspot.ParkingSpot;
import vehicle.Vehicle;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

public class Ticket {
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;
    private final Vehicle vehicle;
    private final ParkingSpot parkingSpot;
    private TicketStatus ticketStatus;

    public Ticket(LocalDateTime entryTime, Vehicle vehicle, ParkingSpot parkingSpot) {
        this.entryTime = entryTime;
        this.vehicle = vehicle;
        this.parkingSpot = parkingSpot;
        this.ticketStatus = TicketStatus.ACTIVE;
    }

    public BigDecimal calculateParkingDuration() {
        return new BigDecimal(Duration.between(
            entryTime,
            Objects.requireNonNullElse(exitTime, LocalDateTime.now())
        ).toMinutes());
    }

    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    public LocalDateTime getExitTime() {
        return exitTime;
    }

    public void setExitTime(LocalDateTime exitTime) {
        this.exitTime = exitTime;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public ParkingSpot getParkingSpot() {
        return parkingSpot;
    }

    public void expireTicket() {
        this.ticketStatus = TicketStatus.EXPIRED;
    }

    public boolean isExpired() {
        return this.ticketStatus == TicketStatus.EXPIRED;
    }
}
