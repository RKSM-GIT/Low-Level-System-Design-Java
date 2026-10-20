package service;

import fare.FareCalculator;
import parkinglot.ParkingLot;
import parkingspot.ParkingSpot;
import ticket.Ticket;
import vehicle.Vehicle;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Facade Pattern
public class ParkingLotService {

    private final ParkingLot parkingLot;
    private final FareCalculator fareCalculator;

    public ParkingLotService(ParkingLot parkingLot, FareCalculator fareCalculator) {
        this.parkingLot = parkingLot;
        this.fareCalculator = fareCalculator;
    }

    public Ticket enterVehicle(Vehicle vehicle) {
        ParkingSpot spot = parkingLot.parkVehicle(vehicle);
        if(spot == null) {
            return null;
        }

        return new Ticket(LocalDateTime.now(), vehicle, spot);
    }

    public BigDecimal exitVehicleAndGetFare(Ticket ticket) {
        if(ticket == null) {
           throw new IllegalArgumentException("Null ticket");
        } else if(ticket.isExpired()) {
            throw new IllegalStateException("Ticket already expired");
        }

        parkingLot.unparkVehicle(ticket.getVehicle()); // Ordered first as may throw
        ticket.setExitTime(LocalDateTime.now());
        ticket.expireTicket();
        return fareCalculator.calculateFare(ticket);
    }
}
