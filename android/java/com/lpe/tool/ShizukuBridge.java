package com.lpe.tool;

import android.content.pm.PackageManager;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuRemoteProcess;

/**
 * Thin wrapper around the Shizuku API. The shell commands executed here run in
 * the shell domain (uid 2000) when Shizuku is started via adb / wireless adb.
 */
public final class ShizukuBridge {

    private static Method sNewProcess;

    private ShizukuBridge() {
    }

    public static void init() {
        if (sNewProcess != null) {
            return;
        }
        try {
            Method m = Shizuku.class.getDeclaredMethod("newProcess",
                    String[].class, String[].class, String.class);
            m.setAccessible(true);
            sNewProcess = m;
        } catch (Throwable t) {
            sNewProcess = null;
        }
    }

    public static boolean isBinderAlive() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasPermission() {
        try {
            return isBinderAlive()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void requestPermission(int requestCode) {
        Shizuku.requestPermission(requestCode);
    }

    public static int serverUid() {
        try {
            return Shizuku.getUid();
        } catch (Throwable t) {
            return -1;
        }
    }

    public static int apiVersion() {
        try {
            return Shizuku.getVersion();
        } catch (Throwable t) {
            return -1;
        }
    }

    public static String seLinuxContext() {
        try {
            return Shizuku.getSELinuxContext();
        } catch (Throwable t) {
            return "";
        }
    }

    public static ShizukuRemoteProcess execRaw(String[] cmd, String[] env, String dir)
            throws Exception {
        init();
        if (!isBinderAlive()) {
            throw new IllegalStateException("Shizuku 未连接");
        }
        if (!hasPermission()) {
            throw new IllegalStateException("未获得 Shizuku 授权");
        }
        if (sNewProcess == null) {
            throw new IllegalStateException("Shizuku API 不可用");
        }
        try {
            return (ShizukuRemoteProcess) sNewProcess.invoke(null, cmd, env, dir);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            throw new Exception(cause);
        }
    }

    public static ShizukuRemoteProcess execShell(String script, String dir) throws Exception {
        String wrapped = "exec 2>&1; " + script;
        return execRaw(new String[]{"sh", "-c", wrapped}, null, dir);
    }

    public static final class Result {
        public final int exitCode;
        public final String output;
        public final boolean timedOut;

        Result(int exitCode, String output, boolean timedOut) {
            this.exitCode = exitCode;
            this.output = output == null ? "" : output;
            this.timedOut = timedOut;
        }

        public boolean ok() {
            return !timedOut && exitCode == 0;
        }
    }

    /**
     * Runs a shell script and waits for exit. stderr is merged into stdout.
     * Never use this for the exploit itself: only for short-lived helper commands.
     */
    public static Result run(String script, String dir, int timeoutSec) {
        ShizukuRemoteProcess p = null;
        try {
            p = execShell(script, dir);
            final InputStream in = p.getInputStream();
            final ByteArrayOutputStream bos = new ByteArrayOutputStream();
            Thread reader = new Thread(() -> {
                byte[] buf = new byte[8192];
                try {
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        bos.write(buf, 0, n);
                    }
                } catch (Throwable ignored) {
                }
            }, "shizuku-reader");
            reader.start();
            boolean finished = p.waitForTimeout(timeoutSec, TimeUnit.SECONDS);
            if (!finished) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {
                }
                reader.join(1000);
                String out;
                synchronized (bos) {
                    out = bos.toString("UTF-8");
                }
                return new Result(-1, out, true);
            }
            reader.join(2000);
            int code;
            try {
                code = p.exitValue();
            } catch (Throwable t) {
                code = -1;
            }
            String out;
            synchronized (bos) {
                out = bos.toString("UTF-8");
            }
            return new Result(code, out, false);
        } catch (Throwable t) {
            if (p != null) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {
                }
            }
            return new Result(-1, "EXC: " + t, false);
        }
    }

    /**
     * Streams an asset into a remote temp file through the remote process stdin.
     * The caller moves it into place after verifying the write returned 0.
     */
    public static void pumpAsset(InputStream asset, String remoteTmp, String dir, int timeoutSec)
            throws Exception {
        ShizukuRemoteProcess p = execShell(
                "rm -f '" + remoteTmp + "' && cat > '" + remoteTmp + "'", dir);
        final InputStream in = p.getInputStream();
        final ByteArrayOutputStream bos = new ByteArrayOutputStream();
        Thread reader = new Thread(() -> {
            byte[] buf = new byte[4096];
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
            } catch (Throwable ignored) {
            }
        }, "shizuku-pump-reader");
        reader.start();
        boolean writeOk = false;
        try (OutputStream os = p.getOutputStream()) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = asset.read(buf)) > 0) {
                os.write(buf, 0, n);
            }
            os.flush();
            writeOk = true;
        } catch (IOException e) {
            // A broken pipe here usually means cat failed (permission denied, no space...).
            writeOk = false;
        } finally {
            try {
                asset.close();
            } catch (Throwable ignored) {
            }
        }
        boolean finished = p.waitForTimeout(timeoutSec, TimeUnit.SECONDS);
        if (!finished) {
            try {
                p.destroy();
            } catch (Throwable ignored) {
            }
            reader.join(1000);
            throw new IOException("写入超时（" + timeoutSec + "s）");
        }
        reader.join(2000);
        int code;
        try {
            code = p.exitValue();
        } catch (Throwable t) {
            code = -1;
        }
        String out;
        synchronized (bos) {
            out = new String(bos.toByteArray(), StandardCharsets.UTF_8).trim();
        }
        if (code != 0) {
            throw new IOException("cat rc=" + code + (out.isEmpty() ? "" : " " + out));
        }
        if (!writeOk) {
            throw new IOException("写入目标进程 stdin 失败");
        }
    }
}
