package org.beamcheck.tv;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BACKGROUND = 0xff101919;
    private static final int SURFACE = 0xff203030;
    private static final int INK = 0xfff2f7f4;
    private static final int MUTED = 0xffc1d4cc;
    private static final int MINT = 0xff8cf0c6;

    private static final int RADIO_PERMISSIONS = 1;
    private static final int SAVE_DOCUMENT = 2;
    private static final int STORAGE_PERMISSION = 3;
    private static final String TOPTECH = "com.toptech.tv.service";

    private RadioChecks checks;
    private Button startup;
    private TextView status;
    private TextView summary;
    private TextView details;
    private boolean awaitingStartup;
    private String pendingReport;
    private String pendingName;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        checks = new RadioChecks(this, this::render);
        if (state != null) {
            awaitingStartup = state.getBoolean("startup");
            pendingReport = state.getString("report");
            pendingName = state.getString("name");
        }
        buildScreen();
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    @Override protected void onDestroy() {
        checks.close();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("startup", awaitingStartup);
        state.putString("report", pendingReport);
        state.putString("name", pendingName);
    }

    private void buildScreen() {
        boolean wide = getResources().getConfiguration().screenWidthDp >= 660;
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        LinearLayout root = column();
        root.setPadding(dp(wide ? 48 : 22), dp(24), dp(wide ? 48 : 22), dp(30));
        scroll.addView(root);

        TextView title = text(36, INK);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setText(R.string.app_name);
        root.addView(title);
        TextView subtitle = text(16, MUTED);
        subtitle.setText(R.string.subtitle);
        root.addView(subtitle);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        LinearLayout.LayoutParams content = new LinearLayout.LayoutParams(-1, -2);
        content.topMargin = dp(20);
        root.addView(layout, content);

        LinearLayout actions = column();
        if (wide) {
            LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(dp(222), -2);
            left.setMarginEnd(dp(24));
            layout.addView(actions, left);
        } else {
            layout.addView(actions, new LinearLayout.LayoutParams(-1, -2));
        }
        Button scan = addButton(actions, R.string.scan, true, view -> requestScan(false));
        startup = addButton(actions, R.string.startup, false, view -> confirmStartup());
        if (Build.VERSION.SDK_INT != 28) {
            startup.setVisibility(View.GONE);
        }
        addButton(actions, R.string.wifi_settings, false,
                view -> openSettings(Settings.ACTION_WIFI_SETTINGS));
        addButton(actions, R.string.bluetooth_settings, false,
                view -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS));
        addButton(actions, R.string.save, false, view -> exportReport());
        addButton(actions, R.string.save_downloads, false, view -> startDownloadExport())
                .setVisibility(Build.VERSION.SDK_INT == 28 ? View.VISIBLE : View.GONE);

        LinearLayout panel = column();
        panel.setBackground(shape(SURFACE, SURFACE, 14));
        panel.setPadding(dp(18), dp(16), dp(18), dp(16));
        if (wide) {
            layout.addView(panel, new LinearLayout.LayoutParams(0, -2, 1));
        } else {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = dp(10);
            layout.addView(panel, params);
        }
        status = text(15, MINT);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(status);
        summary = text(18, INK);
        summary.setPadding(0, dp(9), 0, dp(8));
        panel.addView(summary);
        details = text(14, MUTED);
        panel.addView(details);
        setContentView(scroll);
        scan.requestFocus();
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private Button addButton(LinearLayout parent, int label, boolean primary,
                             View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(16);
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setPadding(dp(10), dp(10), dp(10), dp(10));
        button.setFocusable(true);

        int[][] states = {{android.R.attr.state_focused}, {android.R.attr.state_pressed}, {}};
        int normal = primary ? 0xff246551 : SURFACE;
        button.setTextColor(new ColorStateList(states, new int[]{BACKGROUND, BACKGROUND, INK}));
        StateListDrawable backgrounds = new StateListDrawable();
        backgrounds.addState(states[0], shape(MINT, MINT, 9));
        backgrounds.addState(states[1], shape(MINT, MINT, 9));
        backgrounds.addState(states[2], shape(normal, primary ? 0xff397e66 : 0xff48625a, 9));
        button.setBackground(backgrounds);
        button.setOnClickListener(listener);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(8);
        parent.addView(button, params);
        return button;
    }

    private GradientDrawable shape(int fill, int stroke, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        shape.setStroke(dp(2), stroke);
        return shape;
    }

    private TextView text(float size, int color) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void confirmStartup() {
        if (checks.isBusy()) {
            return;
        }
        if (!checks.canStartWifi()) {
            new AlertDialog.Builder(this).setMessage(R.string.startup_unavailable)
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle(R.string.startup)
                .setMessage(R.string.startup_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.enable_wifi, (dialog, which) -> requestScan(true))
                .show();
    }

    private void requestScan(boolean testStartup) {
        if (checks.isBusy()) {
            return;
        }
        ArrayList<String> needed = new ArrayList<>();
        if (!checks.has(Manifest.permission.ACCESS_FINE_LOCATION)
                && (Build.VERSION.SDK_INT > 28
                || !checks.has(Manifest.permission.ACCESS_COARSE_LOCATION))) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION);
            needed.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= 31 && checks.bluetooth != null) {
            if (!checks.has(Manifest.permission.BLUETOOTH_SCAN)) {
                needed.add(Manifest.permission.BLUETOOTH_SCAN);
            }
            if (!checks.has(Manifest.permission.BLUETOOTH_CONNECT)) {
                needed.add(Manifest.permission.BLUETOOTH_CONNECT);
            }
        }
        if (needed.isEmpty()) {
            checks.start(testStartup);
            return;
        }
        new AlertDialog.Builder(this).setTitle(R.string.permissions_title)
                .setMessage(R.string.permissions_explained)
                .setNegativeButton(R.string.scan_without, (dialog, which) -> checks.start(testStartup))
                .setPositiveButton(R.string.continue_scan, (dialog, which) -> {
                    awaitingStartup = testStartup;
                    requestPermissions(needed.toArray(new String[0]), RADIO_PERMISSIONS);
                }).show();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == RADIO_PERMISSIONS) {
            checks.start(awaitingStartup);
            awaitingStartup = false;
        } else if (request == STORAGE_PERMISSION) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED
                    && pendingReport != null && pendingName != null) {
                saveDownloads();
            } else {
                notice(R.string.storage_denied);
                clearPending();
            }
        }
    }

    private void openSettings(String action) {
        if (checks.isBusy()) {
            notice(R.string.running);
            return;
        }
        try {
            startActivity(new Intent(action));
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            notice(R.string.settings_unavailable);
        }
    }

    private void render() {
        if (summary == null) {
            return;
        }
        int title = checks.isBusy() ? R.string.running : R.string.results;
        status.setText(title);
        summary.setText(summaryText());
        details.setText(detailsText());
    }

    private String summaryText() {
        StringBuilder lines = new StringBuilder();
        line(lines, R.string.wifi_state, getString(checks.wifiStateLabel(checks.wifiState())));
        line(lines, R.string.wifi_scan, scanText(checks.wifiScan, checks.accessPoints));
        line(lines, R.string.network_status, getString(checks.wifiNetworkLabel()));
        line(lines, R.string.bluetooth_state, getString(checks.bluetoothStateLabel()));
        line(lines, R.string.bluetooth_scan, scanText(checks.bluetoothScan, checks.bluetoothCount));
        if (checks.startupOutcome != null) {
            line(lines, R.string.startup_result, getString(startupResult()));
        }
        return lines.toString().trim();
    }

    private String detailsText() {
        StringBuilder lines = new StringBuilder();
        line(lines, R.string.device, Build.MANUFACTURER + " " + Build.MODEL);
        line(lines, R.string.android_build, Build.VERSION.RELEASE + " / " + Build.DISPLAY);
        line(lines, R.string.board, Build.BOARD);
        if (isWanbo()) {
            line(lines, R.string.toptech, getString(toptechState()));
        }
        if (checks.wifiRecovery != null) {
            line(lines, R.string.enable_request, checks.wifiRecovery);
        }
        if (!checks.transitions.isEmpty()) {
            lines.append(getString(R.string.timeline)).append('\n');
            for (String transition : checks.transitions) {
                lines.append("  ").append(transition).append('\n');
            }
        }
        return lines.toString().trim();
    }

    private boolean isWanbo() {
        String device = (Build.MANUFACTURER + " " + Build.BRAND + " " + Build.MODEL + " "
                + Build.DISPLAY).toLowerCase(Locale.ROOT);
        return device.contains("wanbo") || device.contains("wb_fj035fhd05")
                || device.contains("tv os") || device.contains("tvos-04.16.031");
    }

    private int toptechState() {
        try {
            ApplicationInfo app = getPackageManager().getApplicationInfo(TOPTECH, 0);
            return app.enabled ? R.string.enabled : R.string.disabled;
        } catch (PackageManager.NameNotFoundException | SecurityException unavailable) {
            return R.string.package_not_visible;
        }
    }

    private String scanText(int result, int count) {
        if (result == R.string.wifi_scan_done || result == R.string.bluetooth_scan_done
                || result == R.string.bluetooth_partial) {
            return getString(result, count);
        }
        return getString(result);
    }

    private int startupResult() {
        switch (checks.startupOutcome) {
            case STABLE: return R.string.startup_stable;
            case TURNED_OFF: return R.string.startup_turned_off;
            case NEVER_ENABLED: return R.string.startup_never_enabled;
            default: return R.string.startup_unknown;
        }
    }

    private void line(StringBuilder builder, int label, String value) {
        builder.append(getString(label)).append(": ").append(value).append('\n');
    }

    private boolean prepareExport() {
        if (checks.isBusy()) {
            notice(R.string.running);
            return false;
        }
        Date now = new Date();
        pendingName = "BeamCheck-" + new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT)
                .format(now) + ".txt";
        pendingReport = "BeamCheck TV 0.1.0\n"
                + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.ROOT).format(now)
                + "\n\n" + summaryText() + "\n\n" + detailsText() + "\n";
        return true;
    }

    private void exportReport() {
        if (!prepareExport()) {
            return;
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setType("text/plain").addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_TITLE, pendingName);
        try {
            startActivityForResult(intent, SAVE_DOCUMENT);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            clearPending();
            notice(R.string.picker_unavailable);
        }
    }

    private void startDownloadExport() {
        if (!prepareExport()) {
            return;
        }
        if (checks.has(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            saveDownloads();
        } else {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    STORAGE_PERMISSION);
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != SAVE_DOCUMENT) {
            return;
        }
        Uri destination = data == null ? null : data.getData();
        if (result == RESULT_OK && destination != null && pendingReport != null) {
            try (OutputStream stream = getContentResolver().openOutputStream(destination, "wt")) {
                if (stream == null) {
                    throw new IOException("No writable stream");
                }
                stream.write(pendingReport.getBytes(StandardCharsets.UTF_8));
                notice(R.string.saved);
            } catch (IOException | SecurityException unavailable) {
                notice(R.string.save_failed);
            }
        }
        clearPending();
    }

    private void saveDownloads() {
        File file = null;
        boolean created = false;
        try {
            File folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!folder.isDirectory() && !folder.mkdirs()) {
                throw new IOException("Downloads is unavailable");
            }
            file = new File(folder, pendingName);
            created = file.createNewFile();
            if (!created) {
                throw new IOException("A report with the same name already exists");
            }
            try (FileOutputStream stream = new FileOutputStream(file)) {
                stream.write(pendingReport.getBytes(StandardCharsets.UTF_8));
            }
            notice(getString(R.string.saved_downloads, pendingName));
        } catch (IOException | SecurityException unavailable) {
            if (created && file != null) {
                file.delete();
            }
            notice(R.string.save_failed);
        } finally {
            clearPending();
        }
    }

    private void clearPending() {
        pendingReport = null;
        pendingName = null;
    }

    private void notice(int message) {
        notice(getString(message));
    }

    private void notice(String message) {
        new AlertDialog.Builder(this).setMessage(message)
                .setPositiveButton(android.R.string.ok, null).show();
    }
}
