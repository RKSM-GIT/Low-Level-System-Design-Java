package parkingspot;

import vehicle.Vehicle;
import vehicle.VehicleSize;

import java.util.concurrent.atomic.AtomicInteger;

public abstract class ParkingSpot {
    private static final AtomicInteger nextSpotId = new AtomicInteger(0);

    private final int spotNumber;
    private Vehicle vehicle;

    public ParkingSpot() {
        this.spotNumber = nextSpotId.incrementAndGet();
    }

    public boolean isAvailable() {
        return vehicle == null;
    }

    public void occupy(Vehicle vehicle) {
        if(!isAvailable()) {
            throw new IllegalStateException("Parking spot is already occupied");
        } else if(!vehicle.getVehicleSize().equals(getAllowedSize())) {
            throw new IllegalArgumentException("Invalid vehicle size");
        }

        this.vehicle = vehicle;
    }

    public void vacate() {
        vehicle = null;
    }

    public int getSpotNumber() {
        return spotNumber;
    }

    public abstract VehicleSize getAllowedSize();
}
