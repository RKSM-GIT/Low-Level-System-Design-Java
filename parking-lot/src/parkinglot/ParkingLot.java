package parkinglot;

import parkingspot.ParkingSpot;
import vehicle.Vehicle;
import vehicle.VehicleSize;

import java.util.*;

// Thread safety: currently one coarse lock (synchronized) on park/unpark, as both methods
// update two structures (availableSpots, vehicleToSpot) that must change atomically together.
// Every gate contends for this single lock. Scaling options are sketched in comments below:
//   Option A: one lock per VehicleSize, so bikes, cars and trucks don't block each other.
//   Option B: lock-free, using concurrent collections.
public class ParkingLot {

    private final Map<VehicleSize, List<ParkingSpot>> availableSpots;
    private final Map<Vehicle, ParkingSpot> vehicleToSpot;

    // Option A: per-size locks, and vehicleToSpot becomes a ConcurrentHashMap as it is
    // now touched by threads holding different locks. (keep availableSpots as is)
    // private final Map<VehicleSize, Lock> locks = new EnumMap<>(VehicleSize.class);
    // private final Map<Vehicle, ParkingSpot> vehicleToSpot = new ConcurrentHashMap<>();
    //
    // Option B: availableSpots holds a ConcurrentLinkedDeque<ParkingSpot> per size instead
    // of ArrayList, and vehicleToSpot is a ConcurrentHashMap. No locks needed.

    public ParkingLot(List<ParkingSpot> parkingSpots) {
        availableSpots = new EnumMap<>(VehicleSize.class);
        vehicleToSpot = new HashMap<>();

        for(var parkingSpot : parkingSpots) {
            availableSpots.computeIfAbsent(
                        parkingSpot.getAllowedSize(),
                        (k) -> new ArrayList<>())
                    .add(parkingSpot);
        }

        // Option A: create the lock for each size.
        // for(var size : VehicleSize.values()) {
        //     locks.put(size, new ReentrantLock());
        // }
        // Option B: computeIfAbsent(..., k -> new ConcurrentLinkedDeque<>()) in the loop above.
    }

    // Option A: drop 'synchronized' and lock only the size being requested.
    //
    // public ParkingSpot parkVehicle(Vehicle vehicle) {
    //     Lock lock = locks.get(vehicle.getVehicleSize());
    //     lock.lock();
    //     try {
    //         var spotList = availableSpots.get(vehicle.getVehicleSize());
    //         if(spotList == null || spotList.isEmpty()) {
    //             return null;
    //         }
    //         ParkingSpot spot = spotList.removeLast();
    //         // putIfAbsent makes the "already parked" check atomic across sizes/threads
    //         if(vehicleToSpot.putIfAbsent(vehicle, spot) != null) {
    //             spotList.add(spot); // give the spot back
    //             throw new IllegalStateException("Vehicle already parked");
    //         }
    //         spot.occupy(vehicle);
    //         return spot;
    //     } finally {
    //         lock.unlock();
    //     }
    // }
    //
    // Option B: no lock, claim a spot atomically with pollLast() (null if empty).
    //
    // ParkingSpot spot = spotDeque.pollLast();
    // if(spot == null) return null;
    // if(vehicleToSpot.putIfAbsent(vehicle, spot) != null) {
    //     spotDeque.addLast(spot);
    //     throw new IllegalStateException("Vehicle already parked");
    // }
    // spot.occupy(vehicle);
    // return spot;
    public synchronized ParkingSpot parkVehicle(Vehicle vehicle) {
        if(vehicleToSpot.containsKey(vehicle)) {
            throw new IllegalStateException("Vehicle already parked");
        }

        var spotList = availableSpots.get(vehicle.getVehicleSize());
        if(spotList == null || spotList.isEmpty()) {
            return null;
        }

        ParkingSpot spot = spotList.removeLast();
        spot.occupy(vehicle);
        vehicleToSpot.put(vehicle, spot);
        return spot;
    }

    // Option A/B: remove() on a ConcurrentHashMap is atomic, so it replaces the
    // containsKey + remove pair, and its null result tells us the vehicle is unknown.
    // Only the spot's own size lock is needed (Option A), or none at all (Option B).
    //
    // public void unparkVehicle(Vehicle vehicle) {
    //     ParkingSpot spot = vehicleToSpot.remove(vehicle);
    //     if(spot == null) {
    //         throw new IllegalArgumentException("Unknown Vehicle");
    //     }
    //     Lock lock = locks.get(spot.getAllowedSize());   // Option B: skip the lock
    //     lock.lock();
    //     try {
    //         spot.vacate();
    //         availableSpots.get(spot.getAllowedSize()).add(spot);
    //     } finally {
    //         lock.unlock();
    //     }
    // }
    public synchronized void unparkVehicle(Vehicle vehicle) {
        if(!vehicleToSpot.containsKey(vehicle)) {
            throw new IllegalArgumentException("Unknown Vehicle");
        }

        ParkingSpot spot = vehicleToSpot.remove(vehicle);

        spot.vacate();
        availableSpots.get(spot.getAllowedSize()).add(spot);
    }
}
