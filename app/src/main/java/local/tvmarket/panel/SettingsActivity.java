package local.tvmarket.panel;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class SettingsActivity extends Activity {
    private TextView status;
    private EditText symbol;
    private EditText interval;

    static boolean hasUsageAccess(Context context) {
        AppOpsManager ops = (AppOpsManager) context.getSystemService(APP_OPS_SERVICE);
        int mode;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), context.getPackageName());
        } else {
            mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), context.getPackageName());
        }
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    static boolean hasUsageConsent(Context context) {
        return context.getSharedPreferences("panel", MODE_PRIVATE).getBoolean("usageConsent", false);
    }

    private void requestUsageConsent(Runnable onConsent) {
        new AlertDialog.Builder(this)
                .setTitle("Usage access")
                .setMessage("Market Panel accesses app activity events in the background, even when "
                        + "its settings are closed, to detect when the Projectivy home screen is active "
                        + "and hide the panel over other apps. These events are processed on this device "
                        + "and are not sent to TradingView or another server.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Agree", (dialog, which) -> {
                    getSharedPreferences("panel", MODE_PRIVATE).edit().putBoolean("usageConsent", true).apply();
                    onConsent.run();
                })
                .show();
    }

    private void enablePanel() {
        getSharedPreferences("panel", MODE_PRIVATE).edit().putBoolean("enabled", true).apply();
        startForegroundService(new Intent(this, PanelService.class));
        finish();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(72, 32, 72, 32);
        TextView title = new TextView(this);
        title.setText("Market Panel");
        title.setTextSize(28);
        root.addView(title);
        TextView info = new TextView(this);
        info.setText("Stocks: TradingView • delayed data\n"
                + "The panel appears only on the Projectivy home screen.\n"
                + "Usage access is needed to detect the active app.\n"
                + "Separate tickers with ; — e.g. NASDAQ:NVDA;NASDAQ:AAPL.");
        info.setTextSize(16);
        root.addView(info);
        status = new TextView(this);
        status.setTextSize(16);
        root.addView(status);
        symbol = new EditText(this);
        symbol.setSingleLine(true);
        symbol.setTextSize(18);
        symbol.setHint("Tickers separated by ;");
        symbol.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        android.content.SharedPreferences prefs = getSharedPreferences("panel", MODE_PRIVATE);
        symbol.setText(prefs.getString("symbols", prefs.getString("symbol", "NASDAQ:NVDA")));
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.HORIZONTAL);
        fields.setGravity(Gravity.CENTER_VERTICAL);
        fields.addView(symbol, new LinearLayout.LayoutParams(0, -2, 1));
        TextView intervalLabel = new TextView(this);
        intervalLabel.setText("  Interval, sec: ");
        intervalLabel.setTextSize(16);
        fields.addView(intervalLabel);
        interval = new EditText(this);
        interval.setSingleLine(true);
        interval.setInputType(InputType.TYPE_CLASS_NUMBER);
        interval.setTextSize(18);
        interval.setText(String.valueOf(prefs.getInt("intervalSeconds", 20)));
        fields.addView(interval, new LinearLayout.LayoutParams(140, -2));
        root.addView(fields);
        addButton(root, "Save settings", () -> {
            String[] values = symbol.getText().toString().trim().toUpperCase(java.util.Locale.US).split(";", -1);
            StringBuilder result = new StringBuilder();
            for (String item : values) {
                String value = item.trim();
                if (!value.matches("[A-Z0-9._-]+(?::[A-Z0-9._-]+)?") || value.length() > 40) {
                    status.setText("Invalid ticker list. Example: NASDAQ:NVDA;NASDAQ:AAPL.");
                    return;
                }
                if (result.length() > 0) result.append(';');
                result.append(value);
            }
            String value = result.toString();
            int seconds;
            try {
                seconds = Integer.parseInt(interval.getText().toString().trim());
            } catch (NumberFormatException e) {
                status.setText("Enter the interval in seconds as a whole number of at least 1.");
                return;
            }
            if (seconds < 1) {
                status.setText("The interval must be at least 1 second.");
                return;
            }
            symbol.setText(value);
            prefs.edit().putString("symbols", value).putInt("intervalSeconds", seconds).apply();
            status.setText("Settings saved. Check the charts on the home screen.");
        });
        addButton(root, "Allow display over other apps", () -> {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        });
        addButton(root, "Allow usage access", () -> requestUsageConsent(() ->
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));
        addButton(root, "Enable panel", () -> {
            if (!Settings.canDrawOverlays(this) || !hasUsageAccess(this)) {
                status.setText("Grant both permissions first.");
                return;
            }
            if (!hasUsageConsent(this)) {
                requestUsageConsent(this::enablePanel);
            } else {
                enablePanel();
            }
        });
        addButton(root, "Disable panel", () -> {
            getSharedPreferences("panel", MODE_PRIVATE).edit().putBoolean("enabled", false).apply();
            stopService(new Intent(this, PanelService.class));
            status.setText("Panel disabled.");
        });
        addButton(root, "Privacy policy", () -> startActivity(new Intent(this, PrivacyActivity.class)));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void addButton(LinearLayout root, String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setOnClickListener(v -> action.run());
        root.addView(button);
    }

    @Override protected void onResume() {
        super.onResume();
        status.setText("Display over apps: " + (Settings.canDrawOverlays(this) ? "allowed" : "not allowed")
                + "  •  Usage access: " + (hasUsageAccess(this) ? "allowed" : "not allowed"));
    }
}
