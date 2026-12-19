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
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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
    private static final String KEY_LAST_BOOT = "last_run_boot";

    private static final String PKG_SHIZUKU = "moe.shizuku.privileged.api";
    private static final String PKG_KSU = "me.weishu.kernelsu";
    private static final String DIR = "/data/local/tmp";
    private static final String EXP_NAME = "2026143204_61821_A175";
    private static final String RUN_LOG = "lpe_run.log";
    private static final String RUN_SOCK = DIR + "/lpe.sock";

    private static final double MIN_UPTIME = 305.0;
    private static final int REQ_SHIZUKU_PERM = 1001;

    private static final String MD5_EXP = "9a8b84834e844bd15ab4ee9d8ce8973a";
    private static final String MD5_KSUD = "35711fdcdf67ba12161fa070b30a0872";
    private static final String MD5_KO = "68cf863fcbdadd5a75c37284b8ca9131";
    private static final String MD5_MGR = "b3ad06ba1a5887d7434a9c69b6f7b07b";

    // Exact /proc/version of the only supported kernel build (vivo PD2608B_A_17.0.15.29.W10).
    private static final String KERNEL_RELEASE_SUPPORTED = "6.18.21-android17-5-g3977fbeb3462-abogki563184321-4k";
    private static final String KERNEL_VERSION_FULL =
            "Linux version 6.18.21-android17-5-g3977fbeb3462-abogki563184321-4k (kleaf@build-host) (Android (15323222, +pgo, +bolt, +lto, +mlgo, based on r584948c) clang version 22.0.1 (https://android.googlesource.com/toolchain/llvm-project 2d65e4108033380e6fe8e08b1f1826cd2bfb0c99), LLD 22.0.1 (/mnt/disks/build-disk/src/googleplex-android/llvm-r584948-release/out/llvm-project/llvm 2d65e4108033380e6fe8e08b1f1826cd2bfb0c99)) #1 SMP PREEMPT Sun Sep 20 12:38:44 UTC 2026";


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
    private static final int PAGE_HELP = 3;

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
        int logDone = 0;
        int shizukuUid = -1;
        int apiVersion = -1;

        boolean modelOk() {
            return "V2608A".equals(model);
        }

        boolean kernelOk() {
            return KERNEL_VERSION_FULL.equals(kver);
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
            e.uptime = readLocalUptime();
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
    private boolean flowRunning = false;
    private boolean probeInFlight = false;
    private int currentPage = PAGE_MAIN;
    private int helpReturnPage = PAGE_MAIN;
    private int secondaryAction = 0; // 0 none, 1 refresh, 2 help, 3 log

    private Phase phase = Phase.INIT;
    private String phaseMessage = "正在检查 Shizuku 与设备环境…";
    private Env env = new Env();
    private double uptimeAtProbe = 0;
    private long uptimeAtProbeMs = 0;
    private String lastRunBoot = "";

    private volatile int flowStage = 0;
    private volatile String flowDetail = "";
    private volatile ShizukuRemoteProcess tailProcess;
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
    private View helpTopBar;
    private View helpContent;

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
    private View btnSettingsOpenShizuku;
    private View btnSettingsOpenKsu;
    private View btnSettingsOpenHelp;

    // Help page
    private ImageView btnHelpBack;
    private TextView guideAdbCmd;
    private TextView btnCopyAdb;
    private TextView btnHelpShizuku;
    private TextView btnHelpWireless;

    private View[] pages = new View[4];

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
        if (currentPage == PAGE_HELP) {
            showPage(helpReturnPage);
            return;
        }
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
        helpTopBar = findViewById(R.id.helpTopBar);
        helpContent = findViewById(R.id.helpContent);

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
        btnSettingsOpenShizuku = findViewById(R.id.btnSettingsOpenShizuku);
        btnSettingsOpenKsu = findViewById(R.id.btnSettingsOpenKsu);
        btnSettingsOpenHelp = findViewById(R.id.btnSettingsOpenHelp);

        btnHelpBack = findViewById(R.id.btnHelpBack);
        guideAdbCmd = findViewById(R.id.guideAdbCmd);
        btnCopyAdb = findViewById(R.id.btnCopyAdb);
        btnHelpShizuku = findViewById(R.id.btnHelpShizuku);
        btnHelpWireless = findViewById(R.id.btnHelpWireless);

        pages[PAGE_MAIN] = findViewById(R.id.pageMain);
        pages[PAGE_LOG] = findViewById(R.id.pageLog);
        pages[PAGE_SETTINGS] = findViewById(R.id.pageSettings);
        pages[PAGE_HELP] = findViewById(R.id.pageHelp);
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
        final int helpTopBase = helpTopBar.getPaddingTop();
        final int helpBottomBase = helpContent.getPaddingBottom();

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
                setPaddingTop(helpTopBar, helpTopBase + top);
                setPaddingBottom(helpContent, helpBottomBase + bottom);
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
        if (page < PAGE_MAIN || page > PAGE_HELP) {
            page = PAGE_MAIN;
        }
        if (page == PAGE_HELP && currentPage != PAGE_HELP) {
            helpReturnPage = (currentPage == PAGE_SETTINGS) ? PAGE_SETTINGS : PAGE_MAIN;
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
        btnHelpBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(helpReturnPage);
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
        btnCopyAdb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyToClipboard("Shizuku 启动命令", guideAdbCmd.getText().toString());
            }
        });
        btnHelpShizuku.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openShizuku();
            }
        });
        btnHelpWireless.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
                } catch (Throwable t) {
                    toast("无法打开无线设置：" + t);
                }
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
        btnSettingsOpenShizuku.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openShizuku();
            }
        });
        btnSettingsOpenHelp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(PAGE_HELP);
            }
        });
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
        boolean alive = ShizukuBridge.isBinderAlive();
        if (!alive) {
            env = Env.local();
            uptimeAtProbe = env.uptime;
            uptimeAtProbeMs = SystemClock.elapsedRealtime();
            phase = Phase.NO_SHIZUKU;
            phaseMessage = isPackageInstalled(PKG_SHIZUKU)
                    ? "请先启动 Shizuku 服务" : "未检测到 Shizuku 应用";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (!ShizukuBridge.hasPermission()) {
            env = Env.local();
            uptimeAtProbe = env.uptime;
            uptimeAtProbeMs = SystemClock.elapsedRealtime();
            phase = Phase.NO_PERMISSION;
            phaseMessage = "允许本应用使用 Shizuku 后继续";
            stopUptimeTicker();
            updateUi();
            return;
        }
        probeInFlight = true;
        phase = Phase.INIT;
        phaseMessage = "正在检查 Shizuku 与设备环境…";
        updateUi();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final Env e = probeEnv();
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        probeInFlight = false;
                        if (destroyed) {
                            return;
                        }
                        if (flowRunning) {
                            env = e;
                            return;
                        }
                        applyEnv(e);
                    }
                });
            }
        });
    }

    private Env probeEnv() {
        Env e = new Env();
        ShizukuBridge.Result r = ShizukuBridge.run(PROBE_SCRIPT, DIR, 30);
        e.raw = r.output;
        if (r.timedOut || r.output == null || r.output.trim().isEmpty()) {
            e.probeError = r.timedOut ? "环境探测超时" : ("环境探测失败 rc=" + r.exitCode);
            e.probeOk = false;
            return e;
        }
        parseEnv(e, r.output);
        e.shizukuUid = ShizukuBridge.serverUid();
        e.apiVersion = ShizukuBridge.apiVersion();
        String ctx = ShizukuBridge.seLinuxContext();
        if (ctx != null && !ctx.isEmpty()) {
            e.ctx = ctx;
        }
        e.probeOk = true;
        return e;
    }

    private static void parseEnv(Env e, String out) {
        for (String line : out.split("\n")) {
            int idx = line.indexOf('=');
            if (idx <= 0) {
                continue;
            }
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
                default:
                    break;
            }
        }
    }

    private void applyEnv(Env e) {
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
        if (e.ksu && e.suOk()) {
            phase = Phase.SUCCESS;
            phaseMessage = "su 可用";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (e.ksu && !e.suOk()) {
            phase = Phase.FAILED;
            phaseMessage = "KernelSU 已加载，但 su 校验失败";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (!e.modelOk()) {
            phase = Phase.UNSUPPORTED;
            phaseMessage = "仅支持 V2608A（当前 " + e.model + "）";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (!e.kernelOk()) {
            phase = Phase.UNSUPPORTED;
            phaseMessage = "仅支持内核 " + KERNEL_RELEASE_SUPPORTED;
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (e.expRunning() && e.logDone == 0) {
            attachExistingRun();
            return;
        }
        if (e.expRunning() && e.logDone > 0) {
            phase = Phase.NEED_REBOOT;
            phaseMessage = "本次开机已执行过 exploit，请重启手机";
            stopUptimeTicker();
            updateUi();
            return;
        }
        if (!e.bootId.isEmpty() && e.bootId.equals(lastRunBoot)) {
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
        phaseMessage = "Shizuku 中转就绪";
        stopUptimeTicker();
        updateUi();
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
                title = "环境就绪";
                detail = "Shizuku 中转已连接，设备与内核校验通过，可加载 KernelSU";
                btnBg = c(R.color.primary);
                btnFg = c(R.color.on_primary);
                btnIcon = R.drawable.ic_bolt;
                btnText = "加载 KernelSU";
                actionable = true;
                break;
            case RUNNING:
                ambientColor = c(R.color.primary);
                pillBg = c(R.color.primary_container);
                pillDot = c(R.color.primary);
                pillFg = c(R.color.on_primary_container);
                badgeText = "加载中";
                title = "正在加载 KernelSU";
                detail = (phaseMessage == null || phaseMessage.isEmpty()) ? "正在执行提权与内核模块加载…" : phaseMessage;
                btnBg = c(R.color.primary_container);
                btnFg = c(R.color.on_primary_container);
                btnIcon = R.drawable.ic_bolt;
                btnText = "正在加载，请勿退出…";
                showProgress = true;
                progressIndet = true;
                progressColor = c(R.color.primary);
                showLiveLog = true;
                break;
            case SUCCESS:
                ambientColor = c(R.color.success);
                pillBg = c(R.color.success_container);
                pillDot = c(R.color.success);
                pillFg = c(R.color.on_success_container);
                badgeText = "已加载";
                title = "KernelSU 已激活";
                detail = "uid=0(root) · " + contextFromSu(env);
                btnBg = c(R.color.success);
                btnFg = c(R.color.on_success);
                btnIcon = R.drawable.ic_open;
                btnText = "打开 KernelSU 管理器";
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
                detail = "正在探测 Shizuku 服务与内核状态…";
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
        renderPrimaryButton(btnBg, btnFg, btnIcon, btnText, actionable);
        updateContextActionTile();
        footerNote.setText(phase == Phase.UNSUPPORTED
                ? "仅适配 vivo X500 Pro (V2608A) · Android 17 · 6.18.21"
                : "重启后需重新加载 · 加载后请保持本应用与进程存活");
    }

    private void updateTelemetryStrip() {
        // Shizuku status
        if (phase == Phase.NO_SHIZUKU) {
            metaShizuku.setText("未启动");
            metaShizuku.setTextColor(c(R.color.warning));
        } else if (phase == Phase.NO_PERMISSION) {
            metaShizuku.setText("未授权");
            metaShizuku.setTextColor(c(R.color.warning));
        } else if (phase == Phase.INIT && !env.probeOk) {
            metaShizuku.setText("检查中");
            metaShizuku.setTextColor(c(R.color.on_surface_variant));
        } else {
            metaShizuku.setText(env.apiVersion > 0 ? ("已授权 · v" + env.apiVersion) : "已授权");
            metaShizuku.setTextColor(c(R.color.on_surface));
        }

        // KernelSU status
        if (phase == Phase.SUCCESS) {
            metaKsu.setText("已激活");
            metaKsu.setTextColor(c(R.color.success));
        } else if (phase == Phase.RUNNING) {
            metaKsu.setText("加载中");
            metaKsu.setTextColor(c(R.color.primary));
        } else if (env.ksu) {
            metaKsu.setText("校验异常");
            metaKsu.setTextColor(c(R.color.error));
        } else if (phase == Phase.INIT && !env.probeOk) {
            metaKsu.setText("—");
            metaKsu.setTextColor(c(R.color.on_surface_variant));
        } else {
            metaKsu.setText("未加载");
            metaKsu.setTextColor(c(R.color.on_surface_variant));
        }

        // Uptime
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
        if (phase == Phase.NO_SHIZUKU) {
            secondaryAction = 2;
            contextActionIcon.setImageResource(R.drawable.ic_info);
            contextActionLabel.setText("指南");
            btnContextAction.setClickable(true);
            btnContextAction.setFocusable(true);
            btnContextAction.setAlpha(1f);
        } else {
            secondaryAction = 1;
            contextActionIcon.setImageResource(R.drawable.ic_refresh);
            contextActionLabel.setText("刷新");
            boolean enabled = (phase != Phase.RUNNING && phase != Phase.INIT);
            btnContextAction.setClickable(enabled);
            btnContextAction.setFocusable(enabled);
            btnContextAction.setAlpha(enabled ? 1f : 0.48f);
        }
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
                openKsuManager();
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
            case 2:
                showPage(PAGE_HELP);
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
        if (!ShizukuBridge.hasPermission()) {
            refreshState();
            return;
        }
        flowRunning = true;
        flowStage = 1;
        flowDetail = "正在校验环境…";
        phase = Phase.RUNNING;
        phaseMessage = flowDetail;
        tailEndReason = null;
        runTerminalLatch = new CountDownLatch(1);
        clearLogs();
        log("开始一键加载 KernelSU", LOG_APP);
        log("Shizuku 服务 uid=" + ShizukuBridge.serverUid()
                + " · API=" + ShizukuBridge.apiVersion()
                + " · ctx=" + ShizukuBridge.seLinuxContext(), LOG_APP);
        lastRunBoot = prefs.getString(KEY_LAST_BOOT, "");
        setKeepScreenOn(true);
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
        flowDetail = detail == null ? "" : detail;
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) {
                    return;
                }
                if (phase == Phase.RUNNING) {
                    phaseMessage = flowDetail;
                    updateUi();
                }
            }
        });
    }

    private void setFlowDetailFromLog(String detail) {
        if (!flowRunning || flowStage < 3) {
            return;
        }
        flowDetail = detail;
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) {
                    return;
                }
                if (phase == Phase.RUNNING) {
                    phaseMessage = flowDetail;
                    updateUi();
                }
            }
        });
    }

    private void runOneTap() {
        boolean launchAttempted = false;
        try {
            setFlowStage(1, "正在校验环境…");
            Env e = probeEnv();
            if (!e.probeOk) {
                finishFlowFailure(e.probeError, false, false);
                return;
            }
            if (e.ksu && e.suOk()) {
                log("KernelSU 已经处于加载状态，无需重复执行 exploit", LOG_OK);
                final Env finalEnv = e;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) return;
                        env = finalEnv;
                        uptimeAtProbe = finalEnv.uptime;
                        uptimeAtProbeMs = SystemClock.elapsedRealtime();
                        flowRunning = false;
                        flowStage = 0;
                        flowDetail = "";
                        setKeepScreenOn(false);
                        phase = Phase.SUCCESS;
                        phaseMessage = "su 可用";
                        updateUi();
                    }
                });
                return;
            }
            if (!e.modelOk()) {
                finishFlowFailure("不支持的设备型号：" + e.model, false, true);
                return;
            }
            if (!e.kernelOk()) {
                finishFlowFailure("不支持的内核构建（需 " + KERNEL_RELEASE_SUPPORTED + "）", false, true);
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
            log("环境校验通过：" + e.model + " · Android " + e.release + " · " + e.kernel, LOG_OK);

            setFlowStage(2, "正在部署载荷…");
            ensureCorePayloads(e);
            log("核心载荷部署完成，MD5 校验通过", LOG_OK);

            setFlowStage(3, "正在启动 exploit…");
            // A leftover root-owned lpe.sock cannot be unlinked from the shell domain; the
            // exploit's cmd_server unlinks and rebinds the path after escalation.
            String launch = "cd " + DIR + " ; rm -f " + RUN_SOCK + " " + DIR + "/" + RUN_LOG + " 2>/dev/null ; "
                    + "setsid sh -c 'exec " + DIR + "/" + EXP_NAME + " --exploit > "
                    + DIR + "/" + RUN_LOG + " 2>&1' </dev/null >/dev/null 2>&1 &";
            // Record the boot id before launching so a crash cannot allow a second run in the same boot.
            lastRunBoot = e.bootId;
            prefs.edit().putString(KEY_LAST_BOOT, e.bootId).apply();
            launchAttempted = true;
            ShizukuBridge.Result lrRes = ShizukuBridge.run(launch, DIR, 20);
            if (lrRes.timedOut || lrRes.exitCode != 0) {
                log("启动命令返回异常 rc=" + lrRes.exitCode + " " + oneLine(lrRes.output), LOG_WARN);
            }
            String pid = "";
            for (int i = 0; i < 30; i++) {
                ShizukuBridge.Result pr = ShizukuBridge.run("pidof " + EXP_NAME, DIR, 10);
                pid = pr.output == null ? "" : pr.output.trim();
                if (!pid.isEmpty()) {
                    break;
                }
                try {
                    Thread.sleep(200);
                } catch (InterruptedException ignored) {
                }
            }
            if (pid.isEmpty()) {
                ShizukuBridge.Result chk = ShizukuBridge.run(
                        "[ -s " + DIR + "/" + RUN_LOG + " ] && echo NONEMPTY || echo EMPTY", DIR, 10);
                String state = chk.output == null ? "" : chk.output.trim();
                if (state.contains("NONEMPTY")) {
                    finishFlowFailure("exploit 启动后退出", true, false);
                } else {
                    prefs.edit().remove(KEY_LAST_BOOT).apply();
                    lastRunBoot = prefs.getString(KEY_LAST_BOOT, "");
                    finishFlowFailure("exploit 未能启动：" + oneLine(lrRes.output), false, false);
                }
                return;
            }
            log("exploit 已启动：pid=" + pid + "（setsid 脱离会话，应用退出不影响）", LOG_OK);
            setFlowStage(3, "exploit 运行中，请勿锁屏或结束进程");
            attachTailAndMonitor(600);
        } catch (Throwable t) {
            log("执行异常：" + t, LOG_ERR);
            finishFlowFailure("执行异常：" + t, launchAttempted, false);
        }
    }

    private void ensureCorePayloads(Env e) throws Exception {
        if (!MD5_EXP.equals(e.md5Exp)) {
            uploadAsset(EXP_NAME, DIR + "/" + EXP_NAME, MD5_EXP, "755", EXP_NAME);
        } else {
            log(EXP_NAME + " 已存在，MD5 校验通过", LOG_OK);
        }
        if (!MD5_KSUD.equals(e.md5Ksud)) {
            uploadAsset("ksud", DIR + "/ksud", MD5_KSUD, "755", "ksud");
        } else {
            log("ksud 已存在，MD5 校验通过", LOG_OK);
        }
        if (!MD5_KO.equals(e.md5Ko)) {
            uploadAsset("kernelsu.ko", DIR + "/kernelsu.ko", MD5_KO, "644", "kernelsu.ko");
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

    private void uploadAsset(String assetName, String remotePath, String expectedMd5,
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
        log("已写入 " + label + "（MD5=" + expectedMd5 + "）", LOG_OK);
    }

    private void attachExistingRun() {
        if (flowRunning) {
            return;
        }
        flowRunning = true;
        flowStage = 3;
        flowDetail = "正在重新接入 exploit 日志…";
        phase = Phase.RUNNING;
        phaseMessage = flowDetail;
        tailEndReason = null;
        runTerminalLatch = new CountDownLatch(1);
        log("检测到正在运行的 exploit（pid=" + env.expPid + "），重新接入日志…", LOG_WARN);
        setKeepScreenOn(true);
        updateUi();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    attachTailAndMonitor(600);
                } catch (Throwable t) {
                    finishFlowFailure("接入日志异常：" + t, true, false);
                }
            }
        });
    }

    private void attachTailAndMonitor(int timeoutSec) {
        startLogTail();
        boolean ended = false;
        try {
            CountDownLatch latch = runTerminalLatch;
            if (latch != null) {
                ended = latch.await(timeoutSec, TimeUnit.SECONDS);
            }
        } catch (InterruptedException ignored) {
        }
        if (destroyed) {
            stopLogTail();
            return;
        }
        if (!ended) {
            tailEndReason = "timeout";
            log("等待 exploit 结束超时（" + timeoutSec + " 秒）；进程不会被结束", LOG_ERR);
        }
        try {
            Thread.sleep(600);
        } catch (InterruptedException ignored) {
        }
        stopLogTail();

        Env e = probeEnv();
        if (!e.probeOk) {
            finishFlowFailure("无法校验结果：" + e.probeError, true, false);
            return;
        }
        if (e.ksu && e.suOk()) {
            log("校验通过：/proc/modules 含 kernelsu，su -c id = " + e.su, LOG_OK);
            manageManager(e);
            Env e2 = probeEnv();
            if (e2.probeOk) {
                e = e2;
            }
            final Env finalEnv = e;
            ui.post(new Runnable() {
                @Override
                public void run() {
                    if (destroyed) {
                        return;
                    }
                    env = finalEnv;
                    uptimeAtProbe = finalEnv.uptime;
                    uptimeAtProbeMs = SystemClock.elapsedRealtime();
                    flowRunning = false;
                    flowStage = 0;
                    flowDetail = "";
                    setKeepScreenOn(false);
                    stopUptimeTicker();
                    phase = Phase.SUCCESS;
                    phaseMessage = "su 可用";
                    log("KernelSU 加载成功", LOG_OK);
                    updateUi();
                }
            });
        } else {
            String reason;
            if (tailEndReason != null && tailEndReason.startsWith("timeout")) {
                reason = "等待 KernelSU 加载超时";
            } else {
                reason = "exploit 已结束，但未检测到可用的 KernelSU";
            }
            finishFlowFailure(reason, true, false);
        }
    }

    private void manageManager(Env e) {
        if (!e.mgrInstalled()) {
            log("未检测到 KernelSU 管理器，开始安装内置管理器…", LOG_APP);
            if (!e.mgrApkOk()) {
                try {
                    uploadAsset("kernelsu_manager.apk", DIR + "/kernelsu_manager.apk", MD5_MGR, "644", "KernelSU 管理器");
                } catch (Throwable t) {
                    log("管理器载荷写入失败：" + t + "（可稍后手动安装）", LOG_ERR);
                    return;
                }
            }
            ShizukuBridge.Result r = ShizukuBridge.run(
                    "pm install -r " + DIR + "/kernelsu_manager.apk", DIR, 180);
            log("pm install rc=" + r.exitCode + " " + oneLine(r.output),
                    r.exitCode == 0 ? LOG_OK : LOG_ERR);
            Env chk = probeEnv();
            if (chk.mgrInstalled()) {
                e.mgr = chk.mgr;
            }
        }
        if (!e.mgrInstalled()) {
            log("仍未检测到 KernelSU 管理器，请稍后手动安装", LOG_WARN);
            return;
        }
        ShizukuBridge.Result r2 = ShizukuBridge.run("pm enable " + PKG_KSU, DIR, 30);
        if (r2.output != null && !r2.output.trim().isEmpty()) {
            log("pm enable：" + oneLine(r2.output), LOG_APP);
        }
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
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                ShizukuRemoteProcess p = null;
                try {
                    if (tailStop) {
                        return;
                    }
                    p = ShizukuBridge.execShell(
                            "tail -n +1 -F " + DIR + "/" + RUN_LOG, DIR);
                    tailProcess = p;
                    BufferedReader br = new BufferedReader(
                            new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
                    String line;
                    while (!tailStop && (line = br.readLine()) != null) {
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
                            if (latch != null) {
                                latch.countDown();
                            }
                        }
                    }
                    if (!tailStop) {
                        tailEndReason = "eof";
                        CountDownLatch latch = runTerminalLatch;
                        if (latch != null) {
                            latch.countDown();
                        }
                    }
                } catch (Throwable t) {
                    if (!tailStop) {
                        tailEndReason = "error:" + t;
                        CountDownLatch latch = runTerminalLatch;
                        if (latch != null) {
                            latch.countDown();
                        }
                    }
                } finally {
                    if (p != null) {
                        try {
                            p.destroy();
                        } catch (Throwable ignored) {
                        }
                    }
                    if (tailProcess == p) {
                        tailProcess = null;
                    }
                }
            }
        }, "lpe-log-tail");
        t.setDaemon(true);
        tailThread = t;
        t.start();
    }

    private void stopLogTail() {
        tailStop = true;
        ShizukuRemoteProcess p = tailProcess;
        tailProcess = null;
        if (p != null) {
            try {
                p.destroy();
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean isTerminalLine(String l) {
        return l.contains("lpe sequence done; pausing")
                || l.contains("[FATAL]")
                || l.contains("NOT ROOT")
                || l.contains("holding quarantined fds and pausing");
    }

    private void onExploitLine(String line) {
        int type = classifyExploitLine(line);
        addLogEntry(new LogEntry(line, type));
        if (line.contains("ROOT gate success")) {
            setFlowDetailFromLog("已拿到提权原语，正在写入内核…");
        } else if (line.contains("hd notifier neutralized=1")) {
            setFlowDetailFromLog("hooks_defend 已绕过，正在加载 kernelsu.ko…");
        } else if (line.contains("ksud child status=0")) {
            setFlowDetailFromLog("ksud 已返回，正在校验 KernelSU…");
        }
    }

    private static int classifyExploitLine(String l) {
        if (l.contains("FATAL") || l.contains("NOT ROOT") || l.contains("failed")
                || l.contains("mismatch") || l.contains("refuse") || l.contains("error")) {
            return LOG_ERR;
        }
        if (l.contains("ROOT gate success") || l.contains("OK")
                || l.contains("hd notifier neutralized=1") || l.contains("status=0")
                || l.contains("success")) {
            return LOG_OK;
        }
        if (l.contains("gate miss") || l.contains("retry")) {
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
