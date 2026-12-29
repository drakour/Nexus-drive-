package com.nexusdrive.canbus;

public interface CanBusAdapter {
    boolean isConnected();

    String getProviderName();

    String getStatusMessage();
}
