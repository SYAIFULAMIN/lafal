package com.syaifulamin.cerminbicara;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;

/** Menampilkan halaman web Cermin Bicara yang dibawa di dalam aplikasi. */
public class MainActivity extends Activity {
    // Alamat khusus Android untuk berkas lokal. Kamera di WebView hanya jalan di alamat https.
    private static final String HOST = "appassets.androidplatform.net";
    private static final int IZIN_KAMERA = 1, PILIH_VIDEO = 2;

    private WebView web;
    private PermissionRequest mintaKamera;
    private ValueCallback<Uri[]> hasilPilih;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout akar = new FrameLayout(this);
        akar.setBackgroundColor(getColor(R.color.latar));
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.latar));
        akar.addView(web);
        setContentView(akar);

        // Beri jarak dari bilah status, navigasi, dan papan ketik.
        akar.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in.consumeSystemWindowInsets();
        });

        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true); // riwayat skor
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false); // pratinjau kamera
        web.addJavascriptInterface(new Jembatan(), "CerminApp");
        web.setWebViewClient(new Berkas());
        web.setWebChromeClient(new Izin());
        web.loadUrl("https://" + HOST + "/index.html");
    }

    /** Melayani berkas dari dalam aplikasi, dan menolak semua alamat lain. */
    private class Berkas extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (!"https".equals(u.getScheme()) && !"http".equals(u.getScheme())) return null; // blob:, data:
            String p = u.getPath();
            if (HOST.equals(u.getHost()) && p != null && p.length() > 1) {
                try {
                    return new WebResourceResponse(jenis(p), p.matches(".*\\.(html|js)") ? "utf-8" : null, getAssets().open(p.substring(1)));
                } catch (IOException e) { /* jawab 404 di bawah */ }
            }
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            if (HOST.equals(r.getUrl().getHost())) return false;
            // Tautan luar (Threads, WhatsApp, Instagram, email) dibuka di aplikasinya
            buka(new Intent(Intent.ACTION_VIEW, r.getUrl()));
            return true;
        }
    }

    private static String jenis(String p) {
        if (p.endsWith(".html")) return "text/html";
        if (p.endsWith(".js")) return "text/javascript";
        if (p.endsWith(".wasm")) return "application/wasm";
        if (p.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }

    private class Izin extends WebChromeClient {
        @Override
        public void onPermissionRequest(PermissionRequest r) {
            if (!Arrays.asList(r.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                r.deny();
            } else if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                r.grant(new String[] {PermissionRequest.RESOURCE_VIDEO_CAPTURE});
            } else {
                mintaKamera = r;
                requestPermissions(new String[] {Manifest.permission.CAMERA}, IZIN_KAMERA);
            }
        }

        @Override
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
            if (hasilPilih != null) hasilPilih.onReceiveValue(null);
            hasilPilih = cb;
            Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*");
            try {
                startActivityForResult(i, PILIH_VIDEO);
            } catch (ActivityNotFoundException e) {
                hasilPilih = null;
                return false;
            }
            return true;
        }
    }

    @Override
    public void onRequestPermissionsResult(int kode, String[] izin, int[] hasil) {
        super.onRequestPermissionsResult(kode, izin, hasil);
        if (kode != IZIN_KAMERA || mintaKamera == null) return;
        if (hasil.length > 0 && hasil[0] == PackageManager.PERMISSION_GRANTED) mintaKamera.grant(new String[] {PermissionRequest.RESOURCE_VIDEO_CAPTURE});
        else mintaKamera.deny();
        mintaKamera = null;
    }

    @Override
    protected void onActivityResult(int kode, int hasil, Intent data) {
        super.onActivityResult(kode, hasil, data);
        if (kode != PILIH_VIDEO || hasilPilih == null) return;
        hasilPilih.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(hasil, data));
        hasilPilih = null;
    }

    /** Fungsi yang bisa dipanggil app.js lewat window.CerminApp. */
    private class Jembatan {
        /** Simpan gambar skor ke galeri. Bila ada teks, buka juga menu berbagi. */
        @JavascriptInterface
        public boolean gambar(String base64, String teks) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "skor-cermin-bicara-" + System.currentTimeMillis() + ".png");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Cermin Bicara");
            Uri u = null;
            try {
                u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (u == null) return false;
                try (OutputStream o = getContentResolver().openOutputStream(u)) {
                    if (o == null) throw new IOException("galeri tidak bisa ditulis");
                    o.write(Base64.decode(base64, Base64.DEFAULT));
                }
            } catch (IOException | RuntimeException e) {
                if (u != null) getContentResolver().delete(u, null, null);
                return false;
            }
            if (!teks.isEmpty()) {
                Intent i = new Intent(Intent.ACTION_SEND).setType("image/png")
                        .putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_TEXT, teks)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> buka(Intent.createChooser(i, null)));
            }
            return true;
        }

        /** Layar tidak mati selama kamera latihan menyala. */
        @JavascriptInterface
        public void layarNyala(boolean ya) {
            runOnUiThread(() -> {
                if (ya) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
    }

    private void buka(Intent i) {
        try { startActivity(i); } catch (ActivityNotFoundException e) { /* tidak ada aplikasi yang cocok */ }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        // Di halaman privasi fungsi kembali() tidak ada, jadi pakai riwayat halaman.
        web.evaluateJavascript("window.kembali ? kembali() : (history.back(), true)", r -> { if (!"true".equals(r)) finish(); });
    }

    @Override protected void onPause() { web.onPause(); super.onPause(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
}
