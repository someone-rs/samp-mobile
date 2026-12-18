package com.sampmobile.launcher;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.joom.paranoid.Obfuscate;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

import pub.devrel.easypermissions.EasyPermissions;
import com.sampmobile.launcher.utils.GameDataDownloader;
import com.sampmobile.launcher.utils.GameDataImporter;
import com.sampmobile.launcher.utils.Logcat;
import com.sampmobile.launcher.utils.Utils;

/**
 * Portrait ShY splash: CHECKING FOR UPDATE, then either the main menu or the
 * GAME FILES DOWNLOAD offer when the game data pack is missing. Tapping
 * START DOWNLOAD switches the status line to DOWNLOAD files.zip with a real
 * progress bar, extracts the pack, and continues to the main menu.
 */
@Obfuscate
public class SplashActivity extends AppCompatActivity implements GLSurfaceView.Renderer, EasyPermissions.PermissionCallbacks {
    private static final int PERMISSION_REQUEST_CODE = 1337;

    private static String[] getRequiredPermissions() {
        if (Build.VERSION.SDK_INT <= 32) {
            return new String[]{
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.RECORD_AUDIO
            };
        }
        return new String[]{
                Manifest.permission.RECORD_AUDIO
        };
    }

    public IncomingHandler mInHandler;
    public Messenger mMessenger;
    public Messenger mService;
    private boolean mBound;
    private boolean mAppStarted = false;
    private final Handler mStartHandler = new Handler(Looper.getMainLooper());
    GLSurfaceView glSurfaceView;

    Logcat logcat;

    private TextView statusText;
    private TextView progressDetail;
    private ProgressBar progressBar;
    private View downloadCard;
    private TextView downloadCardDetail;
    private TextView btnStartDownload;
    private final AtomicBoolean downloadCancelled = new AtomicBoolean(false);
    private volatile boolean downloading = false;

    private final ServiceConnection mConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(@NonNull ComponentName componentName, @NonNull IBinder service) {
            mService = new Messenger(service);
            checkUpdate();
        }

        @Override
        public void onServiceDisconnected(ComponentName componentName) {
            mService = null;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        getExternalFilesDir(null);
        getObbDir();
        getExternalMediaDirs();

        logcat = new Logcat(this);
        logcat.start();

        mInHandler = new IncomingHandler();
        mMessenger = new Messenger(mInHandler);

        glSurfaceView = findViewById(R.id.surface);
        glSurfaceView.setRenderer(this);

        statusText = findViewById(R.id.status_text);
        progressDetail = findViewById(R.id.progress_detail);
        progressBar = findViewById(R.id.progress_bar);
        downloadCard = findViewById(R.id.download_card);
        downloadCardDetail = findViewById(R.id.download_card_detail);
        btnStartDownload = findViewById(R.id.btn_start_download);
        btnStartDownload.setOnClickListener(v -> startDownload());

        ((TextView) findViewById(R.id.version_text)).setText("v" + BuildConfig.VERSION_NAME);

        String[] requiredPermissions = getRequiredPermissions();
        if (EasyPermissions.hasPermissions(this, requiredPermissions)) {
            startApp();
        } else {
            EasyPermissions.requestPermissions(this, "Please allow the permissions the app needs",
                    PERMISSION_REQUEST_CODE, requiredPermissions);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (glSurfaceView != null) {
            glSurfaceView.onPause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (glSurfaceView != null) {
            glSurfaceView.onResume();
        }
    }

    @Override
    protected void onDestroy() {
        mStartHandler.removeCallbacksAndMessages(null);
        downloadCancelled.set(true);
        super.onDestroy();
        if (mBound) {
            mBound = false;
            try {
                unbindService(mConnection);
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (logcat != null) {
            logcat.stop();
            logcat = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        EasyPermissions.onRequestPermissionsResult(requestCode, permissions, grantResults, this);
    }

    @Override
    public void onPermissionsGranted(int requestCode, @NonNull List<String> list) {
        if (requestCode == PERMISSION_REQUEST_CODE) {
            startApp();
        }
    }

    @Override
    public void onPermissionsDenied(int requestCode, @NonNull List<String> list) {
        if (requestCode == PERMISSION_REQUEST_CODE) {
            startApp();
        }
    }

    private boolean isGameDataReady() {
        return GameDataImporter.isGameDataReady(getExternalFilesDir(null));
    }

    private void startApp() {
        if (mAppStarted || isFinishing() || isDestroyed()) {
            return;
        }
        if (!Utils.isOnline(this)) {
            if (!isGameDataReady()) {
                showDownloadCard("No internet connection. Connect to download files.zip (635.6 MB).");
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("No internet connection!")
                    .setMessage("Please connect to the internet and try again.")
                    .setPositiveButton("Retry", (dialog, which) -> {
                        dialog.dismiss();
                        startApp();
                    }).setNegativeButton("Offline Mode", (dialog, which) -> {
                        if (isFinishing() || isDestroyed()) return;
                        new AlertDialog.Builder(this)
                                .setTitle(R.string.offline_mode)
                                .setMessage(R.string.offline_mode_confirm)
                                .setPositiveButton(R.string.yes, (dialog2, which2) -> {
                                    getSharedPreferences("samp_settings", Context.MODE_PRIVATE)
                                            .edit()
                                            .putBoolean("offline_mode", true)
                                            .commit();
                                    Utils.saveSettings(this);
                                    try {
                                        Intent intent = new Intent(this, com.sampmobile.game.SAMP.class);
                                        intent.putExtra("extra_check", "sampmobile1337");
                                        startActivity(intent);
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                })
                                .setNegativeButton(R.string.no, (dialog2, which2) -> {
                                    dialog2.dismiss();
                                    startApp();
                                })
                                .setCancelable(false)
                                .show();
                    }).setCancelable(false).show();
            return;
        }

        mAppStarted = true;
        getSharedPreferences("samp_settings", Context.MODE_PRIVATE).edit().putString("files_type", "full").apply();
        mStartHandler.postDelayed(() -> {
            if (isFinishing() || isDestroyed() || mBound) return;
            mBound = bindService(new Intent(this, UpdateService.class), mConnection, Context.BIND_AUTO_CREATE);
        }, 1800);
    }

    private void startMain() {
        if (!isFinishing()) {
            try {
                Intent intent = new Intent(SplashActivity.this, MainActivity.class);
                intent.putExtra("extra_check", "sampmobile1337");
                startActivity(intent);
                finish();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    /** Data pack missing: offer the download, exactly like the Figma card. */
    private void showDownloadCard(String detail) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            statusText.setText("CHECKING FOR UPDATE");
            progressDetail.setText("");
            progressBar.setIndeterminate(true);
            if (detail != null && !detail.isEmpty()) {
                downloadCardDetail.setText(detail);
            }
            downloadCard.setVisibility(View.VISIBLE);
        });
    }

    private void startDownload() {
        if (downloading) return;
        if (!Utils.isOnline(this)) {
            Toast.makeText(this, R.string.no_internet, Toast.LENGTH_LONG).show();
            return;
        }
        downloading = true;
        downloadCancelled.set(false);
        downloadCard.setVisibility(View.GONE);
        statusText.setText("DOWNLOAD " + GameDataDownloader.FILE_NAME);
        progressDetail.setText("");
        progressBar.setIndeterminate(true);
        progressBar.setProgress(0);

        Thread worker = new Thread(() -> {
            try {
                GameDataImporter.ImportResult result = GameDataDownloader.downloadAndExtract(
                        this,
                        new GameDataDownloader.Listener() {
                            @Override
                            public void onPhase(String phase) {
                                runOnUiThread(() -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    statusText.setText(phase);
                                    progressDetail.setText("");
                                    progressBar.setIndeterminate(true);
                                });
                            }

                            @Override
                            public void onProgress(int percent, String detail) {
                                runOnUiThread(() -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    if (percent >= 0) {
                                        progressBar.setIndeterminate(false);
                                        progressBar.setProgress(percent);
                                    }
                                    progressDetail.setText(detail != null ? detail : "");
                                });
                            }
                        },
                        downloadCancelled);

                runOnUiThread(() -> {
                    downloading = false;
                    if (isFinishing() || isDestroyed()) return;
                    if (result.ready) {
                        statusText.setText("DOWNLOAD COMPLETE");
                        progressDetail.setText(result.extractedFiles + " files extracted");
                        progressBar.setIndeterminate(false);
                        progressBar.setProgress(100);
                        mStartHandler.postDelayed(this::startMain, 700);
                    } else {
                        statusText.setText("DOWNLOAD INCOMPLETE");
                        btnStartDownload.setText("RETRY DOWNLOAD");
                        showDownloadCard("files.zip was extracted but core files are still missing: "
                                + String.join(", ", result.missingCoreFiles));
                    }
                });
            } catch (Exception e) {
                Log.e("SplashActivity", "Game data download failed", e);
                runOnUiThread(() -> {
                    downloading = false;
                    if (isFinishing() || isDestroyed()) return;
                    statusText.setText("DOWNLOAD FAILED");
                    btnStartDownload.setText("RETRY DOWNLOAD");
                    String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                    showDownloadCard(msg + "\nTap retry to continue the download.");
                });
            }
        }, "GameDataDownloader");
        worker.start();
    }

    @Override
    public void onSurfaceCreated(GL10 gl10, EGLConfig eglConfig) {
        String renderer = gl10.glGetString(gl10.GL_RENDERER);
        Log.i("SplashActivity", "Renderer: " + renderer);

        String extensions = gl10.glGetString(gl10.GL_EXTENSIONS);
        Log.i("SplashActivity", "Extensions: " + extensions);
        if (extensions == null) {
            extensions = "";
        }

        Utils.GPUType type;

        if (extensions.contains("GL_IMG_texture_compression_pvrtc")) {
            type = Utils.GPUType.PVR;
        } else if (extensions.contains("GL_EXT_texture_compression_dxt1") || extensions.contains("GL_EXT_texture_compression_s3tc") || extensions.contains("GL_AMD_compressed_ATC_texture")) {
            type = Utils.GPUType.DXT;
        } else {
            type = Utils.GPUType.ETC;
        }

        Utils.GPU_TYPE = type;
        Log.i("SplashActivity", "GPU_TYPE: " + Utils.GPU_TYPE.name());

        int error = gl10.glGetError();
        if (error != gl10.GL_NO_ERROR) {
            Log.e("SplashActivity", "OpenGL error: " + error);
        }

        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed() && glSurfaceView != null) {
                glSurfaceView.setVisibility(View.GONE);
            }
        });
    }

    @Override
    public void onSurfaceChanged(GL10 gl10, int i, int i1) {

    }

    @Override
    public void onDrawFrame(GL10 gl10) {

    }

    public void checkUpdate() {
        Message obtain = Message.obtain(null, 0);
        obtain.replyTo = mMessenger;

        try {
            if (mService != null) {
                mService.send(obtain);
            }
        } catch (RemoteException e) {
            e.printStackTrace();
        }
    }

    private class IncomingHandler extends Handler {
        @Override
        public void handleMessage(Message message) {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            int i = message.what;
            if (i == 4) {
                UpdateActivity.UpdateStatus updateStatus;
                try {
                    updateStatus = UpdateActivity.UpdateStatus.valueOf(message.getData().getString("status", ""));
                } catch (IllegalArgumentException e) {
                    return;
                }
                if (updateStatus == UpdateActivity.UpdateStatus.Undefined) {
                    Message obtain = Message.obtain(null, 5);
                    obtain.replyTo = mMessenger;
                    Messenger messenger = mService;
                    if (messenger == null) return;
                    try {
                        messenger.send(obtain);
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                } else if (updateStatus == UpdateActivity.UpdateStatus.CheckUpdate) {
                    Message obtain2 = Message.obtain(null, 4);
                    obtain2.replyTo = mMessenger;
                    Messenger messenger = mService;
                    if (messenger == null) return;
                    try {
                        messenger.send(obtain2);
                    } catch (RemoteException e2) {
                        e2.printStackTrace();
                    }
                }
            } else if (i == 5) {
                UpdateActivity.GameStatus gameStatus;
                try {
                    gameStatus = UpdateActivity.GameStatus.valueOf(message.getData().getString("status", ""));
                } catch (IllegalArgumentException e) {
                    return;
                }
                Log.i("SplashActivity", "gameStatus = " + gameStatus);

                if (isGameDataReady()) {
                    startMain();
                } else {
                    showDownloadCard(null);
                }
            }
        }
    }

    @Override
    public void onBackPressed() {
        quitApp();
    }

    private long quit_time = 0;

    public void quitApp() {
        if ((System.currentTimeMillis() - quit_time) > 2000) {
            Toast.makeText(this, R.string.press_again_quit, Toast.LENGTH_LONG).show();
            quit_time = System.currentTimeMillis();
        } else {
            downloadCancelled.set(true);
            finish();
        }
    }
}
