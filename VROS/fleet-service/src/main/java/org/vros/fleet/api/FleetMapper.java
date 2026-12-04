package org.vros.fleet.api;

import org.vros.fleet.domain.DepotEntity;
import org.vros.fleet.domain.DriverEntity;
import org.vros.fleet.domain.VehicleEntity;

public final class FleetMapper {

    private FleetMapper() {
    }

    public static VehicleResponse toResponse(VehicleEntity vehicle) {
        return VehicleResponse.builder()
                .id(vehicle.getId())
                .name(vehicle.getName())
                .capacity(vehicle.getCapacity())
                .available(vehicle.isAvailable())
                .depotId(vehicle.getDepot() == null ? null : vehicle.getDepot().getId())
                .depotName(vehicle.getDepot() == null ? null : vehicle.getDepot().getName())
                .depotLat(vehicle.getDepot() == null ? 0 : vehicle.getDepot().getLat())
                .depotLng(vehicle.getDepot() == null ? 0 : vehicle.getDepot().getLng())
                .driverId(vehicle.getDriver() == null ? null : vehicle.getDriver().getId())
                .driverName(vehicle.getDriver() == null ? null : vehicle.getDriver().getName())
                .build();
    }

    public static DepotResponse toResponse(DepotEntity depot) {
        return DepotResponse.builder()
                .id(depot.getId())
                .name(depot.getName())
                .lat(depot.getLat())
                .lng(depot.getLng())
                .build();
    }

    public static DriverResponse toResponse(DriverEntity driver) {
        return DriverResponse.builder()
                .id(driver.getId())
                .name(driver.getName())
                .email(driver.getEmail())
                .phone(driver.getPhone())
                .userSubject(driver.getUserSubject())
                .build();
    }
}
