package com.nexusdrive.vehicle;

import com.nexusdrive.canbus.CanBusAdapter;
import com.nexusdrive.canbus.UnavailableCanBusAdapter;

public final class VehicleStatus {
    private final CanBusAdapter canBus = new UnavailableCanBusAdapter();

    public CanBusAdapter getCanBus() {
        return canBus;
    }
}
