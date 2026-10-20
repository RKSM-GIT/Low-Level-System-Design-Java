package parkingspot;

import vehicle.VehicleSize;

public class OversizedSpot extends ParkingSpot {

    @Override
    public VehicleSize getAllowedSize() {
        return VehicleSize.LARGE;
    }
}
