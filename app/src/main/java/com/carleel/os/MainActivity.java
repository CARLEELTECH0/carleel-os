package com.carleel.os;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;

public class MainActivity extends Activity {

    private static final int REQ_CAMERA = 1001;
    private WebView webView;
    private ServerSocket localServer;
    private volatile boolean serverRunning = false;
    private int serverPort = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        applyImmersiveMode();

        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        }

        startLocalAssetServer();

        webView = new WebView(this);
        webView.setBackgroundColor(0xFF000000);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setDatabaseEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        webView.addJavascriptInterface(new CarleelBridge(), "CarleelNative");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        request.grant(request.getResources());
                    }
                });
            }
        });

        setContentView(webView);

        if (serverPort > 0) {
            webView.loadUrl("http://127.0.0.1:" + serverPort + "/index.html");
        } else {
            webView.loadUrl("file:///android_asset/index.html");
        }
    }

    private void startLocalAssetServer() {
        try {
            localServer = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
            serverPort = localServer.getLocalPort();
            serverRunning = true;
            Thread t = new Thread(new Runnable() {
                @Override
                public void run() {
                    while (serverRunning) {
                        try {
                            final Socket client = localServer.accept();
                            handleClient(client);
                        } catch (IOException ignored) {
                            if (!serverRunning) break;
                        }
                    }
                }
            });
            t.setDaemon(true);
            t.start();
        } catch (IOException e) {
            serverPort = 0;
        }
    }

    private void handleClient(Socket client) {
        try {
            InputStream in = client.getInputStream();
            byte[] buf = new byte[1024];
            in.read(buf);

            byte[] html = readAsset("index.html");
            OutputStream out = client.getOutputStream();
            String header = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: text/html; charset=utf-8\r\n" +
                    "Content-Length: " + html.length + "\r\n" +
                    "Cache-Control: no-store\r\n" +
                    "Connection: close\r\n\r\n";
            out.write(header.getBytes("UTF-8"));
            out.write(html);
            out.flush();
            client.close();
        } catch (Exception ignored) {
            try { client.close(); } catch (Exception ignored2) {}
        }
    }

    private byte[] readAsset(String name) throws IOException {
        InputStream is = getAssets().open(name);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = is.read(chunk)) != -1) {
            baos.write(chunk, 0, n);
        }
        is.close();
        return baos.toByteArray();
    }

    private void applyImmersiveMode() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
        );
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveMode();
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null) {
            webView.evaluateJavascript("if(window.carleelBack){window.carleelBack();}", null);
        }
    }

    @Override
    protected void onDestroy() {
        serverRunning = false;
        if (localServer != null) {
            try { localServer.close(); } catch (IOException ignored) {}
        }
        super.onDestroy();
    }

    public class CarleelBridge {

        @JavascriptInterface
        public int getBatteryLevel() {
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent status = registerReceiver(null, filter);
            if (status == null) return 86;
            int level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            if (level < 0 || scale <= 0) return 86;
            return (int) ((level * 100f) / scale);
        }

        @JavascriptInterface
        public String getBatteryVoltage() {
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent status = registerReceiver(null, filter);
            if (status == null) return "4.02V";
            int mv = status.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4020);
            return String.format("%.2fV", mv / 1000.0f);
        }

        @JavascriptInterface
        public boolean isCharging() {
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent status = registerReceiver(null, filter);
            if (status == null) return false;
            int st = status.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            return st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
        }

        @JavascriptInterface
        public String getDeviceModel() {
            return Build.MODEL != null ? Build.MODEL : "SM-G935F";
        }

        @JavascriptInterface
        public String getConnectedUsbDevices() {
            try {
                UsbManager manager = (UsbManager) getSystemService(Context.USB_SERVICE);
                if (manager == null) return "[]";
                HashMap<String, UsbDevice> list = manager.getDeviceList();
                if (list == null || list.isEmpty()) return "[]";
                StringBuilder sb = new StringBuilder("[");
                boolean first = true;
                for (UsbDevice dev : list.values()) {
                    if (!first) sb.append(",");
                    first = false;
                    int vid = dev.getVendorId();
                    int pid = dev.getProductId();
                    String chip = identifyChip(vid, pid);
                    sb.append("{\"vid\":\"").append(String.format("0x%04X", vid))
                      .append("\",\"pid\":\"").append(String.format("0x%04X", pid))
                      .append("\",\"chip\":\"").append(chip)
                      .append("\",\"name\":\"").append(escape(dev.getDeviceName()))
                      .append("\"}");
                }
                sb.append("]");
                return sb.toString();
            } catch (Exception e) {
                return "[]";
            }
        }

        private String identifyChip(int vid, int pid) {
            if (vid == 0x303A) return "ESP32-S3";
            if (vid == 0x10C4 || vid == 0x1A86 || vid == 0x0403) return "ESP32";
            if (vid == 0x0483) return "STM32";
            if (vid == 0x2E8A) return "RP2040";
            if (vid == 0x2341) return "ARDUINO";
            return "USB-DEV";
        }

        private String escape(String s) {
            if (s == null) return "";
            return s.replace("\\", "\\\\").replace("\"", "\\\"");
        }

        @JavascriptInterface
        public void vibrate(int ms) {
            try {
                Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                if (v == null) return;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(ms);
                }
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public void openSystemSettings() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Intent i = new Intent(Settings.ACTION_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                }
            });
        }

        @JavascriptInterface
        public void requestCameraPermission() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
                    }
                }
            });
        }
    }
}
