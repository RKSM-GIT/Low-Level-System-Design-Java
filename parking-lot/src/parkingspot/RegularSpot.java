package parkingspot;

import vehicle.VehicleSize;

public class RegularSpot extends ParkingSpot {

    @Override
    public VehicleSize getAllowedSize() {
        return VehicleSize.MEDIUM;
    }
}
