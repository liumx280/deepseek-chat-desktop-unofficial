package com.liumx.deepseekchat;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.ViewGroup;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;

public class MainActivity extends Activity {

    private static final int REQ_FILE = 1001;
    private static final int REQ_AUDIO = 1002;
    private static final int REQ_CAMERA = 1003;

    private WebView web;
    private LocalServer server;
    private int port = 0;

    /** <input type=file> 的回调，必须在 onActivityResult 里消费掉 */
    private ValueCallback<Uri[]> fileCallback;
    /** 拍照时的输出文件与 content:// 地址 */
    private Uri cameraUri;
    private File cameraFile;
    /** 麦克风权限授予后要回复给网页的 PermissionRequest */
    private PermissionRequest pendingAudioRequest;
    /** 本次拍照是否由网页的 JS 桥发起（结果要转成 dataURL 回传，而不是走 fileCallback） */
    private boolean bridgePhoto = false;
    /** 调起相机失败时的原因，用于提示用户 */
    private String cameraError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadsImagesAutomatically(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        // 必须开宽视口支持，否则 WebView 按 980px 布局，手机上会看到被裁掉的桌面版界面
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportMultipleWindows(false);
        web.setBackgroundColor(Color.WHITE);
        // 网页可以直接调原生相机，绕开 WebView 对 <input capture> 的不可靠支持
        web.addJavascriptInterface(new CameraBridge(), "DSPhoto");
        web.setWebChromeClient(new WebChromeClient() {
            /** 选择文件 / 拍照：WebView 默认返回 false，认领后 <input type=file> 才会弹出系统选择器 */
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }
                fileCallback = callback;

                // <input capture> 在 WebView 里不会自动调起相机：必须自己发 ACTION_IMAGE_CAPTURE，
                // 否则系统只会给一个普通文件选择器，用户点「拍照」看到的却是相册。
                if (params.isCaptureEnabled() && openCamera()) {
                    return true;
                }
                Intent intent = null;
                try {
                    intent = params.createIntent();
                } catch (Exception ignored) {
                    // createIntent 在部分定制的 accept 上会抛异常，退回通用选择器
                }
                if (intent == null) {
                    intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                }
                if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                Intent chooser = Intent.createChooser(intent, "选择文件");
                try {
                    startActivityForResult(chooser, REQ_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    Toast.makeText(MainActivity.this, "没有可用的文件选择器", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }

            /** 语音输入依赖 getUserMedia，WebView 默认拒绝所有请求，必须显式放行 */
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                boolean wantsAudio = false;
                for (String resource : request.getResources()) {
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) {
                        wantsAudio = true;
                    }
                }
                if (!wantsAudio) {
                    request.deny();
                    return;
                }
                if (hasAudioPermission()) {
                    request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                    return;
                }
                pendingAudioRequest = request;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
                } else {
                    request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                }
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("http://127.0.0.1:" + port)) return false;
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "无法打开链接", Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                return false;
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        try {
            server = new LocalServer(getAssets());
            port = server.start();
            web.loadUrl("http://127.0.0.1:" + port + "/");
        } catch (Exception e) {
            web.loadData(
                    "<meta name=\"viewport\" content=\"width=device-width\">" +
                            "<h3>启动失败</h3><p style=\"font-family:sans-serif\">" + e + "</p>",
                    "text/html; charset=utf-8", "utf-8");
        }
    }

    /** 调起系统相机，把照片写进 FilesProvider 暴露的 cache 文件里 */
    private boolean openCamera() {
        try {
            File dir = new File(getCacheDir(), "captures");
            if (!dir.exists() && !dir.mkdirs()) return false;
            cameraFile = new File(dir, "shot_" + System.currentTimeMillis() + ".jpg");
            cameraUri = FilesProvider.uriFor(cameraFile);
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
            // 部分相机的实现靠 ClipData 才拿得到写权限
            intent.setClipData(ClipData.newRawUri("output", cameraUri));
            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, REQ_CAMERA);
            return true;
        } catch (Exception e) {
            cameraError = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
            cameraUri = null;
            cameraFile = null;
            return false;
        }
    }

    /** 读成 data:image/jpeg;base64,... 交给网页 */
    private String toDataUrl(File file) {
        try {
            FileInputStream in = new FileInputStream(file);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
            return "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    private void notifyPhoto(String dataUrl) {
        try {
            String arg = dataUrl == null ? "null" : "\"" + dataUrl + "\"";
            web.evaluateJavascript("window.__dsPhotoCb && window.__dsPhotoCb(" + arg + ")", null);
        } catch (Exception ignored) {
        }
    }

    /** 暴露给网页的相机桥 */
    public class CameraBridge {
        @android.webkit.JavascriptInterface
        public boolean hasCamera() {
            return getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY);
        }

        @android.webkit.JavascriptInterface
        public void takePhoto() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    bridgePhoto = true;
                    if (!openCamera()) {
                        bridgePhoto = false;
                        notifyPhoto(null);
                        String tip = cameraError != null ? "无法打开相机：" + cameraError : "没有可用的相机应用";
                        cameraError = null;
                        Toast.makeText(MainActivity.this, tip, Toast.LENGTH_LONG).show();
                    }
                }
            });
        }
    }

    private boolean hasAudioPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_CAMERA) {
            if (bridgePhoto) {
                bridgePhoto = false;
                String dataUrl = null;
                if (resultCode == RESULT_OK && cameraFile != null && cameraFile.length() > 0) {
                    dataUrl = toDataUrl(cameraFile);
                }
                notifyPhoto(dataUrl);
                cameraUri = null;
                cameraFile = null;
                return;
            }
            if (fileCallback != null) {
                Uri result = null;
                if (resultCode == RESULT_OK && cameraFile != null && cameraFile.length() > 0) {
                    result = cameraUri;
                }
                fileCallback.onReceiveValue(result == null ? null : new Uri[]{result});
                fileCallback = null;
            }
            cameraUri = null;
            cameraFile = null;
            return;
        }
        if (requestCode == REQ_FILE) {
            if (fileCallback != null) {
                Uri[] result = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                fileCallback.onReceiveValue(result);
                fileCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_AUDIO) {
            PermissionRequest request = pendingAudioRequest;
            pendingAudioRequest = null;
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (request != null) {
                if (granted) {
                    request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                } else {
                    request.deny();
                    Toast.makeText(this, "需要麦克风权限才能使用语音输入", Toast.LENGTH_SHORT).show();
                }
            }
            return;
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (server != null) server.stop();
        if (web != null) {
            web.loadUrl("about:blank");
            web.destroy();
        }
        super.onDestroy();
    }
}
