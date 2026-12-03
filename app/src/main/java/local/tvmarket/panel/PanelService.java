package local.tvmarket.panel;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.Date;

public class PanelService extends Service {
    private static final String HOME_PACKAGE = "com.spocky.projengmenu";
    private static final String HOME_ACTIVITY = "com.spocky.projengmenu.ui.home.MainActivity";
    private static final String STOP = "local.tvmarket.panel.STOP";
    private static final long REFRESH_MS = 5 * 60_000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager windows;
    private LinearLayout panel;
    private TextView status;
    private WebView chart;
    private boolean attached;
    private boolean homeResumed;
    private long cursor;
    private long lastRefresh;
    private long lastRotation;
    private int symbolIndex;
    private boolean networkWasAvailable;
    private String html;
    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener = (preferences, key) -> {
        if ("symbols".equals(key)) {
            symbolIndex = 0;
            lastRefresh = 0;
            if (attached && isOnline()) refresh();
        } else if ("intervalSeconds".equals(key)) {
            lastRotation = SystemClock.elapsedRealtime();
        }
    };

    private final Runnable monitor = new Runnable() {
        @Override public void run() {
            if (!Settings.canDrawOverlays(PanelService.this) || !SettingsActivity.hasUsageAccess(PanelService.this)
                    || !SettingsActivity.hasUsageConsent(PanelService.this)) {
                hide();
                stopSelf();
                return;
            }
            updateForeground();
            PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
            KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            boolean show = homeResumed && power.isInteractive() && !keyguard.isKeyguardLocked();
            if (show) {
                show();
                boolean online = isOnline();
                if (!online) {
                    status.setText("No network • data unavailable or stale");
                } else if (!networkWasAvailable || System.currentTimeMillis() - lastRefresh > REFRESH_MS) {
                    refresh();
                } else if (getSymbols().length > 1
                        && SystemClock.elapsedRealtime() - lastRotation >= getIntervalMillis()) {
                    symbolIndex = (symbolIndex + 1) % getSymbols().length;
                    lastRotation = SystemClock.elapsedRealtime();
                    slideToNext();
                }
                networkWasAvailable = online;
            } else {
                hide();
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        createNotification();
        try (InputStream input = getAssets().open("charts.html")) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            html = new String(output.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            android.util.Log.e("MarketPanel", "Cannot read chart page", e);
            stopSelf();
            return;
        }
        createPanel();
        getSharedPreferences("panel", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(preferenceListener);
        cursor = System.currentTimeMillis() - 24 * 60 * 60_000L;
        handler.post(monitor);
    }

    private void createNotification() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("panel", "Market panel", NotificationManager.IMPORTANCE_LOW));
        PendingIntent settings = PendingIntent.getActivity(this, 0,
                new Intent(this, SettingsActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, PanelService.class).setAction(STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification = new Notification.Builder(this, "panel")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("Market Panel enabled")
                .setContentText("Only on the Projectivy home screen")
                .setContentIntent(settings)
                .addAction(new Notification.Action.Builder(null, "Disable", stop).build())
                .setOngoing(true).build();
        startForeground(1, notification);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            getSharedPreferences("panel", MODE_PRIVATE).edit().putBoolean("enabled", false).apply();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!getSharedPreferences("panel", MODE_PRIVATE).getBoolean("enabled", false)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    private void createPanel() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(6), dp(8), dp(6));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xcc101923);
        background.setCornerRadius(dp(10));
        panel.setBackground(background);
        status = new TextView(this);
        status.setTextColor(Color.LTGRAY);
        status.setTextSize(10);
        status.setText("TradingView • loading • delayed data");
        panel.addView(status);
        chart = new WebView(this);
        chart.setBackgroundColor(Color.TRANSPARENT);
        chart.getSettings().setJavaScriptEnabled(true);
        chart.getSettings().setDomStorageEnabled(true);
        chart.setWebViewClient(new WebViewClient() {
            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                android.util.Log.w("MarketPanel", "Chart resource failed: " + request.getUrl() + " " + error.getDescription());
                if (request.isForMainFrame()
                        || request.getUrl().toString().contains("embed-widget-mini-symbol-overview.js")) {
                    status.setText("Chart loading error • data freshness unknown");
                }
            }
        });
        panel.addView(chart, new LinearLayout.LayoutParams(-1, dp(125)));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void updateForeground() {
        long now = System.currentTimeMillis();
        if (now < cursor) {
            cursor = now - 24 * 60 * 60_000L;
            homeResumed = false;
        }
        UsageStatsManager usage = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        UsageEvents events = usage.queryEvents(cursor, now + 1);
        if (events == null) {
            homeResumed = false;
            return;
        }
        UsageEvents.Event event = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            boolean home = HOME_PACKAGE.equals(event.getPackageName()) && HOME_ACTIVITY.equals(event.getClassName());
            if (event.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                homeResumed = home;
            } else if (home && event.getEventType() == UsageEvents.Event.ACTIVITY_PAUSED) {
                homeResumed = false;
            }
        }
        cursor = Math.max(0, now - 2_000);
    }

    private boolean isOnline() {
        ConnectivityManager manager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        NetworkCapabilities caps = manager.getNetworkCapabilities(manager.getActiveNetwork());
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private void show() {
        if (attached) return;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                dp(320), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = dp(24);
        params.y = dp(24);
        windows.addView(panel, params);
        attached = true;
        chart.onResume();
        chart.resumeTimers();
    }

    private void hide() {
        if (!attached) return;
        chart.animate().cancel();
        chart.setAlpha(1f);
        chart.setTranslationX(0);
        windows.removeViewImmediate(panel);
        attached = false;
        chart.onPause();
        chart.pauseTimers();
    }

    private void refresh() {
        lastRefresh = System.currentTimeMillis();
        lastRotation = SystemClock.elapsedRealtime();
        status.setText("TradingView • delayed • freshness unknown\n"
                + "Page loaded: " + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(lastRefresh)));
        String[] symbols = getSymbols();
        if (symbolIndex >= symbols.length) symbolIndex = 0;
        chart.loadDataWithBaseURL("https://appassets.androidplatform.net/",
                html.replace("SYMBOL_PLACEHOLDER", symbols[symbolIndex]), "text/html", "UTF-8", null);
    }

    private String[] getSymbols() {
        SharedPreferences prefs = getSharedPreferences("panel", MODE_PRIVATE);
        return prefs.getString("symbols", prefs.getString("symbol", "NASDAQ:NVDA")).split(";");
    }

    private long getIntervalMillis() {
        return getSharedPreferences("panel", MODE_PRIVATE).getInt("intervalSeconds", 20) * 1000L;
    }

    private void slideToNext() {
        chart.animate().translationX(-dp(12)).alpha(0f).setDuration(180).withEndAction(() -> {
            if (!attached) return;
            refresh();
            chart.setTranslationX(dp(12));
            chart.animate().translationX(0).alpha(1f).setDuration(300).start();
        }).start();
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        getSharedPreferences("panel", MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(preferenceListener);
        hide();
        if (chart != null) chart.destroy();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
