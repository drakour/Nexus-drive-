package com.nexusdrive.system;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;

public final class ConnectivityStatus {
    public final String network;
    public final boolean networkConnected;
    public final boolean internetValidated;
    public final String bluetooth;
    public final boolean bluetoothAvailable;
    public final boolean bluetoothEnabled;
    public final boolean audioDeviceConnected;

    private ConnectivityStatus(String network, boolean networkConnected,
                               boolean internetValidated, String bluetooth,
                               boolean bluetoothAvailable, boolean bluetoothEnabled,
                               boolean audioDeviceConnected) {
        this.network = network;
        this.networkConnected = networkConnected;
        this.internetValidated = internetValidated;
        this.bluetooth = bluetooth;
        this.bluetoothAvailable = bluetoothAvailable;
        this.bluetoothEnabled = bluetoothEnabled;
        this.audioDeviceConnected = audioDeviceConnected;
    }

    public static ConnectivityStatus read(Context context) {
        return new ConnectivityStatus(readNetwork(context), readBluetooth());
    }

    private static NetworkState readNetwork(Context context) {
        ConnectivityManager manager = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) {
            return new NetworkState("Réseau indisponible", false, false);
        }
        try {
            NetworkInfo info = manager.getActiveNetworkInfo();
            if (info == null || !info.isConnected()) {
                return new NetworkState("Hors ligne", false, false);
            }
            String type;
            switch (info.getType()) {
                case ConnectivityManager.TYPE_WIFI:
                    type = "Wi-Fi";
                    break;
                case ConnectivityManager.TYPE_MOBILE:
                    type = "Réseau mobile";
                    break;
                case ConnectivityManager.TYPE_ETHERNET:
                    type = "Ethernet";
                    break;
                case ConnectivityManager.TYPE_BLUETOOTH:
                    type = "Réseau Bluetooth";
                    break;
                default:
                    type = "Réseau actif";
                    break;
            }
            boolean validated = false;
            Network activeNetwork = manager.getActiveNetwork();
            if (activeNetwork != null) {
                NetworkCapabilities capabilities = manager.getNetworkCapabilities(activeNetwork);
                validated = capabilities != null
                        && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            }
            return new NetworkState(type, true, validated);
        } catch (SecurityException exception) {
            return new NetworkState("État réseau inaccessible", false, false);
        }
    }

    private static BluetoothState readBluetooth() {
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                return new BluetoothState(false, false, false,
                        "Bluetooth indisponible");
            }
            if (!adapter.isEnabled()) {
                return new BluetoothState(true, false, false, "Bluetooth désactivé");
            }
            boolean audioConnected =
                    adapter.getProfileConnectionState(BluetoothProfile.A2DP)
                            == BluetoothProfile.STATE_CONNECTED
                            || adapter.getProfileConnectionState(BluetoothProfile.HEADSET)
                            == BluetoothProfile.STATE_CONNECTED;
            return new BluetoothState(true, true, audioConnected,
                    audioConnected
                            ? "Activé • appareil audio connecté"
                            : "Activé • connexion d'un téléphone non confirmée");
        } catch (SecurityException exception) {
            return new BluetoothState(false, false, false,
                    "État Bluetooth inaccessible");
        }
    }

    private static final class NetworkState {
        final String label;
        final boolean connected;
        final boolean validated;

        NetworkState(String label, boolean connected, boolean validated) {
            this.label = label;
            this.connected = connected;
            this.validated = validated;
        }
    }

    private static final class BluetoothState {
        final String label;
        final boolean available;
        final boolean enabled;
        final boolean audioConnected;

        BluetoothState(boolean available, boolean enabled, boolean audioConnected,
                       String label) {
            this.label = label;
            this.available = available;
            this.enabled = enabled;
            this.audioConnected = audioConnected;
        }
    }

    private ConnectivityStatus(NetworkState network, BluetoothState bluetoothState) {
        this(network.label, network.connected, network.validated, bluetoothState.label,
                bluetoothState.available, bluetoothState.enabled,
                bluetoothState.audioConnected);
    }
}
