package local.tvmarket.panel;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                && context.getSharedPreferences("panel", Context.MODE_PRIVATE).getBoolean("enabled", false)
                && Settings.canDrawOverlays(context) && SettingsActivity.hasUsageAccess(context)
                && SettingsActivity.hasUsageConsent(context)) {
            context.startForegroundService(new Intent(context, PanelService.class));
        }
    }
}
