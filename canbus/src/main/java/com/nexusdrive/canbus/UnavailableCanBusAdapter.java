package com.nexusdrive.canbus;

public final class UnavailableCanBusAdapter implements CanBusAdapter {
    @Override
    public boolean isConnected() {
        return false;
    }

    @Override
    public String getProviderName() {
        return "No verified vehicle adapter";
    }

    @Override
    public String getStatusMessage() {
        return "CAN data unavailable; no supported OEM interface is configured.";
    }
}
