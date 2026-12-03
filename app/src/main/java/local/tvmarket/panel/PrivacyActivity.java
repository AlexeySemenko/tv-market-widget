package local.tvmarket.panel;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

public class PrivacyActivity extends Activity {
    private WebView policy;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        policy = new WebView(this);
        policy.getSettings().setJavaScriptEnabled(false);
        policy.getSettings().setDomStorageEnabled(false);
        policy.getSettings().setAllowFileAccess(false);
        policy.getSettings().setAllowContentAccess(false);
        policy.getSettings().setBlockNetworkLoads(true);
        policy.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!"https".equals(uri.getScheme()) && !"mailto".equals(uri.getScheme())) {
                    Log.w("MarketPanel", "Blocked privacy link: " + uri);
                    Toast.makeText(PrivacyActivity.this, "Unsupported privacy link.", Toast.LENGTH_LONG).show();
                    return true;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (ActivityNotFoundException e) {
                    Log.w("MarketPanel", "No app can open privacy link: " + uri, e);
                    Toast.makeText(PrivacyActivity.this, "No app can open: " + uri, Toast.LENGTH_LONG).show();
                }
                return true;
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    Log.e("MarketPanel", "Cannot load privacy policy: " + error.getDescription());
                    Toast.makeText(PrivacyActivity.this, "Cannot load the privacy policy.", Toast.LENGTH_LONG).show();
                }
            }
        });
        root.addView(policy, new LinearLayout.LayoutParams(-1, 0, 1));
        Button close = new Button(this);
        close.setText("Close privacy policy");
        close.setOnClickListener(v -> finish());
        root.addView(close);
        setContentView(root);
        policy.loadUrl("file:///android_asset/privacy.html");
        policy.requestFocus();
    }

    @Override protected void onDestroy() {
        policy.destroy();
        super.onDestroy();
    }
}
