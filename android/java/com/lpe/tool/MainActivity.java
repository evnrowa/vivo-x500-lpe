package com.lpe.tool;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuRemoteProcess;

public class MainActivity extends Activity {

    private static final String PREFS = "lpe_tool";
    private static final String KEY_THEME = "theme_mode";
    private static final String KEY_KEEP_ON = "keep_on";
    private static final String KEY_EXEC_MODE = "exec_mode";
    private static final String KEY_STAGEC_SLOTS = "stagec_max_slots";
    private static final String KEY_LAST_BOOT = "last_run_boot";

    private static final String PKG_SHIZUKU = "moe.shizuku.privileged.api";
    private static final String PKG_KSU = "me.weishu.kernelsu";
    private static final String DIR = "/data/local/tmp";
    private static final String EXP_NAME = "2026143204_61821_A175";
    private static final String RUN_LOG = "lpe_run.log";
    private static final String RUN_SOCK = DIR + "/lpe.sock";
    private static final int ROOT_SERVER_PORT = 45679;
    private static final String LOG_TAG = "LPEUMH";

    private static final double MIN_UPTIME = 305.0;
    private static final int REQ_SHIZUKU_PERM = 1001;

    private static final String MD5_EXP = "ceda16e288b31908e5a0443793b8b7e2";
    private static final String MD5_KSUD = "35711fdcdf67ba12161fa070b30a0872";
    private static final String MD5_KO = "68cf863fcbdadd5a75c37284b8ca9131";
    private static final String MD5_MGR = "b3ad06ba1a5887d7434a9c69b6f7b07b";

    // Exact /proc/version of the supported kernel builds (15.29 and 16.5).
    private static final String KERNEL_RELEASE_LEGACY = "6.18.21-android17-5-g3977fbeb3462-abogki563184321-4k";
    private static final String KERNEL_RELEASE_CURRENT = "6.18.21-android17-5-g9e335051de51-abogki585429938-4k";
    private static final String KERNEL_RELEASES_TEXT = KERNEL_RELEASE_CURRENT;
    private static final String[] KERNEL_VERSIONS_FULL = {
            "Linux version 6.18.21-android17-5-g3977fbeb3462-abogki563184321-4k (kleaf@build-host) (Android (15323222, +pgo, +bolt, +lto, +mlgo, based on r584948c) clang version 22.0.1 (https://android.googlesource.com/toolchain/llvm-project 2d65e4108033380e6fe8e08b1f1826cd2bfb0c99), LLD 22.0.1 (/mnt/disks/build-disk/src/googleplex-android/llvm-r584948-release/out/llvm-project/llvm 2d65e4108033380e6fe8e08b1f1826cd2bfb0c99)) #1 SMP PREEMPT Sun Sep 20 12:38:44 UTC 2026",
            "Linux version 6.18.21-android17-5-g9e335051de51-abogki585429938-4k (kleaf@build-host) (Android (15323222, +pgo, +bolt, +lto, +mlgo, based on r584948c) clang version 22.0.1 (https://android.googlesource.com/toolchain/llvm-project 2d65e4108033380e6fe8e08b1f1826cd2bfb0c99), LLD 22.0.1 (/mnt/disks/build-disk/src/googleplex-android/llvm-r584948-release/out/llvm-project/llvm 2d65e4108033380e6fe8e08b1f1826cd2bfb0c99)) #1 SMP PREEMPT Tue Nov 17 10:54:11 UTC 2026",
    };


    private static final String PROBE_SCRIPT =
            "echo \"UID=$(id -u)\"\n"
            + "echo \"CTX=$(cat /proc/self/attr/current 2>/dev/null)\"\n"
            + "echo \"MODEL=$(getprop ro.product.model)\"\n"
            + "echo \"RELEASE=$(getprop ro.build.version.release)\"\n"
            + "echo \"SDK=$(getprop ro.build.version.sdk)\"\n"
            + "echo \"KERNEL=$(uname -r)\"\n"
            + "echo \"KVER=$(cat /proc/version 2>/dev/null)\"\n"
            + "echo \"UPTIME=$(cut -d' ' -f1 /proc/uptime 2>/dev/null)\"\n"
            + "echo \"ENFORCE=$(getenforce 2>/dev/null)\"\n"
            + "echo \"BOOTID=$(cat /proc/sys/kernel/random/boot_id 2>/dev/null)\"\n"
            + "echo \"KSU=$(grep -c '^kernelsu ' /proc/modules 2>/dev/null)\"\n"
            + "echo \"EXP=$(pidof " + EXP_NAME + " 2>/dev/null | tr ' ' ',')\"\n"
            + "echo \"SU=$(su -c id 2>/dev/null | head -1)\"\n"
            + "echo \"MGR=$(pm path me.weishu.kernelsu 2>/dev/null | head -1)\"\n"
            + "echo \"SHIZUKU_VER=$(dumpsys package moe.shizuku.privileged.api 2>/dev/null | grep versionName | head -1 | sed 's/.*versionName=//')\"\n"
            + "echo \"MD5_EXP=$(md5sum /data/local/tmp/" + EXP_NAME + " 2>/dev/null | cut -d' ' -f1)\"\n"
            + "echo \"MD5_KSUD=$(md5sum /data/local/tmp/ksud 2>/dev/null | cut -d' ' -f1)\"\n"
            + "echo \"MD5_KO=$(md5sum /data/local/tmp/kernelsu.ko 2>/dev/null | cut -d' ' -f1)\"\n"
            + "echo \"MGRMD5=$(md5sum /data/local/tmp/kernelsu_manager.apk 2>/dev/null | cut -d' ' -f1)\"\n"
            + "echo \"LOGDONE=$(grep -c 'lpe sequence done; pausing' " + DIR + "/" + RUN_LOG + " 2>/dev/null)\"\n"
            + "echo \"END_PROBE=1\"";

    private static final int LOG_INFO = 0;
    private static final int LOG_APP = 1;
    private static final int LOG_OK = 2;
    private static final int LOG_WARN = 3;
    private static final int LOG_ERR = 4;
    private static final int MAX_LOG = 1600;

    private static final int PAGE_MAIN = 0;
    private static final int PAGE_LOG = 1;
    private static final int PAGE_SETTINGS = 2;

    private enum Phase {
        INIT, NO_SHIZUKU, NO_PERMISSION, WAIT_UPTIME, READY, RUNNING, SUCCESS, FAILED, NEED_REBOOT, UNSUPPORTED
    }

    private static final class LogEntry {
        final String text;
        final int type;

        LogEntry(String text, int type) {
            this.text = text;
            this.type = type;
        }
    }

    private static final class Env {
        boolean probeOk = false;
        String probeError = "";
        String raw = "";
        String uid = "";
        String ctx = "";
        String model = "";
        String release = "";
        String sdk = "";
        String kernel = "";
        String kver = "";
        String enforce = "";
        String bootId = "";
        String su = "";
        String mgr = "";
        String shizukuVer = "";
        String expPid = "";
        String md5Exp = "";
        String md5Ksud = "";
        String md5Ko = "";
        String mgrMd5 = "";
        double uptime = 0;
        boolean ksu = false;
        boolean rootChannelOk = false;
        String rootCtx = "";
        int logDone = 0;
        int shizukuUid = -1;
        int apiVersion = -1;

        boolean kernelOk() {
            return KERNEL_RELEASE_CURRENT.equals(kernel);
        }

        boolean suOk() {
            return su != null && su.contains("uid=0(root)");
        }

        boolean expRunning() {
            return expPid != null && !expPid.isEmpty() && !"0".equals(expPid);
        }

        boolean payloadOk() {
            return MD5_EXP.equals(md5Exp) && MD5_KSUD.equals(md5Ksud) && MD5_KO.equals(md5Ko);
        }

        boolean mgrInstalled() {
            return mgr != null && !mgr.isEmpty();
        }

        boolean mgrApkOk() {
            return MD5_MGR.equals(mgrMd5);
        }

        static Env local() {
            Env e = new Env();
            e.model = Build.MODEL == null ? "" : Build.MODEL;
            e.release = Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE;
            e.sdk = String.valueOf(Build.VERSION.SDK_INT);
            String osv = System.getProperty("os.version");
            e.kernel = osv == null ? "" : osv;
            double up = 0;
            try {
                String uline = readTextQuietly("/proc/uptime").trim();
                int sp = uline.indexOf(' ');
                up = Double.parseDouble(sp > 0 ? uline.substring(0, sp) : uline);
            } catch (Throwable t) {
                up = android.os.SystemClock.elapsedRealtime() / 1000.0;
            }
            e.uptime = up;
            e.probeOk = false;
            return e;
        }

        private static double readLocalUptime() {
            FileInputStream in = null;
            try {
                in = new FileInputStream("/proc/uptime");
                byte[] b = new byte[64];
                int n = in.read(b);
                if (n <= 0) {
                    return 0;
                }
                String s = new String(b, 0, n, StandardCharsets.US_ASCII).trim();
                int sp = s.indexOf(' ');
                if (sp > 0) {
                    s = s.substring(0, sp);
                }
                return Double.parseDouble(s);
            } catch (Throwable t) {
                return 0;
            } finally {
                if (in != null) {
                    try {
                        in.close();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
    }

    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ArrayList<LogEntry> logEntries = new ArrayList<>();

    private boolean destroyed = false;
    private PowerManager.WakeLock wakeLock;
    private boolean flowRunning = false;
    private boolean probeInFlight = false;
    private int currentPage = PAGE_MAIN;
    private int secondaryAction = 0; // 1 refresh

    private Phase phase = Phase.INIT;
    private String phaseMessage = "正在检查 Shizuku 与设备环境…";
    private Env env = new Env();
    private double uptimeAtProbe = 0;
    private long uptimeAtProbeMs = 0;
    private String lastRunBoot = "";

    private volatile int flowStage = 0;
    private volatile String flowDetail = "";
    private volatile int flowPercent = 0;
    private volatile String flowStepTitle = "";
    private volatile int appRaceStage = 0;
    private volatile long lastProgressMs = 0;
    private volatile java.lang.Process tailProcess;
    private volatile boolean shizukuTailStop = false;
    private volatile ShizukuRemoteProcess shizukuTailProc;
    private Thread shizukuTailThread;
    private volatile File currentRunLogFile;
    private volatile boolean tailStop = false;
    private volatile String tailEndReason = null;
    private volatile CountDownLatch runTerminalLatch;
    private Thread tailThread;

    private Shizuku.OnBinderReceivedListener binderReceivedListener;
    private Shizuku.OnBinderDeadListener binderDeadListener;
    private Shizuku.OnRequestPermissionResultListener permissionResultListener;

    // Root & edge-to-edge inset targets
    private View rootContainer;
    private View mainHeader;
    private View mainFooter;
    private View logTopBar;
    private View logContainer;
    private View settingsTopBar;
    private View settingsContent;

    // Main page
    private AmbientBackdropView ambientBackdrop;
    private LinearLayout phasePill;
    private View phaseDot;
    private TextView phaseBadge;
    private TextView deviceMeta;
    private TextView statusTitle;
    private TextView statusDetail;
    private LinearProgressView progressStrip;
    private View liveLogBox;
    private TextView liveLogText;
    private TextView metaShizuku;
    private TextView metaKsu;
    private TextView metaUptime;
    private LinearLayout btnPrimary;
    private ImageView primaryIcon;
    private TextView primaryLabel;
    private LinearLayout btnContextAction;
    private ImageView contextActionIcon;
    private TextView contextActionLabel;
    private View btnOpenLog;
    private View btnOpenSettings;
    private TextView footerNote;

    // Log page
    private ImageView btnLogBack;
    private TextView logCount;
    private ScrollView logScroll;
    private TextView logText;
    private TextView btnCopyLog;
    private TextView btnClearLog;

    // Settings page
    private ImageView btnSettingsBack;
    private TextView btnThemeSystem;
    private TextView btnThemeLight;
    private TextView btnThemeDark;
    private Switch switchKeepOn;
    private View btnSettingsOpenKsu;
    private TextView btnMainModeApp;
    private TextView btnMainModeShizuku;
    private TextView btnSettingsModeApp;
    private TextView btnSettingsModeShizuku;
    private TextView modeHint;
    private TextView settingsModeAboutValue;
    private TextView btnSlots5;
    private TextView btnSlots8;
    private TextView btnSlots13;
    private TextView stageCSlotHint;

    private View[] pages = new View[3];

    private final Runnable uptimeTicker = new Runnable() {
        @Override
        public void run() {
            if (destroyed || phase != Phase.WAIT_UPTIME || flowRunning) {
                return;
            }
            double cur = currentUptime();
            if (cur >= MIN_UPTIME) {
                refreshState();
                return;
            }
            phaseMessage = "系统启动 " + (int) cur + " / " + (int) MIN_UPTIME + " 秒";
            updateUi();
            ui.postDelayed(this, 1000);
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences p = newBase.getSharedPreferences(PREFS, MODE_PRIVATE);
        int mode = p.getInt(KEY_THEME, 0);
        if (mode == 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                UiModeManager um = (UiModeManager) newBase.getSystemService(Context.UI_MODE_SERVICE);
                if (um != null) {
                    um.setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO);
                }
            } catch (Throwable ignored) {
            }
        }
        if (mode == 1 || mode == 2) {
            Configuration cfg = new Configuration(newBase.getResources().getConfiguration());
            cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                    | (mode == 2 ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
            super.attachBaseContext(newBase.createConfigurationContext(cfg));
        } else {
            super.attachBaseContext(newBase);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("page", currentPage);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        lastRunBoot = prefs.getString(KEY_LAST_BOOT, "");
        setContentView(R.layout.activity_main);

        bindViews();
        setupEdgeToEdge();
        showPageInternal(savedInstanceState != null ? savedInstanceState.getInt("page", PAGE_MAIN) : PAGE_MAIN, false);
        setupListeners();
        setupShizukuListeners();

        logText.setText("", TextView.BufferType.SPANNABLE);
        addLogEntry(new LogEntry("[app] LPE Tool 已启动", LOG_APP));

        updateThemeButtons();
        updateUi();
        refreshState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!destroyed && !flowRunning) {
            refreshState();
        }
    }

    @Override
    public void onBackPressed() {
        if (currentPage != PAGE_MAIN) {
            showPage(PAGE_MAIN);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        try {
            if (binderReceivedListener != null) {
                Shizuku.removeBinderReceivedListener(binderReceivedListener);
            }
            if (binderDeadListener != null) {
                Shizuku.removeBinderDeadListener(binderDeadListener);
            }
            if (permissionResultListener != null) {
                Shizuku.removeRequestPermissionResultListener(permissionResultListener);
            }
        } catch (Throwable ignored) {
        }
        stopLogTail();
        CountDownLatch latch = runTerminalLatch;
        if (latch != null) {
            tailEndReason = "destroyed";
            latch.countDown();
        }
        shizukuTailStop = true;
        if (shizukuTailProc != null) {
            try { shizukuTailProc.destroy(); } catch (Throwable ignored) {}
        }
        worker.shutdown();
        super.onDestroy();
    }

    private void bindViews() {
        rootContainer = findViewById(R.id.rootContainer);
        mainHeader = findViewById(R.id.mainHeader);
        mainFooter = findViewById(R.id.mainFooter);
        logTopBar = findViewById(R.id.logTopBar);
        logContainer = findViewById(R.id.logContainer);
        settingsTopBar = findViewById(R.id.settingsTopBar);
        settingsContent = findViewById(R.id.settingsContent);

        ambientBackdrop = findViewById(R.id.ambientBackdrop);
        phasePill = findViewById(R.id.phasePill);
        phaseDot = findViewById(R.id.phaseDot);
        phaseBadge = findViewById(R.id.phaseBadge);
        deviceMeta = findViewById(R.id.deviceMeta);
        statusTitle = findViewById(R.id.statusTitle);
        statusDetail = findViewById(R.id.statusDetail);
        progressStrip = findViewById(R.id.progressStrip);
        liveLogBox = findViewById(R.id.liveLogBox);
        liveLogText = findViewById(R.id.liveLogText);
        metaShizuku = findViewById(R.id.metaShizuku);
        metaKsu = findViewById(R.id.metaKsu);
        metaUptime = findViewById(R.id.metaUptime);
        btnPrimary = findViewById(R.id.btnPrimary);
        primaryIcon = findViewById(R.id.primaryIcon);
        primaryLabel = findViewById(R.id.primaryLabel);
        btnContextAction = findViewById(R.id.btnContextAction);
        contextActionIcon = findViewById(R.id.contextActionIcon);
        contextActionLabel = findViewById(R.id.contextActionLabel);
        btnOpenLog = findViewById(R.id.btnOpenLog);
        btnOpenSettings = findViewById(R.id.btnOpenSettings);
        footerNote = findViewById(R.id.footerNote);

        btnLogBack = findViewById(R.id.btnLogBack);
        logCount = findViewById(R.id.logCount);
        logScroll = findViewById(R.id.logScroll);
        logText = findViewById(R.id.logText);
        btnCopyLog = findViewById(R.id.btnCopyLog);
        btnClearLog = findViewById(R.id.btnClearLog);

        btnSettingsBack = findViewById(R.id.btnSettingsBack);
        btnThemeSystem = findViewById(R.id.btnThemeSystem);
        btnThemeLight = findViewById(R.id.btnThemeLight);
        btnThemeDark = findViewById(R.id.btnThemeDark);
        switchKeepOn = findViewById(R.id.switchKeepOn);
        btnSettingsOpenKsu = findViewById(R.id.btnSettingsOpenKsu);
        btnMainModeApp = findViewById(R.id.btnMainModeApp);
        btnMainModeShizuku = findViewById(R.id.btnMainModeShizuku);
        btnSettingsModeApp = findViewById(R.id.btnSettingsModeApp);
        btnSettingsModeShizuku = findViewById(R.id.btnSettingsModeShizuku);
        modeHint = findViewById(R.id.modeHint);
        settingsModeAboutValue = findViewById(R.id.settingsModeAboutValue);
        btnSlots5 = findViewById(R.id.btnSlots5);
        btnSlots8 = findViewById(R.id.btnSlots8);
        btnSlots13 = findViewById(R.id.btnSlots13);
        stageCSlotHint = findViewById(R.id.stageCSlotHint);


        pages[PAGE_MAIN] = findViewById(R.id.pageMain);
        pages[PAGE_LOG] = findViewById(R.id.pageLog);
        pages[PAGE_SETTINGS] = findViewById(R.id.pageSettings);
    }

    @SuppressWarnings("deprecation")
    private void setupEdgeToEdge() {
        boolean dark = isNightMode();
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (!dark) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);

        final int mainHeaderBaseTop = mainHeader.getPaddingTop();
        final int mainFooterBaseBottom = mainFooter.getPaddingBottom();
        final int logTopBase = logTopBar.getPaddingTop();
        final int logBottomBase = logContainer.getPaddingBottom();
        final int settingsTopBase = settingsTopBar.getPaddingTop();
        final int settingsBottomBase = settingsContent.getPaddingBottom();

        rootContainer.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = insets.getSystemWindowInsetTop();
                int bottom = insets.getSystemWindowInsetBottom();
                setPaddingTop(mainHeader, mainHeaderBaseTop + top);
                setPaddingBottom(mainFooter, mainFooterBaseBottom + bottom);
                setPaddingTop(logTopBar, logTopBase + top);
                setPaddingBottom(logContainer, logBottomBase + bottom);
                setPaddingTop(settingsTopBar, settingsTopBase + top);
                setPaddingBottom(settingsContent, settingsBottomBase + bottom);
                return insets;
            }
        });
        rootContainer.requestApplyInsets();
    }

    private static void setPaddingTop(View v, int top) {
        v.setPadding(v.getPaddingLeft(), top, v.getPaddingRight(), v.getPaddingBottom());
    }

    private static void setPaddingBottom(View v, int bottom) {
        v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bottom);
    }

    private boolean isNightMode() {
        int mask = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    private void showPage(int page) {
        showPageInternal(page, true);
    }

    private void showPageInternal(int page, boolean animate) {
        if (page < PAGE_MAIN || page > PAGE_SETTINGS) {
            page = PAGE_MAIN;
        }
        int prev = currentPage;
        currentPage = page;
        for (int i = 0; i < pages.length; i++) {
            View p = pages[i];
            p.animate().cancel();
            if (i == page) {
                p.setVisibility(View.VISIBLE);
                if (animate && prev != page) {
                    p.setAlpha(0f);
                    p.setTranslationY(dp(page == PAGE_MAIN ? -8 : 10));
                    p.animate()
                            .alpha(1f)
                            .translationY(0f)
                            .setDuration(170)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                } else {
                    p.setAlpha(1f);
                    p.setTranslationY(0f);
                }
            } else {
                p.setVisibility(View.GONE);
                p.setAlpha(1f);
                p.setTranslationY(0f);
            }
        }
        if (page == PAGE_LOG) {
            updateLogCount();
            logScroll.post(new Runnable() {
                @Override
                public void run() {
                    logScroll.fullScroll(View.FOCUS_DOWN);
                }
            });
        } else if (page == PAGE_MAIN) {
            updateUi();
        }
    }

    private void setupListeners() {
        btnPrimary.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onPrimaryClick();
            }
        });
        btnContextAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onSecondaryClick();
            }
        });
        liveLogBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(PAGE_LOG);
            }
        });
        btnOpenLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(PAGE_LOG);
            }
        });
        btnOpenSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(PAGE_SETTINGS);
            }
        });
        btnLogBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(PAGE_MAIN);
            }
        });
        btnSettingsBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(PAGE_MAIN);
            }
        });
        btnCopyLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyLogs();
            }
        });
        btnClearLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                clearLogs();
                addLogEntry(new LogEntry("[app] 日志显示已清空（不影响设备上的运行日志）", LOG_APP));
            }
        });
        btnThemeSystem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setThemeMode(0);
            }
        });
        btnThemeLight.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setThemeMode(1);
            }
        });
        btnThemeDark.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setThemeMode(2);
            }
        });
        switchKeepOn.setChecked(prefs.getBoolean(KEY_KEEP_ON, true));
        switchKeepOn.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                prefs.edit().putBoolean(KEY_KEEP_ON, isChecked).apply();
                if (flowRunning) {
                    setKeepScreenOn(true);
                }
            }
        });
        btnSettingsOpenKsu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openKsuManager();
            }
        });
        btnMainModeApp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setExecMode("app");
            }
        });
        btnMainModeShizuku.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setExecMode("shizuku");
            }
        });
        btnSettingsModeApp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setExecMode("app");
            }
        });
        btnSettingsModeShizuku.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setExecMode("shizuku");
            }
        });
        btnSlots5.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setStageCMaxSlots(5);
            }
        });
        btnSlots8.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setStageCMaxSlots(8);
            }
        });
        btnSlots13.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setStageCMaxSlots(13);
            }
        });
        updateExecModeButtons();
    }

    private void setupShizukuListeners() {
        ShizukuBridge.init();
        binderReceivedListener = new Shizuku.OnBinderReceivedListener() {
            @Override
            public void onBinderReceived() {
                if (destroyed) {
                    return;
                }
                log("Shizuku binder 已接收", LOG_OK);
                refreshState();
            }
        };
        binderDeadListener = new Shizuku.OnBinderDeadListener() {
            @Override
            public void onBinderDead() {
                if (destroyed) {
                    return;
                }
                log("Shizuku binder 已断开", LOG_WARN);
                refreshState();
            }
        };
        permissionResultListener = new Shizuku.OnRequestPermissionResultListener() {
            @Override
            public void onRequestPermissionResult(int requestCode, int grantResult) {
                if (destroyed) {
                    return;
                }
                boolean granted = grantResult == PackageManager.PERMISSION_GRANTED;
                log(granted ? "Shizuku 授权已通过" : "Shizuku 授权被拒绝（" + grantResult + "）",
                        granted ? LOG_OK : LOG_WARN);
                refreshState();
            }
        };
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener, ui);
        Shizuku.addBinderDeadListener(binderDeadListener, ui);
        Shizuku.addRequestPermissionResultListener(permissionResultListener, ui);
    }

    // ---------------------------------------------------------------------
    // State probing / phase selection
    // ---------------------------------------------------------------------

    private void refreshState() {
        if (destroyed || flowRunning || probeInFlight) {
            updateUi();
            return;
        }
        if (isShizukuMode()) {
            if (!ShizukuBridge.isBinderAlive()) {
                env = Env.local();
                env.enforce = readTextQuietly("/sys/fs/selinux/enforce").trim();
                phase = Phase.NO_SHIZUKU;
                phaseMessage = isPackageInstalled(PKG_SHIZUKU)
                        ? "Shizuku 服务未运行（可用右侧选择器切回 App 直提）"
                        : "未检测到 Shizuku（可用右侧选择器切回 App 直提）";
                stopUptimeTicker();
                updateUi();
                return;
            }
            if (!ShizukuBridge.hasPermission()) {
                env = Env.local();
                env.enforce = readTextQuietly("/sys/fs/selinux/enforce").trim();
                phase = Phase.NO_PERMISSION;
                phaseMessage = "请授予 Shizuku 权限，或用右侧选择器切回 App 直提";
                stopUptimeTicker();
                updateUi();
                return;
            }
        }
        probeInFlight = true;
        phase = Phase.INIT;
        phaseMessage = isShizukuMode() ? "正在检查 Shizuku 与设备环境…" : "正在检查设备与应用域环境…";
        stopUptimeTicker();
        updateUi();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final Env e = probeEnv();
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        probeInFlight = false;
                        if (destroyed || flowRunning) {
                            return;
                        }
                        applyEnv(e);
                    }
                });
            }
        });
    }

    private Env probeEnv() {
        if (isShizukuMode()) {
            return probeShizukuEnv();
        }
        return probeLocalEnv();
    }

    private Env probeLocalEnv() {
        Env e = new Env();
        try {
            e.model = Build.MODEL == null ? "" : Build.MODEL;
            e.release = Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE;
            e.sdk = String.valueOf(Build.VERSION.SDK_INT);
            try {
                e.kernel = android.system.Os.uname().release;
            } catch (Throwable t) {
                String osv = System.getProperty("os.version");
                e.kernel = osv == null ? "" : osv;
            }
            double up = 0;
            try {
                String uline = readTextQuietly("/proc/uptime").trim();
                int sp = uline.indexOf(' ');
                up = Double.parseDouble(sp > 0 ? uline.substring(0, sp) : uline);
            } catch (Throwable t) {
                up = android.os.SystemClock.elapsedRealtime() / 1000.0;
            }
            e.uptime = up;
            String bid = readTextQuietly("/proc/sys/kernel/random/boot_id").trim();
            if (bid.isEmpty()) {
                bid = readBootIdFallback(e.uptime);
            }
            e.bootId = bid;
            e.ctx = readTextQuietly("/proc/self/attr/current").trim();
            String enf = readTextQuietly("/sys/fs/selinux/enforce").trim();
            if (!enf.isEmpty()) {
                e.enforce = enf.startsWith("1") ? "Enforcing" : "Permissive";
            } else {
                e.enforce = "Enforcing";
            }
            e.expPid = findPayloadPid();
            File marker = new File(getFilesDir(), "umh_marker.txt");
            String mtxt = readTextQuietly(marker.getAbsolutePath());
            File runLog = new File(getFilesDir(), "lpe_run.log");
            String ltxt = readTextQuietly(runLog.getAbsolutePath());
            String lastBootPref = prefs.getString(KEY_LAST_BOOT, "");
            boolean markerThisBoot = !e.bootId.isEmpty() && e.bootId.equals(lastBootPref);
            e.logDone = markerThisBoot && (mtxt.contains("KSU_HELPER_DONE") || ltxt.contains("PAUSE_RETAIN")) ? 1 : 0;
            String modules = readTextQuietly("/proc/modules");
            e.ksu = modules.contains("kernelsu ") || (markerThisBoot && mtxt.contains("RESULT=KSU_LIVE"));
            String rootId = queryRootServer("id", 1000);
            if (rootId.contains("uid=0(root)") || rootId.contains("uid=0")) {
                e.rootChannelOk = true;
                e.su = rootId.trim();
                int ci = e.su.indexOf("context=");
                if (ci >= 0) {
                    e.rootCtx = e.su.substring(ci + 8).trim();
                    int sp = e.rootCtx.indexOf(' ');
                    if (sp > 0) e.rootCtx = e.rootCtx.substring(0, sp);
                }
            }
            e.mgr = getPackageManager().getLaunchIntentForPackage(PKG_KSU) != null ? "installed" : "";
            e.probeOk = true;
        } catch (Throwable t) {
            e.probeOk = false;
            e.probeError = "本地环境探测异常：" + t;
        }
        return e;
    }

    private static String readTextQuietly(String path) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(path);
            byte[] buf = new byte[8192];
            StringBuilder sb = new StringBuilder();
            int n;
            while ((n = in.read(buf)) > 0 && sb.length() < 65536) {
                for (int i = 0; i < n; i++) {
                    byte b = buf[i];
                    if (b != 0) sb.append((char) (b & 0xff));
                }
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        } finally {
            if (in != null) {
                try { in.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String readBootIdFallback(double uptimeSec) {
        String st = readTextQuietly("/proc/stat");
        for (String line : st.split("\n")) {
            if (line.startsWith("btime ")) {
                return "btime:" + line.substring(6).trim();
            }
        }
        long bootSec = (System.currentTimeMillis() - (long) (uptimeSec * 1000L)) / 1000L;
        return "bt:" + bootSec;
    }

    private String findPayloadPid() {
        File proc = new File("/proc");
        File[] dirs = proc.listFiles();
        if (dirs == null) return "";
        StringBuilder out = new StringBuilder();
        int self = android.os.Process.myPid();
        for (File d : dirs) {
            String n = d.getName();
            boolean num = true;
            for (int i = 0; i < n.length(); i++) {
                if (!Character.isDigit(n.charAt(i))) { num = false; break; }
            }
            if (!num) continue;
            int pid = Integer.parseInt(n);
            if (pid == self) continue;
            String cmd = readTextQuietly(new File(d, "cmdline").getAbsolutePath()).trim();
            if (cmd.startsWith(getApplicationInfo().nativeLibraryDir + "/libpayload.so")) {
                if (out.length() > 0) out.append(',');
                out.append(pid);
            }
        }
        return out.toString();
    }

    private static String queryRootServer(String cmd, int timeoutMs) {
        Socket s = new Socket();
        try {
            s.setSoTimeout(timeoutMs);
            s.connect(new InetSocketAddress("127.0.0.1", ROOT_SERVER_PORT), timeoutMs);
            OutputStream os = s.getOutputStream();
            os.write((cmd + "\n").getBytes(StandardCharsets.UTF_8));
            os.flush();
            StringBuilder sb = new StringBuilder();
            byte[] buf = new byte[2048];
            int n;
            while (sb.length() < 16384) {
                try {
                    n = s.getInputStream().read(buf);
                } catch (SocketTimeoutException te) {
                    break;
                }
                if (n <= 0) break;
                for (int i = 0; i < n; i++) sb.append((char) (buf[i] & 0xff));
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        } finally {
            try { s.close(); } catch (Throwable ignored) {}
        }
    }

    private Env probeShizukuEnv() {
        Env e = new Env();
        try {
            ShizukuBridge.Result r = ShizukuBridge.run(PROBE_SCRIPT, DIR, 30);
            e.raw = r.output == null ? "" : r.output;
            if (r.timedOut || e.raw.trim().isEmpty()) {
                e.probeError = r.timedOut ? "Shizuku 环境探测超时" : ("Shizuku 环境探测失败 rc=" + r.exitCode);
                e.probeOk = false;
                return e;
            }
            parseShizukuEnv(e, e.raw);
            e.shizukuUid = ShizukuBridge.serverUid();
            e.apiVersion = ShizukuBridge.apiVersion();
            String sctx = ShizukuBridge.seLinuxContext();
            if (sctx != null && !sctx.isEmpty()) {
                e.ctx = sctx;
            }
            e.rootChannelOk = e.suOk();
            e.probeOk = true;
        } catch (Throwable t) {
            e.probeError = "Shizuku 探测异常：" + t;
            e.probeOk = false;
        }
        return e;
    }

    private static void parseShizukuEnv(Env e, String out) {
        for (String line : out.split("\n")) {
            int idx = line.indexOf('=');
            if (idx <= 0) continue;
            String k = line.substring(0, idx).trim();
            String v = line.substring(idx + 1).trim();
            switch (k) {
                case "UID": e.uid = v; break;
                case "CTX": e.ctx = v; break;
                case "MODEL": e.model = v; break;
                case "RELEASE": e.release = v; break;
                case "SDK": e.sdk = v; break;
                case "KERNEL": e.kernel = v; break;
                case "KVER": e.kver = v; break;
                case "UPTIME":
                    try { e.uptime = Double.parseDouble(v); } catch (Throwable ignored) {}
                    break;
                case "ENFORCE": e.enforce = v; break;
                case "BOOTID": e.bootId = v; break;
                case "KSU":
                    try { e.ksu = Integer.parseInt(v) > 0; } catch (Throwable ignored) { e.ksu = "1".equals(v); }
                    break;
                case "EXP": e.expPid = v; break;
                case "SU": e.su = v; break;
                case "MGR": e.mgr = v; break;
                case "SHIZUKU_VER": e.shizukuVer = v; break;
                case "MD5_EXP": e.md5Exp = v; break;
                case "MD5_KSUD": e.md5Ksud = v; break;
                case "MD5_KO": e.md5Ko = v; break;
                case "MGRMD5": e.mgrMd5 = v; break;
                case "LOGDONE":
                    try { e.logDone = Integer.parseInt(v); } catch (Throwable ignored) {}
                    break;
                default: break;
            }
        }
    }

    private void applyEnv(Env e) {
        if (isShizukuMode()) {
            applyShizukuEnv(e);
            return;
        }
        env = e;
        uptimeAtProbe = e.uptime;
        uptimeAtProbeMs = SystemClock.elapsedRealtime();
        lastRunBoot = prefs.getString(KEY_LAST_BOOT, "");
        if (!e.probeOk) {
            phase = Phase.FAILED;
            phaseMessage = e.probeError;
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (!e.kernelOk()) {
            phase = Phase.UNSUPPORTED;
            phaseMessage = "仅支持内核 " + KERNEL_RELEASE_CURRENT;
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (e.ksu || (e.rootChannelOk && e.logDone > 0)) {
            phase = Phase.SUCCESS;
            phaseMessage = e.ksu ? "KernelSU LKM 已加载（Live）· Root 就绪" : "Root 服务已就绪（uid=0）";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (e.expRunning() && e.logDone == 0) {
            attachExistingRun();
            return;
        }
        if ((e.expRunning() && e.logDone > 0)
                || (!e.bootId.isEmpty() && e.bootId.equals(lastRunBoot))) {
            phase = Phase.NEED_REBOOT;
            phaseMessage = "本次开机已执行过 exploit，请重启手机";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (e.uptime < MIN_UPTIME) {
            phase = Phase.WAIT_UPTIME;
            phaseMessage = "系统启动 " + (int) e.uptime + " / " + (int) MIN_UPTIME + " 秒";
            startUptimeTicker();
            updateUi();
            return;
        }
        phase = Phase.READY;
        phaseMessage = "应用域直提已就绪（无需 Shizuku）";
        stopUptimeTicker();
        updateUi();
    }

    private void applyShizukuEnv(Env e) {
        env = e;
        uptimeAtProbe = e.uptime;
        uptimeAtProbeMs = SystemClock.elapsedRealtime();
        lastRunBoot = prefs.getString(KEY_LAST_BOOT, "");
        if (!e.probeOk) {
            phase = Phase.FAILED;
            phaseMessage = e.probeError;
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (e.ksu) {
            phase = Phase.SUCCESS;
            phaseMessage = e.suOk() ? "KernelSU LKM 已加载（Live）· su 可用" : "KernelSU LKM 已加载（Live）";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (!KERNEL_RELEASE_CURRENT.equals(e.kernel) && !KERNEL_RELEASE_LEGACY.equals(e.kernel)) {
            phase = Phase.UNSUPPORTED;
            phaseMessage = "不支持的内核构建（" + e.kernel + "）";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (e.expRunning() && e.logDone == 0) {
            flowRunning = true;
            flowStage = 3;
            flowDetail = "检测到正在运行的 Shizuku exploit，重新接入日志…";
            phase = Phase.RUNNING;
            phaseMessage = flowDetail;
            runTerminalLatch = new CountDownLatch(1);
            setKeepScreenOn(true);
            setWakeLock(true);
            updateUi();
            worker.execute(new Runnable() {
                @Override
                public void run() {
                    attachShizukuTailAndMonitor(600);
                }
            });
            return;
        }
        if ((e.expRunning() && e.logDone > 0)
                || (!e.bootId.isEmpty() && e.bootId.equals(lastRunBoot))) {
            phase = Phase.NEED_REBOOT;
            phaseMessage = "本次开机已执行过 exploit，请重启手机";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (e.uptime < MIN_UPTIME) {
            phase = Phase.WAIT_UPTIME;
            phaseMessage = "系统启动 " + (int) e.uptime + " / " + (int) MIN_UPTIME + " 秒";
            startUptimeTicker();
            updateUi();
            return;
        }
        phase = Phase.READY;
        phaseMessage = "Shizuku 中转就绪（shell 域，更稳定）";
        stopUptimeTicker();
        updateUi();
    }

    private boolean isShizukuMode() {
        return prefs != null && "shizuku".equals(prefs.getString(KEY_EXEC_MODE, "app"));
    }

    private void setExecMode(String mode) {
        if (flowRunning) {
            toast("提权运行中，请勿切换执行方式");
            updateExecModeButtons();
            return;
        }
        String target = "shizuku".equals(mode) ? "shizuku" : "app";
        String cur = prefs.getString(KEY_EXEC_MODE, "app");
        prefs.edit().putString(KEY_EXEC_MODE, target).apply();
        updateExecModeButtons();
        if (!target.equals(cur)) {
            log(target.equals("shizuku")
                    ? "已切换执行方式：Shizuku（shell 域，更稳定）"
                    : "已切换执行方式：App 直提（免 Shizuku）", LOG_APP);
            refreshState();
        }
    }

    private void styleModeTab(TextView b, boolean sel) {
        if (b == null) return;
        b.setBackgroundResource(sel ? R.drawable.bg_segment_selected : R.drawable.bg_segment_unselected);
        b.setTextColor(c(sel ? R.color.on_primary_container : R.color.on_surface_variant));
        b.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void updateExecModeButtons() {
        if (btnMainModeApp == null || prefs == null) return;
        boolean sh = isShizukuMode();
        styleModeTab(btnMainModeApp, !sh);
        styleModeTab(btnMainModeShizuku, sh);
        styleModeTab(btnSettingsModeApp, !sh);
        styleModeTab(btnSettingsModeShizuku, sh);
        if (settingsModeAboutValue != null) {
            settingsModeAboutValue.setText(sh ? "Shizuku" : "App 直提");
        }
        if (modeHint != null) {
            modeHint.setText(sh ? "Shizuku 模式（shell 域）更稳定 · 需 Shizuku 运行并授权"
                    : "App 直提免 Shizuku · 右侧可切换至更稳定的 Shizuku");
        }
        int maxSlots = prefs.getInt(KEY_STAGEC_SLOTS, 8);
        if (maxSlots != 5 && maxSlots != 8 && maxSlots != 13) maxSlots = 8;
        styleModeTab(btnSlots5, maxSlots == 5);
        styleModeTab(btnSlots8, maxSlots == 8);
        styleModeTab(btnSlots13, maxSlots == 13);
        float sa = sh ? 0.45f : 1f;
        if (btnSlots5 != null) btnSlots5.setAlpha(sa);
        if (btnSlots8 != null) btnSlots8.setAlpha(sa);
        if (btnSlots13 != null) btnSlots13.setAlpha(sa);
        if (stageCSlotHint != null) {
            stageCSlotHint.setText(sh ? "仅 App 直提生效（当前已选 Shizuku，此项暂不参与）"
                    : "仅 App 直提生效 · 5 槽最快止损，8/13 槽多博机会");
        }
    }

    private void setStageCMaxSlots(int n) {
        if (flowRunning) {
            toast("提权运行中，请勿修改槽数");
            updateExecModeButtons();
            return;
        }
        prefs.edit().putInt(KEY_STAGEC_SLOTS, n).apply();
        updateExecModeButtons();
        log("Stage C 最大尝试槽数已设为 " + n + "（App 直提生效）", LOG_APP);
        if (isShizukuMode()) toast("已保存；该项仅在 App 直提模式下生效");
    }

    private void setProgress(int percent, String stepTitle, String detail) {
        if (phase == Phase.RUNNING && percent < flowPercent) {
            return;
        }
        flowPercent = Math.max(0, Math.min(100, percent));
        if (stepTitle != null && !stepTitle.isEmpty()) flowStepTitle = stepTitle;
        if (detail != null) flowDetail = detail;
        phaseMessage = flowDetail;
        lastProgressMs = SystemClock.elapsedRealtime();
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!destroyed && phase == Phase.RUNNING) {
                    updateUi();
                }
            }
        });
    }

    private static int parseIntAfter(String s, String key) {
        int i = s.indexOf(key);
        if (i < 0) return -1;
        i += key.length();
        int j = i;
        while (j < s.length() && s.charAt(j) >= '0' && s.charAt(j) <= '9') j++;
        if (j == i) return -1;
        try { return Integer.parseInt(s.substring(i, j)); } catch (Throwable t) { return -1; }
    }

    private void onAppProgressLine(String line, boolean fromHelper) {
        if (isShizukuMode() || !flowRunning || line == null) return;
        if (!fromHelper) {
            if (line.contains("=== STAGEA attempt")) {
                appRaceStage = 1;
                int st = parseIntAfter(line, "stage=");
                setProgress(8, "阶段 1/5 · 初始竞态准备",
                        "正在进行第 " + (st >= 0 ? st + 1 : 1) + " 组尝试…");
            } else if (line.contains("STAGEA_SUCCESS")) {
                appRaceStage = 2;
                setProgress(20, "阶段 2/5 · 解除系统限制",
                        "基础准备完成，开始解除限制…");
            } else if (line.contains("=== STAGEB WRITE slot=")) {
                appRaceStage = 2;
                int sl = parseIntAfter(line, "slot=");
                int tries = parseIntAfter(line, "try=");
                int budget = 8;
                int ti = line.indexOf("try=");
                if (ti >= 0) {
                    int slash = line.indexOf('/', ti + 4);
                    if (slash >= 0) {
                        try { budget = Integer.parseInt(line.substring(slash + 1).replaceAll("[^0-9].*$", "")); }
                        catch (Throwable ignored) {}
                    }
                }
                int pct = 21 + (budget > 0 && tries > 0 ? Math.min(12, ((tries - 1) * 12) / budget) : 0);
                setProgress(pct, "阶段 2/5 · 解除系统限制",
                        "正在进行第 " + (tries > 0 ? tries : 1) + "/" + budget + " 次尝试…");
            } else if (line.contains("RACE_WIN")) {
                if (appRaceStage == 3) {
                    setProgress(Math.max(flowPercent, 42), flowStepTitle,
                            "竞态已命中，正在准备触发…");
                } else if (appRaceStage == 2) {
                    setProgress(25, flowStepTitle, "竞态已命中，正在执行修改…");
                } else if (appRaceStage == 1) {
                    setProgress(12, flowStepTitle, "竞态已命中，正在读取地址…");
                }
            } else if (line.contains("STAGEB_SAFE_MISS")) {
                int sl = parseIntAfter(line, "slot=");
                setProgress(flowPercent, "阶段 2/5 · 解除系统限制",
                        "第 " + (sl + 1) + " 个槽位未生效，自动重试…");
            } else if (line.contains("STAGEB_TRIGGERED")) {
                appRaceStage = 3;
                setProgress(35, "阶段 3/5 · 启动提权服务",
                        "系统限制已解除，开始启动提权服务…");
            } else if (line.contains("=== STAGEC UMH slot=")) {
                appRaceStage = 3;
                int tries = parseIntAfter(line, "try=");
                int budget = 8;
                int ti = line.indexOf("try=");
                if (ti >= 0) {
                    int slash = line.indexOf('/', ti + 4);
                    if (slash >= 0) {
                        try { budget = Integer.parseInt(line.substring(slash + 1).replaceAll("[^0-9].*$", "")); }
                        catch (Throwable ignored) {}
                    }
                }
                int pct = 37 + (budget > 0 && tries > 0 ? Math.min(17, ((tries - 1) * 17) / budget) : 0);
                setProgress(pct, "阶段 3/5 · 启动提权服务",
                        "正在进行第 " + tries + "/" + budget + " 次尝试…");
            } else if (line.contains("STAGEC_SAFE_MISS")) {
                setProgress(flowPercent, "阶段 3/5 · 启动提权服务",
                        "本次未生效，正在自动重试…");
            } else if (line.contains("STAGEC_POOL_RESET")) {
                setProgress(flowPercent, flowStepTitle,
                        "正在清理临时资源，准备下一次尝试…");
            } else if (line.contains("STAGEC_TRIGGERED")) {
                appRaceStage = 4;
                setProgress(56, "阶段 4/5 · 准备模块环境", "提权服务已触发，正在初始化…");
            } else if (line.contains("UAR_STAGEC_SETTLED")) {
                setProgress(64, flowStepTitle, "临时资源已清理，开始等待环境稳定…");
            }
        }
        if (line.contains("RESULT=ROOT_UID0")) {
            setProgress(60, "阶段 4/5 · 准备模块环境", "已获得最高权限，准备加载模块环境…");
        } else if (line.contains("XW_WAIT_SETTLED_FILE")) {
            setProgress(62, flowStepTitle, "正在等待前序步骤收尾…");
        } else if (line.contains("XW_SETTLED_FILE")) {
            setProgress(65, flowStepTitle, "正在等待系统状态稳定（约 20 秒）…");
        } else if (line.contains("XW_SETTLE_DONE")) {
            setProgress(69, flowStepTitle, "环境已稳定，开始准备内核写入…");
        } else if (line.contains("XW_BEGIN")) {
            setProgress(71, "阶段 4/5 · 准备模块环境", "正在写入必要的加载配置…");
        } else if (line.contains("hd load_module: pre_handler after=0")) {
            setProgress(75, "阶段 4/5 · 准备模块环境", "关键配置已写入，正在继续处理…");
        } else if (line.contains("XW nb after") && line.contains("nb_ok=1")) {
            setProgress(81, "阶段 4/5 · 准备模块环境", "模块加载通道已就绪，正在收尾…");
        } else if (line.contains("XW_ENABLERS_DONE")) {
            setProgress(86, "阶段 5/5 · 加载 KernelSU", "前置写入全部完成，开始加载模块…");
        } else if (line.contains("LATE_LOAD_BEGIN")) {
            setProgress(88, "阶段 5/5 · 加载 KernelSU", "正在准备加载 KernelSU…");
        } else if (line.contains("KALLSYMS_LIVE entries=")) {
            setProgress(90, "阶段 5/5 · 加载 KernelSU", "正在执行模块加载…");
        } else if (line.contains("LATE_LOAD_LIVE")) {
            setProgress(97, "阶段 5/5 · 加载 KernelSU", "模块已加载，正在确认状态…");
        } else if (line.contains("RESULT=KSU_LIVE")) {
            setProgress(99, "阶段 5/5 · 加载 KernelSU", "KernelSU 已确认正常，正在完成…");
        }
    }

    private void startUptimeTicker() {
        ui.removeCallbacks(uptimeTicker);
        ui.postDelayed(uptimeTicker, 1000);
    }

    private void stopUptimeTicker() {
        ui.removeCallbacks(uptimeTicker);
    }

    private double currentUptime() {
        if (uptimeAtProbeMs > 0) {
            return uptimeAtProbe + (SystemClock.elapsedRealtime() - uptimeAtProbeMs) / 1000.0;
        }
        return env.uptime;
    }

    // ---------------------------------------------------------------------
    // UI rendering
    // ---------------------------------------------------------------------

    private void renderPrimaryButton(int bgColor, int fgColor, int iconRes, String label, boolean clickable) {
        GradientDrawable body = new GradientDrawable();
        body.setShape(GradientDrawable.RECTANGLE);
        body.setCornerRadius(dp(20));
        body.setColor(bgColor);

        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setCornerRadius(dp(20));
        mask.setColor(0xFFFFFFFF);

        if (clickable) {
            RippleDrawable ripple = new RippleDrawable(
                    ColorStateList.valueOf(withAlpha(fgColor, 44)), body, mask);
            btnPrimary.setBackground(ripple);
        } else {
            btnPrimary.setBackground(body);
        }
        primaryIcon.setImageResource(iconRes);
        primaryIcon.setColorFilter(fgColor);
        primaryLabel.setText(label);
        primaryLabel.setTextColor(fgColor);
        btnPrimary.setClickable(clickable);
        btnPrimary.setFocusable(clickable);
        btnPrimary.setAlpha(clickable ? 1f : 0.78f);
    }

    private void renderPhasePill(int bgColor, int dotColor, int textColor, String text) {
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setCornerRadius(dp(100));
        pillBg.setColor(bgColor);
        phasePill.setBackground(pillBg);

        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(dotColor);
        phaseDot.setBackground(dotBg);

        phaseBadge.setText(text);
        phaseBadge.setTextColor(textColor);
    }

    private String formatDeviceSummary() {
        String model = (env.model != null && !env.model.isEmpty()) ? env.model
                : (Build.MODEL == null ? "" : Build.MODEL);
        String release = (env.release != null && !env.release.isEmpty()) ? env.release
                : (Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE);
        String kernel = (env.kernel != null && !env.kernel.isEmpty()) ? env.kernel
                : System.getProperty("os.version", "");
        String shortKernel = shortenKernel(kernel);

        StringBuilder sb = new StringBuilder();
        if (!model.isEmpty()) {
            sb.append(model);
        }
        if (!release.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("Android ").append(release);
        }
        if (!shortKernel.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(shortKernel);
        }
        return sb.length() > 0 ? sb.toString() : "正在读取设备信息…";
    }

    private static String shortenKernel(String kernel) {
        if (kernel == null) {
            return "";
        }
        String k = kernel.trim();
        int idx = k.indexOf("-ab");
        if (idx > 0) {
            k = k.substring(0, idx);
        }
        idx = k.indexOf("-g");
        if (idx > 10) {
            k = k.substring(0, idx);
        }
        if (k.length() > 28) {
            k = k.substring(0, 28) + "…";
        }
        return k;
    }

    private void updateUi() {
        if (destroyed || statusTitle == null) {
            return;
        }
        deviceMeta.setText(formatDeviceSummary());

        int btnBg;
        int btnFg;
        int btnIcon;
        String btnText;
        boolean actionable = false;

        int pillBg;
        int pillDot;
        int pillFg;
        String badgeText;

        int ambientColor;
        String title;
        String detail;

        boolean showProgress = false;
        float progressFraction = 0f;
        boolean progressIndet = false;
        int progressColor = c(R.color.primary);

        boolean showLiveLog = false;

        switch (phase) {
            case NO_SHIZUKU:
                ambientColor = c(R.color.warning);
                pillBg = c(R.color.warning_container);
                pillDot = c(R.color.warning);
                pillFg = c(R.color.on_warning_container);
                badgeText = "未连接";
                title = "Shizuku 服务未运行";
                detail = phaseMessage;
                btnBg = c(R.color.warning_container);
                btnFg = c(R.color.on_warning_container);
                btnIcon = R.drawable.ic_open;
                btnText = "打开 Shizuku";
                actionable = true;
                break;
            case NO_PERMISSION:
                ambientColor = c(R.color.warning);
                pillBg = c(R.color.warning_container);
                pillDot = c(R.color.warning);
                pillFg = c(R.color.on_warning_container);
                badgeText = "待授权";
                title = "需要 Shizuku 权限";
                detail = phaseMessage;
                btnBg = c(R.color.primary);
                btnFg = c(R.color.on_primary);
                btnIcon = R.drawable.ic_shield;
                btnText = "授予 Shizuku 权限";
                actionable = true;
                break;
            case WAIT_UPTIME: {
                double cur = currentUptime();
                int remain = Math.max(1, (int) Math.ceil(MIN_UPTIME - cur));
                ambientColor = c(R.color.primary);
                pillBg = c(R.color.secondary_container);
                pillDot = c(R.color.primary);
                pillFg = c(R.color.on_secondary_container);
                badgeText = "等待中";
                title = "等待系统启动稳定";
                detail = "开机需满 " + (int) MIN_UPTIME + " 秒后执行，当前已运行 " + (int) cur + " 秒";
                btnBg = c(R.color.surface_container_high);
                btnFg = c(R.color.on_surface_variant);
                btnIcon = R.drawable.ic_hourglass;
                btnText = "等待就绪 · 剩余 " + remain + " 秒";
                showProgress = true;
                progressFraction = (float) Math.min(1f, cur / MIN_UPTIME);
                progressColor = c(R.color.primary);
                break;
            }
            case READY:
                ambientColor = c(R.color.primary);
                pillBg = c(R.color.primary_container);
                pillDot = c(R.color.primary);
                pillFg = c(R.color.on_primary_container);
                badgeText = "就绪";
                title = isShizukuMode() ? "环境就绪（Shizuku）" : "环境就绪";
                detail = isShizukuMode()
                        ? "Shizuku shell 域执行，加载 KernelSU 更稳定"
                        : "无需 Shizuku，直接在应用域内提权并加载 KernelSU";
                btnBg = c(R.color.primary);
                btnFg = c(R.color.on_primary);
                btnIcon = R.drawable.ic_bolt;
                btnText = "获取 Root 权限";
                actionable = true;
                break;
            case RUNNING:
                ambientColor = c(R.color.primary);
                pillBg = c(R.color.primary_container);
                pillDot = c(R.color.primary);
                pillFg = c(R.color.on_primary_container);
                badgeText = "提权中";
                title = (flowStepTitle == null || flowStepTitle.isEmpty())
                        ? (isShizukuMode() ? "正在通过 Shizuku 提权" : "正在提权并加载 KernelSU")
                        : flowStepTitle;
                String fd = (flowDetail == null || flowDetail.isEmpty()) ? "正在执行…" : flowDetail;
                detail = fd + "（" + Math.max(0, Math.min(100, flowPercent)) + "%）";
                btnBg = c(R.color.primary_container);
                btnFg = c(R.color.on_primary_container);
                btnIcon = R.drawable.ic_bolt;
                btnText = "正在提权，请勿退出…";
                showProgress = true;
                progressIndet = false;
                progressFraction = Math.max(0f, Math.min(1f, flowPercent / 100f));
                progressColor = c(R.color.primary);
                showLiveLog = true;
                break;
            case SUCCESS:
                ambientColor = c(R.color.success);
                pillBg = c(R.color.success_container);
                pillDot = c(R.color.success);
                pillFg = c(R.color.on_success_container);
                badgeText = env.ksu ? "KernelSU Live" : "已就绪";
                title = env.ksu ? "KernelSU Root 成功" : "Root 提权成功";
                detail = env.ksu
                        ? "KernelSU LKM 已加载（Live）· 终端执行 su -c id 获取 u:r:ksu:s0"
                        : "uid=0(root) · " + contextFromSu(env) + " · TCP " + ROOT_SERVER_PORT;
                btnBg = c(R.color.success);
                btnFg = c(R.color.on_success);
                btnIcon = R.drawable.ic_open;
                btnText = "查看 Root 日志与详情";
                actionable = true;
                break;
            case NEED_REBOOT:
                ambientColor = c(R.color.error);
                pillBg = c(R.color.error_container);
                pillDot = c(R.color.error);
                pillFg = c(R.color.on_error_container);
                badgeText = "需重启";
                title = "需要重启设备";
                detail = phaseMessage;
                btnBg = c(R.color.error_container);
                btnFg = c(R.color.on_error_container);
                btnIcon = R.drawable.ic_warning;
                btnText = "请重启设备后再试";
                showLiveLog = logEntries.size() > 1;
                break;
            case UNSUPPORTED:
                ambientColor = c(R.color.error);
                pillBg = c(R.color.error_container);
                pillDot = c(R.color.error);
                pillFg = c(R.color.on_error_container);
                badgeText = "不支持";
                title = "当前环境不受支持";
                detail = phaseMessage;
                btnBg = c(R.color.error_container);
                btnFg = c(R.color.on_error_container);
                btnIcon = R.drawable.ic_warning;
                btnText = "设备或内核不匹配";
                break;
            case FAILED:
                ambientColor = c(R.color.error);
                pillBg = c(R.color.error_container);
                pillDot = c(R.color.error);
                pillFg = c(R.color.on_error_container);
                badgeText = "异常";
                title = "执行未成功";
                detail = phaseMessage;
                btnBg = c(R.color.error_container);
                btnFg = c(R.color.on_error_container);
                btnIcon = R.drawable.ic_refresh;
                btnText = "重新检查环境";
                actionable = true;
                showLiveLog = logEntries.size() > 1;
                break;
            case INIT:
            default:
                ambientColor = c(R.color.primary);
                pillBg = c(R.color.surface_container);
                pillDot = c(R.color.on_surface_muted);
                pillFg = c(R.color.on_surface_variant);
                badgeText = "检查中";
                title = "正在检查环境";
                detail = "正在探测设备与内核状态（无需 Shizuku）…";
                btnBg = c(R.color.surface_container_high);
                btnFg = c(R.color.on_surface_variant);
                btnIcon = R.drawable.ic_refresh;
                btnText = "正在检查环境…";
                showProgress = true;
                progressIndet = true;
                progressColor = c(R.color.primary);
                break;
        }

        ambientBackdrop.setTint(ambientColor, isNightMode() ? 0.16f : 0.10f);
        renderPhasePill(pillBg, pillDot, pillFg, badgeText);
        statusTitle.setText(title);
        statusDetail.setText(detail == null ? "" : detail);

        if (showProgress) {
            progressStrip.setVisibility(View.VISIBLE);
            progressStrip.setState(
                    withAlpha(c(R.color.outline_variant), 130),
                    progressColor,
                    progressFraction,
                    progressIndet);
        } else {
            progressStrip.setVisibility(View.GONE);
        }

        if (showLiveLog) {
            liveLogBox.setVisibility(View.VISIBLE);
            updateLiveLogPreview();
        } else {
            liveLogBox.setVisibility(View.GONE);
        }

        updateTelemetryStrip();
        updateExecModeButtons();
        renderPrimaryButton(btnBg, btnFg, btnIcon, btnText, actionable);
        updateContextActionTile();
        footerNote.setText(phase == Phase.UNSUPPORTED
                ? "仅支持指定 6.18.21 内核构建 · Android 17"
                : "重启后需重新提权 · 提权后请保持驻留进程存活");
    }

    private void updateTelemetryStrip() {
        if (phase == Phase.INIT && !env.probeOk) {
            metaShizuku.setText("检查中");
            metaShizuku.setTextColor(c(R.color.on_surface_variant));
        } else {
            metaShizuku.setText(isShizukuMode() ? "Shizuku" : "App 直提");
            metaShizuku.setTextColor(c(R.color.on_surface));
        }

        if (phase == Phase.SUCCESS || env.rootChannelOk || env.ksu) {
            metaKsu.setText(env.ksu ? "KernelSU Live" : "uid=0 已就绪");
            metaKsu.setTextColor(c(R.color.success));
        } else if (phase == Phase.RUNNING) {
            metaKsu.setText("提权中");
            metaKsu.setTextColor(c(R.color.primary));
        } else {
            metaKsu.setText("未获取");
            metaKsu.setTextColor(c(R.color.on_surface_variant));
        }

        double cur = currentUptime();
        if (phase == Phase.WAIT_UPTIME) {
            metaUptime.setText((int) cur + " / " + (int) MIN_UPTIME + "s");
            metaUptime.setTextColor(c(R.color.primary));
        } else if (cur > 0) {
            metaUptime.setText(uptimeText(cur));
            metaUptime.setTextColor(c(R.color.on_surface));
        } else {
            metaUptime.setText("—");
            metaUptime.setTextColor(c(R.color.on_surface_variant));
        }
    }

    private void updateContextActionTile() {
        secondaryAction = 1;
        contextActionIcon.setImageResource(R.drawable.ic_refresh);
        contextActionLabel.setText("刷新");
        boolean enabled = (phase != Phase.RUNNING && phase != Phase.INIT);
        btnContextAction.setClickable(enabled);
        btnContextAction.setFocusable(enabled);
        btnContextAction.setAlpha(enabled ? 1f : 0.48f);
    }

    private void updateLiveLogPreview() {
        if (liveLogText == null || liveLogBox.getVisibility() != View.VISIBLE) {
            return;
        }
        int total = logEntries.size();
        if (total == 0) {
            liveLogText.setText("等待日志输出…");
            return;
        }
        int startIdx = Math.max(0, total - 5);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int i = startIdx; i < total; i++) {
            LogEntry e = logEntries.get(i);
            int s = sb.length();
            sb.append(e.text);
            int end = sb.length();
            sb.setSpan(new ForegroundColorSpan(c(colorForLogType(e.type))), s, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (i < total - 1) {
                sb.append('\n');
            }
        }
        liveLogText.setText(sb, TextView.BufferType.SPANNABLE);
    }

    private void updateLogCount() {
        if (logCount != null) {
            logCount.setText(logEntries.size() + " 条记录");
        }
    }

    // ---------------------------------------------------------------------
    // Actions
    // ---------------------------------------------------------------------

    private void onPrimaryClick() {
        switch (phase) {
            case NO_SHIZUKU:
                openShizuku();
                break;
            case NO_PERMISSION:
                requestShizukuPermission();
                break;
            case READY:
                startOneTapFlow();
                break;
            case SUCCESS:
                showPage(PAGE_LOG);
                break;
            case FAILED:
                refreshState();
                break;
            default:
                break;
        }
    }

    private void onSecondaryClick() {
        switch (secondaryAction) {
            case 1:
                refreshState();
                break;
            case 3:
                showPage(PAGE_LOG);
                break;
            default:
                break;
        }
    }

    private void requestShizukuPermission() {
        try {
            ShizukuBridge.requestPermission(REQ_SHIZUKU_PERM);
        } catch (Throwable t) {
            toast("请求 Shizuku 授权失败：" + t);
            log("请求 Shizuku 授权失败：" + t, LOG_ERR);
        }
    }

    private void openShizuku() {
        if (ShizukuBridge.isBinderAlive() && ShizukuBridge.hasPermission()) {
            worker.execute(new Runnable() {
                @Override
                public void run() {
                    ShizukuBridge.Result r = ShizukuBridge.run(
                            "am start -n " + PKG_SHIZUKU + "/moe.shizuku.manager.MainActivity", DIR, 30);
                    String out = r.output == null ? "" : r.output;
                    if (!(out.contains("Intent") && !out.contains("Error") && !out.contains("Exception"))) {
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                openShizukuIntent();
                            }
                        });
                    }
                }
            });
            return;
        }
        openShizukuIntent();
    }

    private void openShizukuIntent() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(PKG_SHIZUKU);
        if (launch != null) {
            try {
                startActivity(launch);
                return;
            } catch (Throwable t) {
                log("打开 Shizuku 失败：" + t, LOG_WARN);
            }
        }
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + PKG_SHIZUKU)));
            toast("Shizuku 可能已被停用，请在应用信息页启用");
        } catch (Throwable t) {
            toast("未检测到 Shizuku，请先安装并启用");
        }
    }

    private void openKsuManager() {
        if (ShizukuBridge.isBinderAlive() && ShizukuBridge.hasPermission()) {
            log("正在启用并打开 KernelSU 管理器…", LOG_APP);
            worker.execute(new Runnable() {
                @Override
                public void run() {
                    ShizukuBridge.Result r = ShizukuBridge.run(
                            "pm enable " + PKG_KSU + "; am start -n " + PKG_KSU + "/.ui.MainActivity",
                            DIR, 30);
                    String out = r.output == null ? "" : r.output;
                    if (!out.trim().isEmpty()) {
                        log("管理器：" + oneLine(out), LOG_APP);
                    }
                    boolean ok = out.contains("Intent") && !out.contains("Error")
                            && !out.contains("Exception");
                    if (!ok) {
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                launchKsuIntent();
                            }
                        });
                    }
                }
            });
        } else {
            launchKsuIntent();
        }
    }

    private void launchKsuIntent() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(PKG_KSU);
        if (launch == null) {
            launch = new Intent();
            launch.setClassName(PKG_KSU, "me.weishu.kernelsu.ui.MainActivity");
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        try {
            startActivity(launch);
        } catch (Throwable t) {
            toast("打开 KernelSU 管理器失败：" + t);
            log("打开 KernelSU 管理器失败：" + t, LOG_WARN);
        }
    }

    private void setThemeMode(int mode) {
        prefs.edit().putInt(KEY_THEME, mode).apply();
        if (mode == 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                UiModeManager um = (UiModeManager) getSystemService(Context.UI_MODE_SERVICE);
                if (um != null) {
                    um.setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO);
                }
            } catch (Throwable ignored) {
            }
        }
        recreate();
    }

    private void updateThemeButtons() {
        if (prefs == null) {
            return;
        }
        int mode = prefs.getInt(KEY_THEME, 0);
        TextView[] buttons = {btnThemeSystem, btnThemeLight, btnThemeDark};
        for (int i = 0; i < buttons.length; i++) {
            boolean sel = (mode == i);
            buttons[i].setBackgroundResource(sel ? R.drawable.bg_segment_selected : R.drawable.bg_segment_unselected);
            buttons[i].setTextColor(c(sel ? R.color.on_primary_container : R.color.on_surface_variant));
            buttons[i].setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void copyToClipboard(String label, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            toast("已复制到剪贴板");
        }
    }

    private void copyLogs() {
        if (logEntries.isEmpty()) {
            toast("暂无日志可复制");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (LogEntry e : logEntries) {
            sb.append(e.text).append('\n');
        }
        copyToClipboard("LPE Tool 日志", sb.toString());
    }

    private void clearLogs() {
        logEntries.clear();
        logText.setText("", TextView.BufferType.SPANNABLE);
        updateLogCount();
        updateLiveLogPreview();
    }

    // ---------------------------------------------------------------------
    // One-tap flow
    // ---------------------------------------------------------------------

    private void startOneTapFlow() {
        if (flowRunning || phase != Phase.READY) {
            return;
        }
        String m = Build.MODEL == null ? "" : Build.MODEL;
        if (!"V2608A".equals(m)) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("非实测机型提示")
                    .setMessage("当前机型为 " + (m.isEmpty() ? "未知" : m) + "（实测基准机型为 vivo X500 Pro V2608A）。\n\n本次仅因内核构建一致而允许尝试：GKI 内核偏移相同，但厂商防护模块若编译布局不同仍可能失败或触发内核 panic。是否继续？")
                    .setPositiveButton("继续尝试", new android.content.DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(android.content.DialogInterface dialog, int which) {
                            startOneTapFlowConfirmed();
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        startOneTapFlowConfirmed();
    }

    private void startOneTapFlowConfirmed() {
        if (flowRunning || phase != Phase.READY) {
            return;
        }
        if (isShizukuMode()) {
            startShizukuFlow();
            return;
        }
        flowRunning = true;
        flowStage = 1;
        flowPercent = 0;
        flowStepTitle = "准备阶段 · 环境校验";
        flowDetail = "正在校验环境…";
        appRaceStage = 0;
        lastProgressMs = SystemClock.elapsedRealtime();
        phase = Phase.RUNNING;
        phaseMessage = flowDetail;
        tailEndReason = null;
        runTerminalLatch = new CountDownLatch(1);
        clearLogs();
        log("开始应用域内一键 Root（免 Shizuku）", LOG_APP);
        log("起始身份：UID=" + android.os.Process.myUid()
                + " · ctx=" + readTextQuietly("/proc/self/attr/current").trim(), LOG_APP);
        lastRunBoot = prefs.getString(KEY_LAST_BOOT, "");
        setKeepScreenOn(true);
        setWakeLock(true);
        updateUi();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                runOneTap();
            }
        });
    }

    private void setFlowStage(int stage, String detail) {
        flowStage = stage;
        setProgress(flowPercent, flowStepTitle, detail);
    }

    private void setFlowDetailFromLog(String detail) {
        if (!flowRunning) return;
        setProgress(flowPercent, flowStepTitle, detail);
    }

    private void startShizukuFlow() {
        if (flowRunning || phase != Phase.READY) {
            return;
        }
        if (!ShizukuBridge.hasPermission()) {
            refreshState();
            return;
        }
        flowRunning = true;
        flowStage = 1;
        flowPercent = 0;
        flowStepTitle = "准备阶段 · Shizuku 环境校验";
        flowDetail = "正在校验环境…";
        lastProgressMs = SystemClock.elapsedRealtime();
        phase = Phase.RUNNING;
        phaseMessage = flowDetail;
        tailEndReason = null;
        runTerminalLatch = new CountDownLatch(1);
        clearLogs();
        log("开始 Shizuku（shell 域）一键 Root（更稳定的模式）", LOG_APP);
        log("Shizuku 服务 uid=" + ShizukuBridge.serverUid()
                + " · ctx=" + ShizukuBridge.seLinuxContext(), LOG_APP);
        lastRunBoot = prefs.getString(KEY_LAST_BOOT, "");
        setKeepScreenOn(true);
        setWakeLock(true);
        updateUi();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                runShizukuOneTap();
            }
        });
    }

    private void runShizukuOneTap() {
        boolean launchAttempted = false;
        try {
            setProgress(2, "准备阶段 · Shizuku 环境校验", "正在通过 Shizuku shell 校验权限、内核与开机标记…");
            Env e = probeShizukuEnv();
            if (!e.probeOk) {
                finishFlowFailure(e.probeError, false, false);
                return;
            }
            if (e.ksu) {
                log("KernelSU 已处于加载状态，无需重复执行", LOG_OK);
                flowRunning = false;
                applyRunSuccessUi(e);
                return;
            }
            if (!KERNEL_RELEASE_CURRENT.equals(e.kernel) && !KERNEL_RELEASE_LEGACY.equals(e.kernel)) {
                finishFlowFailure("不支持的内核构建（" + e.kernel + "）", false, true);
                return;
            }
            if (e.expRunning()) {
                finishFlowFailure("检测到已有 exploit 进程，不能重复执行", true, false);
                return;
            }
            String lr = prefs.getString(KEY_LAST_BOOT, "");
            if (!lr.isEmpty() && lr.equals(e.bootId)) {
                finishFlowFailure("本次开机已经执行过 exploit", true, false);
                return;
            }
            if (e.uptime < MIN_UPTIME) {
                finishFlowFailure("系统启动不足 305 秒，请稍后再试", false, false);
                return;
            }
            log("环境校验通过（shell uid=" + e.uid + "）：" + e.model + " · " + e.kernel, LOG_OK);

            setProgress(6, "准备阶段 · 部署 shell 载荷", "正在通过 Shizuku 上传 A175、ksud、kernelsu.ko 并校验 MD5…");
            ensureShizukuCorePayloads(e);
            log("核心载荷部署完成，MD5 校验通过", LOG_OK);

            setProgress(18, "Stage 1（1/4）· 建立内核读原语", "正在通过 setsid 启动 shell 域 A175 --exploit…");
            String launch = "cd " + DIR + " ; rm -f " + RUN_SOCK + " " + DIR + "/" + RUN_LOG + " 2>/dev/null ; "
                    + "setsid sh -c 'exec " + DIR + "/" + EXP_NAME + " --exploit > "
                    + DIR + "/" + RUN_LOG + " 2>&1' </dev/null >/dev/null 2>&1 &";
            lastRunBoot = e.bootId;
            prefs.edit().putString(KEY_LAST_BOOT, e.bootId).apply();
            launchAttempted = true;
            ShizukuBridge.Result lrRes = ShizukuBridge.run(launch, DIR, 20);
            if (lrRes.timedOut || lrRes.exitCode != 0) {
                log("启动命令返回 rc=" + lrRes.exitCode + " " + oneLine(lrRes.output), LOG_WARN);
            }
            String pid = "";
            for (int i = 0; i < 30; i++) {
                ShizukuBridge.Result pr = ShizukuBridge.run("pidof " + EXP_NAME, DIR, 10);
                pid = pr.output == null ? "" : pr.output.trim();
                if (!pid.isEmpty()) break;
                try { Thread.sleep(200); } catch (InterruptedException ignored) {}
            }
            if (pid.isEmpty()) {
                ShizukuBridge.Result chk = ShizukuBridge.run(
                        "[ -s " + DIR + "/" + RUN_LOG + " ] && echo NONEMPTY || echo EMPTY", DIR, 10);
                String st = chk.output == null ? "" : chk.output.trim();
                if (st.contains("NONEMPTY")) {
                    finishFlowFailure("exploit 启动后立即退出（详见 /data/local/tmp/" + RUN_LOG + "）", true, false);
                } else {
                    prefs.edit().remove(KEY_LAST_BOOT).apply();
                    lastRunBoot = "";
                    finishFlowFailure("exploit 未能启动：" + oneLine(lrRes.output), false, false);
                }
                return;
            }
            log("exploit 已启动：pid=" + pid + "（shell 域，setsid 驻留）", LOG_OK);
            setProgress(20, "Stage 1（1/4）· 建立内核读原语", "exploit 已启动（pid=" + pid + "），开始 Stage 1 竞态…");
            attachShizukuTailAndMonitor(480);
        } catch (Throwable t) {
            log("Shizuku 流程异常：" + t, LOG_ERR);
            finishFlowFailure("执行异常：" + t, launchAttempted, false);
        }
    }

    private void ensureShizukuCorePayloads(Env e) throws Exception {
        if (!MD5_EXP.equals(e.md5Exp)) {
            uploadShizukuAsset(EXP_NAME, DIR + "/" + EXP_NAME, MD5_EXP, "755", EXP_NAME);
        } else {
            log(EXP_NAME + " 已存在，MD5 校验通过", LOG_OK);
        }
        if (!MD5_KSUD.equals(e.md5Ksud)) {
            uploadShizukuAsset("ksud", DIR + "/ksud", MD5_KSUD, "755", "ksud");
        } else {
            log("ksud 已存在，MD5 校验通过", LOG_OK);
        }
        if (!MD5_KO.equals(e.md5Ko)) {
            uploadShizukuAsset("kernelsu.ko", DIR + "/kernelsu.ko", MD5_KO, "644", "kernelsu.ko");
        } else {
            log("kernelsu.ko 已存在，MD5 校验通过", LOG_OK);
        }
        ShizukuBridge.Result r = ShizukuBridge.run(
                "md5sum " + DIR + "/" + EXP_NAME + " " + DIR + "/ksud " + DIR + "/kernelsu.ko", DIR, 30);
        String out = r.output == null ? "" : r.output;
        if (!r.ok() || !out.contains(MD5_EXP) || !out.contains(MD5_KSUD) || !out.contains(MD5_KO)) {
            throw new IOException("核心载荷 MD5 复核失败 rc=" + r.exitCode + " " + oneLine(out));
        }
    }

    private void uploadShizukuAsset(String assetName, String remotePath, String expectedMd5,
                                    String mode, String label) throws Exception {
        log("写入 " + label + " → " + remotePath, LOG_APP);
        String tmp = remotePath + ".tmp";
        InputStream in = getAssets().open(assetName);
        ShizukuBridge.pumpAsset(in, tmp, DIR, 180);
        ShizukuBridge.Result r = ShizukuBridge.run(
                "sync; mv '" + tmp + "' '" + remotePath + "' && chmod " + mode + " '" + remotePath + "'",
                DIR, 30);
        if (!r.ok()) {
            throw new IOException(label + " 落盘失败 rc=" + r.exitCode + " " + oneLine(r.output));
        }
        ShizukuBridge.Result h = ShizukuBridge.run("md5sum '" + remotePath + "'", DIR, 30);
        String out = h.output == null ? "" : h.output;
        if (!out.contains(expectedMd5)) {
            throw new IOException(label + " MD5 不匹配：" + oneLine(out));
        }
        log("已写入 " + label, LOG_OK);
    }

    private volatile boolean shizukuTailFailFlag = false;

    private void startShizukuLogTail() {
        stopShizukuLogTail();
        shizukuTailStop = false;
        shizukuTailFailFlag = false;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                ShizukuRemoteProcess p = null;
                try {
                    if (shizukuTailStop) return;
                    p = ShizukuBridge.execShell("tail -n +1 -F " + DIR + "/" + RUN_LOG, DIR);
                    shizukuTailProc = p;
                    BufferedReader br = new BufferedReader(
                            new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
                    String line;
                    while (!shizukuTailStop && (line = br.readLine()) != null) {
                        final String l = line;
                        if (l.contains("NOT ROOT") || l.contains("holding quarantined fds and pausing")
                                || l.contains("[FATAL]")) {
                            shizukuTailFailFlag = true;
                        }
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                if (!destroyed) {
                                    onShizukuLine(l);
                                }
                            }
                        });
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (p != null) {
                        try { p.destroy(); } catch (Throwable ignored) {}
                    }
                    if (shizukuTailProc == p) shizukuTailProc = null;
                }
            }
        }, "shizuku-log-tail");
        t.setDaemon(true);
        shizukuTailThread = t;
        t.start();
    }

    private void onShizukuLine(String line) {
        addLogEntry(new LogEntry(line, classifyExploitLine(line)));
        if (!flowRunning || !isShizukuMode() || line == null) return;
        if (line.contains("kernel profile:")) {
            setProgress(21, "阶段 1/4 · 读取内核信息", "内核版本匹配，正在准备读取…");
        } else if (line.contains("stage1 read primitive ready") || line.contains("stage1 image_linear=")) {
            setProgress(30, "阶段 1/4 · 读取内核信息", "读取已建立，正在继续处理…");
        } else if (line.contains("stage1 done; in-place cred writes")) {
            setProgress(40, "阶段 2/4 · 解除系统限制", "正在修改权限与系统限制…");
        } else if (line.contains("selinux enforce='0'")) {
            setProgress(48, "阶段 2/4 · 解除系统限制", "系统限制已解除，正在校验权限…");
        } else if (line.contains("SUCCESS: uid=0 euid=0")) {
            setProgress(58, "阶段 3/4 · 关闭防护", "已获取最高权限，正在关闭防护…");
        } else if (line.contains("ksu: disabled ") || line.contains("hd nb after call=")) {
            setProgress(70, "阶段 3/4 · 关闭防护", "正在关闭防护组件…");
        } else if (line.contains("ksu: hd notifier neutralized=1")) {
            setProgress(80, "阶段 3/4 · 关闭防护", "防护已关闭，准备加载模块…");
        } else if (line.contains("ksu: kptr_restrict now=")) {
            setProgress(85, "阶段 4/4 · 加载并确认 KernelSU", "正在执行模块加载命令…");
        } else if (line.contains("ksu: ksud child status=")) {
            setProgress(92, "阶段 4/4 · 加载并确认 KernelSU", "加载命令已返回，正在确认模块状态…");
        } else if (line.contains("starting root command server")) {
            setProgress(95, "阶段 4/4 · 加载并确认 KernelSU", "服务已启动，正在做最后确认…");
        }
    }

    private void stopShizukuLogTail() {
        shizukuTailStop = true;
        ShizukuRemoteProcess p = shizukuTailProc;
        shizukuTailProc = null;
        if (p != null) {
            try { p.destroy(); } catch (Throwable ignored) {}
        }
    }

    private void attachShizukuTailAndMonitor(int timeoutSec) {
        startShizukuLogTail();
        long start = SystemClock.elapsedRealtime();
        boolean success = false;
        String failReason = "";
        try {
            while (SystemClock.elapsedRealtime() - start < timeoutSec * 1000L) {
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException ignored) {}
                if (destroyed) return;
                Env chk = probeShizukuEnv();
                if (chk.probeOk) {
                    if (chk.ksu || chk.suOk()) {
                        if (!chk.suOk() && chk.ksu) {
                            for (int g = 0; g < 5 && !chk.suOk(); g++) {
                                try { Thread.sleep(2000); } catch (InterruptedException ignored) {}
                                Env c2 = probeShizukuEnv();
                                if (c2.probeOk && c2.suOk()) { chk = c2; break; }
                            }
                        }
                        manageShizukuManager(chk);
                        Env c3 = probeShizukuEnv();
                        if (c3.probeOk) chk = c3;
                        success = true;
                        applyRunSuccessUi(chk);
                        log("Shizuku 模式 KernelSU 加载成功（终端执行 su -c id 验证）", LOG_OK);
                        break;
                    }
                    if (shizukuTailFailFlag) {
                        failReason = "exploit 进入安全隔离驻留但未完成 KernelSU 加载";
                        break;
                    }
                    long elapsedSec = (SystemClock.elapsedRealtime() - start) / 1000L;
                    if (SystemClock.elapsedRealtime() - lastProgressMs > 15000L && elapsedSec >= 15L) {
                        flowDetail = "exploit 仍在运行中（已运行 " + elapsedSec + " 秒）…";
                        phaseMessage = flowDetail;
                        ui.post(new Runnable() {
                            @Override public void run() {
                                if (!destroyed && phase == Phase.RUNNING) updateUi();
                            }
                        });
                    }
                    if (!chk.expRunning() && elapsedSec > 20L) {
                        failReason = "exploit 进程已退出但未检测到 KernelSU（驻留现场未清理）";
                        break;
                    }
                }
            }
        } finally {
            stopShizukuLogTail();
        }
        if (!success && !destroyed) {
            if (failReason.isEmpty()) {
                failReason = "等待 Shizuku KernelSU 加载超时（" + timeoutSec + " 秒，驻留进程未结束）";
            }
            finishFlowFailure(failReason, true, false);
        }
    }

    private void manageShizukuManager(Env e) {
        if (!e.mgrInstalled()) {
            log("未检测到 KernelSU 管理器，尝试安装内置管理器…", LOG_APP);
            try {
                if (!e.mgrApkOk()) {
                    uploadShizukuAsset("kernelsu_manager.apk", DIR + "/kernelsu_manager.apk",
                            MD5_MGR, "644", "KernelSU 管理器");
                }
                ShizukuBridge.Result r = ShizukuBridge.run(
                        "pm install -r " + DIR + "/kernelsu_manager.apk", DIR, 180);
                log("管理器安装 rc=" + r.exitCode + " " + oneLine(r.output),
                        r.exitCode == 0 ? LOG_OK : LOG_WARN);
            } catch (Throwable t) {
                log("管理器安装跳过：" + t, LOG_WARN);
            }
        }
    }

    private void runOneTap() {
        boolean launchAttempted = false;
        try {
            setProgress(2, "准备阶段 · 环境校验", "正在校验内核、SELinux 初始 Enforcing 与单开机标记…");
            Env e = probeEnv();
            if (!e.probeOk) {
                finishFlowFailure(e.probeError, false, false);
                return;
            }
            if (!e.kernelOk()) {
                finishFlowFailure("不支持的内核构建（需 " + KERNEL_RELEASE_CURRENT + "）", false, true);
                return;
            }
            if (e.ksu || (e.rootChannelOk && e.logDone > 0)) {
                log("本机 Root / KernelSU 已处于运行状态，无需重复执行", LOG_OK);
                applyRunSuccessUi(e);
                return;
            }
            if (e.expRunning()) {
                finishFlowFailure("检测到已有 exploit 进程，不能重复执行", true, false);
                return;
            }
            String lr = prefs.getString(KEY_LAST_BOOT, "");
            if (!lr.isEmpty() && lr.equals(e.bootId)) {
                finishFlowFailure("本次开机已经执行过 exploit", true, false);
                return;
            }
            if (e.uptime < MIN_UPTIME) {
                finishFlowFailure("系统启动不足 305 秒，请稍后再试", false, false);
                return;
            }
            log("环境校验通过：" + e.model + " · Android " + e.release + " · " + e.kernel
                    + " · uptime=" + (int) e.uptime + "s · SELinux=" + e.enforce, LOG_OK);

            setProgress(4, "准备阶段 · 准备载荷参数", "正在释放 profile 与符号表并清理旧 marker…");
            File prof = prepareRunFiles();
            String libDir = getApplicationInfo().nativeLibraryDir;
            File payload = new File(libDir, "libpayload.so");
            File helper = new File(libDir, "libroothelper.so");
            if (!payload.isFile() || !payload.canExecute() || !helper.isFile() || !helper.canExecute()) {
                finishFlowFailure("native 载荷未就绪（libpayload/libroothelper 不可执行）", false, false);
                return;
            }
            log("载荷就绪：" + payload.getAbsolutePath(), LOG_OK);

            appRaceStage = 1;
            setProgress(6, "Stage A（1/5）· KASLR 与受控页定位", "正在启动 libpayload，开始 Stage A 竞态…");
            String[] cmd = {
                    payload.getAbsolutePath(),
                    "--profile", prof.getAbsolutePath(),
                    "--helper", helper.getAbsolutePath(),
                    "--marker", new File(getFilesDir(), "umh_marker.txt").getAbsolutePath()
            };
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            pb.directory(getFilesDir());
            String[][] envs = {
                    {"DELAY_US", "50"}, {"NO_ROT", "1"}, {"PORT_SHIFT", "0"},
                    {"STAGE_BANDS", "4"},
                {"BIGTX_WAVE", "4096"}, {"MID_PCP_PRIME", "0"}, {"LEAK_ATTEMPTS", "32"}, {"GATE_ATTEMPTS", "32"},
                    {"STORM_TIMERS", "6000"}, {"STORM_LEAD_US", "15000"},
                    {"STORM_SEND_BEFORE_US", "80"}, {"UAR_UNLOAD_GUARD", "0"},
                    {"QSLOT", "0"}, {"STAGEC_DIAG", "1"}, {"KSU_WSERVER", "0"},
                    {"FIX_FLUSH_POOL", "1"},
                    {"SWEEP_DRAIN_CLEANUP_CPU", "1"},
                    {"STAGEC_MISS_WAIT_MS", "1500"}, {"STAGEC_MAX_BANDS", "2"},
                    {"STAGEC_MAX_SLOTS", String.valueOf(prefs.getInt(KEY_STAGEC_SLOTS, 8))}, {"SPARES_MAX", "16384"},
                    {"STAGEB_MAX_SLOTS", "8"},
                    {"LPE_WORK_DIR", getFilesDir().getAbsolutePath()},
                    {"LPE_TRACE_PATH", new File(getFilesDir(), "lpe_trace.log").getAbsolutePath()}
            };
            for (String[] kv : envs) pb.environment().put(kv[0], kv[1]);

            lastRunBoot = e.bootId;
            prefs.edit().putString(KEY_LAST_BOOT, e.bootId).apply();
            launchAttempted = true;
            java.lang.Process proc = pb.start();
            tailProcess = proc;
            currentRunLogFile = new File(getFilesDir(), "lpe_run.log");
            runTerminalLatch = new CountDownLatch(1);
            tailEndReason = null;
            startLogTail();
            startMarkerTail();
            log("exploit 已启动（App 域 PID 见子进程，勿强停应用），正在监控…", LOG_OK);
            attachTailAndMonitor(600);
        } catch (Throwable t) {
            log("执行异常：" + t, LOG_ERR);
            finishFlowFailure("执行异常：" + t, launchAttempted, false);
        }
    }

    private void extractAssetTo(String assetName, File out) throws Exception {
        InputStream in = getAssets().open(assetName);
        FileOutputStream fos = new FileOutputStream(out, false);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        fos.flush();
        fos.close();
        in.close();
        out.setReadable(true, false);
        out.setExecutable(true, false);
    }

    private File prepareRunFiles() throws Exception {
        File prof = new File(getFilesDir(), "profile.json");
        extractAssetTo("profile.json", prof);
        extractAssetTo("ksud", new File(getFilesDir(), "ksud"));
        extractAssetTo("kernelsu.ko", new File(getFilesDir(), "kernelsu.ko"));
        extractAssetTo("ksyms_off.txt", new File(getFilesDir(), "ksyms_off.txt"));
        File marker = new File(getFilesDir(), "umh_marker.txt");
        if (marker.exists()) marker.delete();
        new File(getFilesDir(), "umh_marker.txt.settled").delete();
        new File(getFilesDir(), "xwrite_done.txt").delete();
        new File(getFilesDir(), "ksu_helper.log").delete();
        new File(getFilesDir(), "ksu_late_load.log").delete();
        File logFile = new File(getFilesDir(), "lpe_run.log");
        FileOutputStream trunc = new FileOutputStream(logFile, false);
        trunc.close();
        return prof;
    }

    private void startMarkerTail() {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                long deadline = System.currentTimeMillis() + 420000L;
                int reportedLines = 0;
                while (System.currentTimeMillis() < deadline && !destroyed) {
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException e) {
                        return;
                    }
                    File mf = new File(getFilesDir(), "umh_marker.txt");
                    if (!mf.exists()) continue;
                    String txt = readTextQuietly(mf.getAbsolutePath());
                    if (txt.isEmpty()) continue;
                    String[] lines = txt.split("\n");
                    for (int i = reportedLines; i < lines.length; i++) {
                        String l = lines[i].trim();
                        if (l.isEmpty()) continue;
                        log("[helper] " + l, LOG_INFO);
                        onAppProgressLine(l, true);
                    }
                    reportedLines = lines.length;
                    if (txt.contains("KSU_HELPER_DONE")) return;
                }
            }
        }, "marker-tail");
        t.setDaemon(true);
        t.start();
    }

    private void applyRunSuccessUi(final Env e) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                env = e;
                uptimeAtProbe = e.uptime;
                uptimeAtProbeMs = SystemClock.elapsedRealtime();
                flowRunning = false;
                flowStage = 0;
                flowDetail = "";
                setKeepScreenOn(false);
                setWakeLock(false);
                stopUptimeTicker();
                phase = Phase.SUCCESS;
                phaseMessage = e.ksu ? "KernelSU LKM 已加载（Live）· Root 就绪" : "Root 服务已就绪（uid=0）";
                if (e.rootChannelOk) {
                    log("Root 命令通道校验通过 127.0.0.1:" + ROOT_SERVER_PORT + " · " + e.su, LOG_OK);
                }
                if (e.ksu) {
                    log("KernelSU LKM 已加载并处于 Live 状态（SELinux 恢复 Enforcing 属正常现象）", LOG_OK);
                    log("验证方式：adb shell su -c id（应返回 uid=0 context=u:r:ksu:s0）", LOG_OK);
                } else {
                    log("KernelSU LKM 未确认加载，当前为 uid=0 Root 服务", LOG_WARN);
                }
                updateUi();
            }
        });
    }

    private void attachExistingRun() {
        if (flowRunning) return;
        flowRunning = true;
        flowStage = 3;
        flowDetail = "检测到正在运行的提权进程，等待结果…";
        phase = Phase.RUNNING;
        phaseMessage = flowDetail;
        runTerminalLatch = new CountDownLatch(1);
        setKeepScreenOn(true);
        setWakeLock(true);
        updateUi();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                attachTailAndMonitor(240);
            }
        });
    }

    private void attachTailAndMonitor(int timeoutSec) {
        boolean ended = false;
        try {
            CountDownLatch latch = runTerminalLatch;
            if (latch != null) {
                ended = latch.await(timeoutSec, TimeUnit.SECONDS);
            } else {
                for (int i = 0; i < timeoutSec * 2; i++) {
                    if (new File(getFilesDir(), "umh_marker.txt").exists()) { ended = true; break; }
                    Thread.sleep(500);
                }
            }
        } catch (InterruptedException ignored) {
        }
        try {
            Thread.sleep(800);
        } catch (InterruptedException ignored) {
        }
        int maxPolls = ended ? 300 : 60;
        for (int i = 0; i < maxPolls; i++) {
            File marker = new File(getFilesDir(), "umh_marker.txt");
            String mt = readTextQuietly(marker.getAbsolutePath());
            if (mt.contains("KSU_HELPER_DONE") && mt.contains("RESULT=")) {
                Env chk = probeEnv();
                if (mt.contains("RESULT=KSU_LIVE") || chk.ksu || chk.rootChannelOk) {
                    log("提权与后段流程完成，marker 校验通过", LOG_OK);
                    applyRunSuccessUi(chk);
                    return;
                }
                if (!destroyed) {
                    finishFlowFailure("后段已执行但 KernelSU 未确认 Live（详见日志/marker），建议重启手机后重试", true, false);
                    return;
                }
            }
            if (i % 3 == 0) {
                String rt = readTextQuietly(new File(getFilesDir(), "lpe_run.log").getAbsolutePath());
                if ((rt.contains("STAGEC_FAIL_FAST") || rt.contains("STAGEB_FAIL_FAST") || rt.contains("STAGEC_GATE_MISSED")
                        || rt.contains("STAGEB_GATE_MISSED") || rt.contains("STAGEA_FAILED"))
                        && !mt.contains("ROOT_SERVER_PORT")) {
                    if (!destroyed) {
                        finishFlowFailure("Stage 槽位未命中，已安全止损并驻留；建议重启手机后重试", true, false);
                    }
                    return;
                }
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ignored) {
            }
        }
        if (destroyed) return;
        String reason;
        if (!ended || (tailEndReason != null && tailEndReason.startsWith("timeout"))) {
            reason = "等待提权完成超时（" + timeoutSec + " 秒）；驻留进程不会被结束";
        } else {
            String mt = readTextQuietly(new File(getFilesDir(), "umh_marker.txt").getAbsolutePath());
            String rt = readTextQuietly(new File(getFilesDir(), "lpe_run.log").getAbsolutePath());
            if (rt.contains("STAGEC_GATE_MISSED") || rt.contains("STAGEC_FAIL_FAST") || rt.contains("STAGEB_FAIL_FAST")
                    || rt.contains("STAGEB_GATE_MISSED")) {
                reason = "Stage 槽位未命中，已安全止损并驻留；建议重启手机后重试";
            } else {
                reason = "exploit 已结束但未确认 Root 服务（需重启后重试）";
                if (mt.length() > 0) {
                    reason = "Root 服务校验未通过（详见日志/marker）";
                }
            }
        }
        finishFlowFailure(reason, true, false);
    }

    private void finishFlowFailure(final String msg, final boolean markReboot, final boolean unsupported) {
        stopLogTail();
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) {
                    return;
                }
                flowRunning = false;
                flowStage = 0;
                flowDetail = "";
                setKeepScreenOn(false);
                setWakeLock(false);
                stopUptimeTicker();
                if (markReboot) {
                    phase = Phase.NEED_REBOOT;
                    phaseMessage = msg + "，请重启手机后再试";
                    log("执行失败（需要重启）：" + msg, LOG_ERR);
                } else if (unsupported) {
                    phase = Phase.UNSUPPORTED;
                    phaseMessage = msg;
                    log("执行被阻止：" + msg, LOG_ERR);
                } else {
                    phase = Phase.FAILED;
                    phaseMessage = msg;
                    log("执行失败：" + msg, LOG_ERR);
                }
                updateUi();
            }
        });
    }

    // ---------------------------------------------------------------------
    // Log tailing (tail process only; never touches the exploit process)
    // ---------------------------------------------------------------------

    private void startLogTail() {
        stopLogTail();
        tailStop = false;
        final java.lang.Process p = tailProcess;
        final File logFile = currentRunLogFile;
        if (p == null) return;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                FileOutputStream fos = null;
                try {
                    if (logFile != null) {
                        fos = new FileOutputStream(logFile, true);
                    }
                    BufferedReader br = new BufferedReader(
                            new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
                    String line;
                    while (!tailStop && (line = br.readLine()) != null) {
                        if (fos != null) {
                            try {
                                fos.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                                fos.flush();
                            } catch (Throwable ignored) {
                            }
                        }
                        final String l = line;
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                if (!destroyed) {
                                    onExploitLine(l);
                                }
                            }
                        });
                        if (isTerminalLine(l)) {
                            tailEndReason = "line";
                            CountDownLatch latch = runTerminalLatch;
                            if (latch != null) latch.countDown();
                        }
                    }
                    if (!tailStop) {
                        tailEndReason = "eof";
                        CountDownLatch latch = runTerminalLatch;
                        if (latch != null) latch.countDown();
                    }
                } catch (Throwable t) {
                    if (!tailStop) {
                        tailEndReason = "error:" + t;
                        CountDownLatch latch = runTerminalLatch;
                        if (latch != null) latch.countDown();
                    }
                } finally {
                    if (fos != null) {
                        try { fos.close(); } catch (Throwable ignored) {}
                    }
                }
            }
        }, "lpe-log-tail");
        t.setDaemon(true);
        tailThread = t;
        t.start();
    }

    private void stopLogTail() {
        // Never destroy() the exploit process or close its pipe forcibly: it holds
        // morphed descriptors and must stay alive in pause_retain.
        tailStop = true;
    }

    private static boolean isTerminalLine(String l) {
        return l.contains("PAUSE_RETAIN")
                || l.contains("FAILSTOP")
                || l.contains("STAGEC_FAIL_FAST") || l.contains("STAGEB_FAIL_FAST")
                || l.contains("STAGEB_GATE_MISSED")
                || l.contains("STAGEC_GATE_MISSED")
                || l.contains("STAGEA_FAILED")
                || l.contains("EXEC_ERR");
    }

    private void onExploitLine(String line) {
        int type = classifyExploitLine(line);
        addLogEntry(new LogEntry(line, type));
        onAppProgressLine(line, false);
    }

    private static int classifyExploitLine(String l) {
        if (l.contains("FAILSTOP") || l.contains("STAGEB_GATE_MISSED")
                || l.contains("STAGEC_GATE_MISSED") || l.contains("STAGEC_FAIL_FAST") || l.contains("STAGEA_FAILED")
                || l.contains("EXEC_ERR") || l.contains("FATAL")) {
            return LOG_ERR;
        }
        if (l.contains("STAGEA_SUCCESS") || l.contains("STAGEB_TRIGGERED")
                || l.contains("STAGEC_TRIGGERED") || l.contains("RESULT=ROOT_UID0")
                || l.contains("fake verify OK") || l.contains("verify OK")) {
            return LOG_OK;
        }
        if (l.contains("SAFE_MISS") || l.contains("retry") || l.contains("gate miss")) {
            return LOG_WARN;
        }
        return LOG_INFO;
    }

    // ---------------------------------------------------------------------
    // Log storage / rendering
    // ---------------------------------------------------------------------

    private void log(String msg, int type) {
        String ts = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        final LogEntry e = new LogEntry("[app " + ts + "] " + msg,
                type == LOG_INFO ? LOG_APP : type);
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (!destroyed) {
                addLogEntry(e);
            }
        } else {
            ui.post(new Runnable() {
                @Override
                public void run() {
                    if (!destroyed) {
                        addLogEntry(e);
                    }
                }
            });
        }
    }

    private void log(String msg) {
        log(msg, LOG_APP);
    }

    private void addLogEntry(LogEntry e) {
        if (e != null && e.text != null) {
            Log.i(LOG_TAG, e.text);
        }
        logEntries.add(e);
        if (logEntries.size() > MAX_LOG) {
            while (logEntries.size() > MAX_LOG - 300) {
                logEntries.remove(0);
            }
            rebuildLogText();
        } else {
            appendLogSpan(e);
        }
        updateLogCount();
        if (liveLogBox != null && liveLogBox.getVisibility() == View.VISIBLE) {
            updateLiveLogPreview();
        }
        if (currentPage == PAGE_LOG) {
            logScroll.post(new Runnable() {
                @Override
                public void run() {
                    logScroll.fullScroll(View.FOCUS_DOWN);
                }
            });
        }
    }

    private void appendLogSpan(LogEntry e) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append(e.text).append('\n');
        int end = sb.length() - 1;
        sb.setSpan(new ForegroundColorSpan(c(colorForLogType(e.type))), 0, end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        logText.append(sb);
    }

    private void rebuildLogText() {
        SpannableStringBuilder all = new SpannableStringBuilder();
        for (LogEntry e : logEntries) {
            int start = all.length();
            all.append(e.text).append('\n');
            int end = all.length() - 1;
            all.setSpan(new ForegroundColorSpan(c(colorForLogType(e.type))), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        logText.setText(all, TextView.BufferType.SPANNABLE);
    }

    private int colorForLogType(int type) {
        switch (type) {
            case LOG_APP:
                return R.color.terminal_cyan;
            case LOG_OK:
                return R.color.terminal_green;
            case LOG_WARN:
                return R.color.terminal_yellow;
            case LOG_ERR:
                return R.color.terminal_red;
            case LOG_INFO:
            default:
                return R.color.terminal_text;
        }
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private boolean isPackageInstalled(String pkg) {
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void setWakeLock(boolean on) {
        try {
            if (on) {
                if (wakeLock == null) {
                    PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lpe:tool");
                }
                if (!wakeLock.isHeld()) wakeLock.acquire(10 * 60 * 1000L);
            } else if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Throwable t) {
            Log.w(LOG_TAG, "wakelock error " + t);
        }
    }

    private void setKeepScreenOn(boolean on) {
        if (prefs == null) {
            return;
        }
        boolean keep = on && prefs.getBoolean(KEY_KEEP_ON, true);
        if (keep) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private static String contextFromSu(Env e) {
        if (e == null) {
            return "u:r:ksu:s0";
        }
        String su = e.su == null ? "" : e.su;
        int idx = su.indexOf("context=");
        if (idx >= 0) {
            String ctx = su.substring(idx + "context=".length()).trim();
            int sp = ctx.indexOf(' ');
            if (sp > 0) {
                ctx = ctx.substring(0, sp);
            }
            if (!ctx.isEmpty()) {
                return ctx;
            }
        }
        return e.ctx == null || e.ctx.isEmpty() ? "u:r:ksu:s0" : e.ctx;
    }

    private static String uptimeText(double seconds) {
        long s = Math.max(0, (long) seconds);
        if (s < 60) {
            return s + " 秒";
        }
        return (s / 60) + " 分 " + (s % 60) + " 秒";
    }

    private static String oneLine(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replace('\n', ' ').replace('\r', ' ').trim();
        if (t.length() > 260) {
            t = t.substring(0, 260) + "…";
        }
        return t;
    }

    private int c(int resId) {
        return getColor(resId);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static int blend(int a, int b, float f) {
        float g = 1f - f;
        return Color.rgb(
                (int) (Color.red(a) * g + Color.red(b) * f),
                (int) (Color.green(a) * g + Color.green(b) * f),
                (int) (Color.blue(a) * g + Color.blue(b) * f));
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
