package parkingspot;

import vehicle.VehicleSize;

public class CompactSpot extends ParkingSpot {

    @Override
    public VehicleSize getAllowedSize() {
        return VehicleSize.SMALL;
    }
}
