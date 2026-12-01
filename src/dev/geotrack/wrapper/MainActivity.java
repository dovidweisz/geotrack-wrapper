package dev.geotrack.wrapper;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.text.InputType;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MainActivity extends Activity {
    private static final String HOST = "parent.geotrackny.com";
    private static final String HOME = "https://" + HOST + "/Home";
    private static final long SMS_WINDOW_MS = 120_000;
    private static final Pattern CODE = Pattern.compile("(?<![0-9])[0-9]{4,8}(?![0-9])");

    private SharedPreferences prefs;
    private WebView web;
    private TextView status;
    private String script;
    private String pendingCode;
    private long requestAt = -SMS_WINDOW_MS;
    private boolean autoRequest = true;

    private final BroadcastReceiver smsReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction()) ||
                    SystemClock.elapsedRealtime() - requestAt >= SMS_WINDOW_MS) return;
            String expected = prefs.getString("sender", "");
            if (expected.isEmpty()) return;

            StringBuilder body = new StringBuilder();
            for (SmsMessage part : Telephony.Sms.Intents.getMessagesFromIntent(intent)) {
                if (part == null || !expected.equals(normalizeSender(part.getOriginatingAddress()))) return;
                body.append(part.getMessageBody());
            }
            Matcher match = CODE.matcher(body);
            if (!match.find()) return;
            String code = match.group();
            if (match.find()) return;
            pendingCode = code;
            applyCode();
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("login", MODE_PRIVATE);
        try (InputStream input = getAssets().open("login.js")) {
            java.io.ByteArrayOutputStream contents = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) contents.write(buffer, 0, count);
            script = new String(contents.toByteArray(), java.nio.charset.StandardCharsets.UTF_8).trim();
        } catch (IOException exception) {
            throw new IllegalStateException("Missing login script", exception);
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setBackgroundColor(Color.rgb(21, 54, 85));
        toolbar.addView(button("Open tracker", () -> {
            if (prefs.getString("phone", "").isEmpty()) {
                settings(true);
                return;
            }
            if (SystemClock.elapsedRealtime() - requestAt < 30_000) {
                status.setText("Wait 30 seconds before requesting another code.");
                return;
            }
            resetAndOpen();
        }));
        toolbar.addView(button("Use code", this::enterCode));
        toolbar.addView(button("Settings", () -> settings(false)));
        layout.addView(toolbar);
        status = new TextView(this);
        status.setPadding(16, 8, 16, 8);
        status.setText("Opening GeoTrack…");
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        layout.addView(status);

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setSupportMultipleWindows(false);
        CookieManager.getInstance().setAcceptCookie(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return request.isForMainFrame() && !trusted(request.getUrl());
            }

            @Override public void onPageFinished(WebView view, String url) {
                if (!trusted(Uri.parse(url))) return;
                CookieManager.getInstance().flush();
                inspectPage();
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest request,
                    android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) status.setText("Could not load GeoTrack. Try Open tracker.");
            }
        });
        layout.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(layout);

        IntentFilter filter = new IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(smsReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(smsReceiver, filter);
        }
        if (prefs.getString("phone", "").isEmpty()) settings(true);
        web.loadUrl(HOME);
    }

    private void resetAndOpen() {
        pendingCode = null;
        autoRequest = true;
        status.setText("Opening GeoTrack…");
        web.loadUrl(HOME);
    }

    private void inspectPage() {
        runScript("", "", "inspect", result -> {
            switch (result) {
                case "\"login\"":
                    String phone = prefs.getString("phone", "");
                    if (phone.isEmpty() || !autoRequest) {
                        status.setText(phone.isEmpty() ? "Set your phone number to automate login."
                                : "Use the page to retry, or choose Open tracker.");
                        return;
                    }
                    autoRequest = false;
                    requestAt = SystemClock.elapsedRealtime();
                    status.setText("Requesting a GeoTrack text…");
                    runScript(phone, "", "request", sent -> {
                        if (!"\"requested\"".equals(sent)) status.setText("Use the GeoTrack login form to retry.");
                    });
                    break;
                case "\"verification\"":
                    status.setText("Waiting for the SMS. You can also enter the code on the page.");
                    if (pendingCode != null) applyCode();
                    break;
                default:
                    status.setText("GeoTrack");
            }
        });
    }

    private void applyCode() {
        String code = pendingCode;
        if (code == null) return;
        runScript("", code, "verify", result -> {
            if ("\"submitted\"".equals(result)) {
                pendingCode = null;
                requestAt = -SMS_WINDOW_MS;
            } else {
                status.setText("Code available. Use the code field on the GeoTrack page if needed.");
            }
        });
    }

    private void runScript(String phone, String code, String action,
            android.webkit.ValueCallback<String> callback) {
        String url = web.getUrl();
        if (url == null || !trusted(Uri.parse(url))) return;
        web.evaluateJavascript(script + "(" + JSONObject.quote(phone) + "," +
                JSONObject.quote(code) + "," + JSONObject.quote(action) + ")", callback);
    }

    private void enterCode() {
        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setSingleLine(true);
        if (pendingCode != null) field.setText(pendingCode);
        new AlertDialog.Builder(this).setTitle("GeoTrack verification code")
                .setMessage("Enter or paste the code from your text.")
                .setView(field).setNegativeButton("Cancel", null)
                .setPositiveButton("Submit", (dialog, which) -> {
                    String code = field.getText().toString().trim();
                    if (!CODE.matcher(code).matches()) {
                        status.setText("Enter the verification code in the GeoTrack page.");
                        return;
                    }
                    pendingCode = code;
                    applyCode();
                }).show();
    }

    private void settings(boolean firstRun) {
        LinearLayout fields = new LinearLayout(this);
        fields.setPadding(32, 0, 32, 0);
        fields.setOrientation(LinearLayout.VERTICAL);
        EditText phone = new EditText(this);
        phone.setHint("Registered phone number");
        phone.setInputType(InputType.TYPE_CLASS_PHONE);
        phone.setSingleLine(true);
        phone.setText(prefs.getString("phone", ""));
        fields.addView(phone);
        EditText sender = new EditText(this);
        sender.setHint("GeoTrack SMS sender (optional)");
        sender.setSingleLine(true);
        sender.setText(prefs.getString("sender", ""));
        fields.addView(sender);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("GeoTrack settings")
                .setMessage("Save your registered number. For automatic code entry, also enter the sender shown on a GeoTrack text. Android may ask for SMS access.")
                .setView(fields).setNegativeButton(firstRun ? "Use website" : "Cancel", null)
                .setPositiveButton("Save", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String number = phone.getText().toString().replaceAll("[^0-9]", "");
            if (number.length() == 11 && number.startsWith("1")) number = number.substring(1);
            if (number.length() != 10) {
                phone.setError("Enter a 10-digit US phone number.");
                return;
            }
            String from = normalizeSender(sender.getText().toString());
            prefs.edit().putString("phone", number).putString("sender", from).apply();
            dialog.dismiss();
            if (!from.isEmpty() && checkSelfPermission(Manifest.permission.RECEIVE_SMS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS}, 1);
            } else if (firstRun) {
                resetAndOpen();
            }
        }));
        dialog.show();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 1 && (results.length == 0 || results[0] != PackageManager.PERMISSION_GRANTED)) {
            Toast.makeText(this, "SMS access unavailable. Enter the code on the GeoTrack page.", Toast.LENGTH_LONG).show();
        }
        if (requestCode == 1 && SystemClock.elapsedRealtime() - requestAt >= SMS_WINDOW_MS) resetAndOpen();
    }

    private Button button(String title, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setAllCaps(false);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private static boolean trusted(Uri url) {
        return "https".equals(url.getScheme()) && HOST.equalsIgnoreCase(url.getHost()) &&
                (url.getPort() == -1 || url.getPort() == 443);
    }

    private static String normalizeSender(String value) {
        if (value == null) return "";
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.matches("[+0-9(). -]+")) {
            normalized = normalized.replaceAll("[^0-9]", "");
            if (normalized.length() == 11 && normalized.startsWith("1")) return normalized.substring(1);
        }
        return normalized;
    }

    @Override protected void onDestroy() {
        unregisterReceiver(smsReceiver);
        web.destroy();
        super.onDestroy();
    }
}
