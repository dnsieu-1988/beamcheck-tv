package org.beamcheck.tv;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@SuppressLint("MissingPermission")
final class RadioChecks {
    private static final long STARTUP_WINDOW_MS = 12000;
    private static final long SCAN_WINDOW_MS = 14000;
    private static final long POLL_MS = 250;

    interface Observer {
        void onUpdate();
    }

    final Context context;
    final WifiManager wifi;
    final BluetoothAdapter bluetooth;
    final Handler handler = new Handler(Looper.getMainLooper());
    final Observer observer;
    final List<String> transitions = new ArrayList<>();
    final Set<String> discovered = new HashSet<>();
    final Runnable startupPoll = this::pollStartup;
    final Runnable scanTimeout = this::onScanTimeout;

    String wifiRecovery;
    int wifiScan = R.string.not_run;
    int bluetoothScan = R.string.not_run;
    int accessPoints;
    int bluetoothCount;
    boolean watching;
    boolean wifiPending;
    boolean bluetoothPending;
    boolean registered;
    boolean transitioned;
    long startedAt;
    long enabledSince;
    int previousState;
    WifiStartup.Outcome startupOutcome;

    RadioChecks(Context context, Observer observer) {
        this.context = context.getApplicationContext();
        this.observer = observer;
        wifi = this.context.getSystemService(WifiManager.class);
        BluetoothManager manager = this.context.getSystemService(BluetoothManager.class);
        bluetooth = manager == null ? null : manager.getAdapter();
    }

    boolean has(String permission) {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    boolean canStartWifi() {
        return Build.VERSION.SDK_INT == 28 && wifi != null
                && wifiState() == WifiManager.WIFI_STATE_DISABLED;
    }

    boolean isBusy() {
        return watching || wifiPending || bluetoothPending;
    }

    int wifiState() {
        if (wifi == null) {
            return -1;
        }
        try {
            return wifi.getWifiState();
        } catch (SecurityException | IllegalStateException unavailable) {
            return WifiManager.WIFI_STATE_UNKNOWN;
        }
    }

    int wifiStateLabel(int state) {
        switch (state) {
            case -1: return R.string.unavailable;
            case WifiManager.WIFI_STATE_DISABLED: return R.string.radio_off;
            case WifiManager.WIFI_STATE_DISABLING: return R.string.turning_off;
            case WifiManager.WIFI_STATE_ENABLING: return R.string.turning_on;
            case WifiManager.WIFI_STATE_ENABLED: return R.string.radio_on;
            default: return R.string.unknown;
        }
    }

    int bluetoothStateLabel() {
        if (bluetooth == null) {
            return R.string.unavailable;
        }
        if (Build.VERSION.SDK_INT >= 31 && !has(Manifest.permission.BLUETOOTH_CONNECT)) {
            return R.string.permission_missing;
        }
        try {
            switch (bluetooth.getState()) {
                case BluetoothAdapter.STATE_ON: return R.string.radio_on;
                case BluetoothAdapter.STATE_OFF: return R.string.radio_off;
                case BluetoothAdapter.STATE_TURNING_ON: return R.string.turning_on;
                case BluetoothAdapter.STATE_TURNING_OFF: return R.string.turning_off;
                default: return R.string.unknown;
            }
        } catch (SecurityException | IllegalStateException unavailable) {
            return R.string.unknown;
        }
    }

    void start(boolean testStartup) {
        if (isBusy()) {
            return;
        }
        transitions.clear();
        startupOutcome = null;
        wifiRecovery = null;
        wifiScan = R.string.not_run;
        bluetoothScan = R.string.not_run;
        accessPoints = 0;
        bluetoothCount = 0;
        startedAt = SystemClock.elapsedRealtime();
        ensureReceiver();

        if (testStartup && canStartWifi()) {
            watching = true;
            previousState = Integer.MIN_VALUE;
            transitioned = false;
            enabledSince = -1;
            observeState(wifiState());
            try {
                if (wifi.setWifiEnabled(true)) {
                    wifiRecovery = context.getString(R.string.request_accepted);
                } else {
                    wifiRecovery = context.getString(R.string.request_rejected);
                }
            } catch (SecurityException | IllegalStateException unavailable) {
                wifiRecovery = context.getString(R.string.request_rejected);
            }
            handler.post(startupPoll);
        } else {
            startWifiScan();
        }
        startBluetoothScan();
        armScanTimeout();
        observer.onUpdate();
    }

    private void pollStartup() {
        int state = wifiState();
        observeState(state);
        long now = SystemClock.elapsedRealtime();
        if (now - startedAt < STARTUP_WINDOW_MS) {
            handler.postDelayed(startupPoll, POLL_MS);
            return;
        }
        long enabledFor = enabledSince < 0 ? 0 : now - enabledSince;
        startupOutcome = WifiStartup.classify(state == WifiManager.WIFI_STATE_ENABLED,
                enabledFor, transitioned, state == WifiManager.WIFI_STATE_UNKNOWN
                        || state == WifiManager.WIFI_STATE_ENABLING
                        || state == WifiManager.WIFI_STATE_DISABLING || state == -1);
        watching = false;
        startWifiScan();
        armScanTimeout();
        observer.onUpdate();
    }

    private void observeState(int state) {
        if (state == previousState) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        previousState = state;
        if (transitions.size() < 20) {
            transitions.add((now - startedAt) + " ms · "
                    + context.getString(wifiStateLabel(state)));
        }
        if (state == WifiManager.WIFI_STATE_ENABLING || state == WifiManager.WIFI_STATE_ENABLED) {
            transitioned = true;
        }
        enabledSince = state == WifiManager.WIFI_STATE_ENABLED ? now : -1;
    }

    private boolean locationEnabled() {
        LocationManager manager = context.getSystemService(LocationManager.class);
        return manager != null && manager.isLocationEnabled();
    }

    private void startWifiScan() {
        if (wifiState() != WifiManager.WIFI_STATE_ENABLED) {
            wifiScan = R.string.wifi_off_scan;
        } else if (!has(Manifest.permission.ACCESS_FINE_LOCATION)
                && (Build.VERSION.SDK_INT > 28 || !has(Manifest.permission.ACCESS_COARSE_LOCATION))) {
            wifiScan = R.string.permission_missing;
        } else if (!locationEnabled()) {
            wifiScan = R.string.location_off;
        } else {
            try {
                wifiPending = registered && wifi.startScan();
                wifiScan = wifiPending ? R.string.running : R.string.scan_rejected;
            } catch (SecurityException | IllegalStateException unavailable) {
                wifiScan = R.string.scan_rejected;
            }
        }
    }

    private void startBluetoothScan() {
        if (bluetoothStateLabel() != R.string.radio_on) {
            bluetoothScan = bluetoothStateLabel();
            return;
        }
        if (Build.VERSION.SDK_INT >= 31 && !has(Manifest.permission.BLUETOOTH_SCAN)) {
            bluetoothScan = R.string.permission_missing;
            return;
        }
        if (Build.VERSION.SDK_INT < 31 && !has(Manifest.permission.ACCESS_COARSE_LOCATION)
                && !has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            bluetoothScan = R.string.permission_missing;
            return;
        }
        if (Build.VERSION.SDK_INT < 31 && !locationEnabled()) {
            bluetoothScan = R.string.location_off;
            return;
        }
        try {
            discovered.clear();
            bluetoothPending = registered && !bluetooth.isDiscovering() && bluetooth.startDiscovery();
            bluetoothScan = bluetoothPending ? R.string.running : R.string.scan_rejected;
        } catch (SecurityException | IllegalStateException unavailable) {
            bluetoothScan = R.string.scan_rejected;
        }
    }

    private void ensureReceiver() {
        if (registered) {
            return;
        }
        IntentFilter filter = new IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION);
        filter.addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);
        filter.addAction(BluetoothDevice.ACTION_FOUND);
        filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        try {
            // Bluetooth broadcasts may originate from a privileged system app outside the system UID.
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.registerReceiver(receiver, filter);
            }
            registered = true;
        } catch (SecurityException | IllegalStateException unavailable) {
            registered = false;
        }
    }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context ignored, Intent intent) {
            String action = intent.getAction();
            if (WifiManager.WIFI_STATE_CHANGED_ACTION.equals(action) && watching) {
                observeState(intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE,
                        WifiManager.WIFI_STATE_UNKNOWN));
            } else if (WifiManager.SCAN_RESULTS_AVAILABLE_ACTION.equals(action) && wifiPending) {
                wifiPending = false;
                try {
                    boolean updated = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false);
                    if (updated) {
                        accessPoints = wifi.getScanResults().size();
                    }
                    wifiScan = updated ? R.string.wifi_scan_done : R.string.scan_rejected;
                } catch (SecurityException | IllegalStateException unavailable) {
                    wifiScan = R.string.scan_rejected;
                }
            } else if (BluetoothDevice.ACTION_FOUND.equals(action) && bluetoothPending) {
                BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if (device != null) {
                    discovered.add(device.getAddress());
                }
            } else if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action) && bluetoothPending) {
                bluetoothPending = false;
                bluetoothScan = R.string.bluetooth_scan_done;
                bluetoothCount = discovered.size();
                discovered.clear();
            }
            observer.onUpdate();
        }
    };

    private void armScanTimeout() {
        handler.removeCallbacks(scanTimeout);
        if (wifiPending || bluetoothPending) {
            handler.postDelayed(scanTimeout, SCAN_WINDOW_MS);
        }
    }

    private void onScanTimeout() {
        if (wifiPending) {
            wifiPending = false;
            wifiScan = R.string.timeout;
        }
        if (bluetoothPending) {
            bluetoothScan = R.string.bluetooth_partial;
            bluetoothCount = discovered.size();
            stopBluetooth();
        }
        observer.onUpdate();
    }

    private void stopBluetooth() {
        if (bluetoothPending) {
            bluetoothPending = false;
            try {
                bluetooth.cancelDiscovery();
            } catch (SecurityException | IllegalStateException unavailable) {
                // The Bluetooth service may already be down.
            }
        }
        discovered.clear();
    }

    int wifiNetworkLabel() {
        ConnectivityManager connectivity = context.getSystemService(ConnectivityManager.class);
        if (connectivity == null) {
            return R.string.unknown;
        }
        try {
            int result = R.string.no_wifi_network;
            for (Network candidate : connectivity.getAllNetworks()) {
                NetworkCapabilities capabilities = connectivity.getNetworkCapabilities(candidate);
                if (capabilities == null || !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    continue;
                }
                if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                    return R.string.validated_wifi;
                }
                result = R.string.wifi_no_validation;
            }
            return result;
        } catch (SecurityException | IllegalStateException unavailable) {
            return R.string.unknown;
        }
    }

    void close() {
        handler.removeCallbacksAndMessages(null);
        stopBluetooth();
        if (registered) {
            context.unregisterReceiver(receiver);
            registered = false;
        }
    }
}
