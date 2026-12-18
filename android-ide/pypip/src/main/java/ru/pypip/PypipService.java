package ru.pypip;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;

/**
 * Hidden helper service for PyIDE.
 * Protocol: binder.transact(1, data, reply, 0) with a string JSON request in
 * data and a string JSON reply written to reply.
 */
public class PypipService extends Service {

    public static final String VERSION = "3.0";
    public static final int PROTOCOL = 2;
    private static final String[] CAPABILITIES = {
            "resolve", "source", "versions", "search", "stats", "clear", "list",
            "toolchain", "cache_limit", "lru", "etag_cache"
    };
    private static final String IDE_PACKAGE = "ru.pyide";
    private static final String DESCRIPTOR = "ru.pypip.IPypip";

    private WheelRepo repo;

    private final Binder binder = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags)
                throws RemoteException {
            if (code != 1) {
                return super.onTransact(code, data, reply, flags);
            }
            data.enforceInterface(DESCRIPTOR);
            int uid = Binder.getCallingUid();
            String json = data.readString();
            String op = "";
            try {
                op = new JSONObject(json).optString("op", "");
            } catch (Exception ignored) {
            }
            String result;
            if (!isCallerAllowed(uid)) {
                result = "{\"ok\":false,\"error\":\"Caller is not allowed\"}";
            } else {
                result = handleRequest(json);
            }
            reply.writeNoException();
            reply.writeString(result);
            ParcelFileDescriptor pfd = null;
            if ("resolve".equals(op) || "toolchain".equals(op) || "source".equals(op)) {
                try {
                    JSONObject jo = new JSONObject(result);
                    if (jo.optBoolean("ok", false)) {
                        File f = new File(jo.optString("file", ""));
                        if (f.isFile()) {
                            pfd = ParcelFileDescriptor.open(
                                    f, ParcelFileDescriptor.MODE_READ_ONLY);
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            if (pfd != null) {
                reply.writeInt(1);
                reply.writeFileDescriptor(pfd.getFileDescriptor());
                try {
                    pfd.close();
                } catch (Exception ignored) {
                }
            } else {
                reply.writeInt(0);
            }
            return true;
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        repo = new WheelRepo(this);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    private boolean isCallerAllowed(int uid) {
        try {
            String[] pkgs = getPackageManager().getPackagesForUid(uid);
            if (pkgs == null) {
                return false;
            }
            for (String p : pkgs) {
                if (IDE_PACKAGE.equals(p)) {
                    return true;
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private String handleRequest(String json) {
        JSONObject res = new JSONObject();
        try {
            if (json == null) {
                return res.put("ok", false).put("error", "Empty request").toString();
            }
            JSONObject req = new JSONObject(json);
            String op = req.optString("op", "");
            if ("ping".equals(op) || "hello".equals(op)) {
                JSONArray abis = new JSONArray();
                for (String abi : Build.SUPPORTED_ABIS) {
                    abis.put(abi);
                }
                JSONArray caps = new JSONArray();
                for (String cap : CAPABILITIES) {
                    caps.put(cap);
                }
                JSONObject st = repo.stats();
                return res.put("ok", true)
                        .put("name", "PyPIP")
                        .put("version", VERSION)
                        .put("protocol", PROTOCOL)
                        .put("capabilities", caps)
                        .put("python", repo.pythonTag())
                        .put("abis", abis)
                        .put("sdk", Build.VERSION.SDK_INT)
                        .put("compiler", true)
                        .put("cache", repo.cacheDir().getAbsolutePath())
                        .put("wheels", st.optInt("wheels", 0))
                        .put("cache_size", st.optLong("size", 0))
                        .put("cache_limit_mb", st.optLong("limit_mb", 500))
                        .toString();
            }
            if ("toolchain".equals(op)) {
                String abi = req.optString("abi", "");
                if ("aarch64".equals(abi)) {
                    abi = "arm64-v8a";
                }
                if (!"x86_64".equals(abi) && !"arm64-v8a".equals(abi)) {
                    return res.put("ok", false)
                            .put("error", "No compiler for ABI: " + abi)
                            .toString();
                }
                String asset = "toolchain/" + abi + ".zip";
                File dir = new File(getFilesDir(), "toolchain");
                if (!dir.isDirectory()) {
                    dir.mkdirs();
                }
                String filename = "toolchain-" + abi + ".zip";
                File target = new File(dir, filename);
                File tmp = new File(dir, filename + ".part");
                try (java.io.InputStream in = getAssets().open(asset);
                     java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                }
                if (target.exists()) {
                    target.delete();
                }
                tmp.renameTo(target);
                String nativeDir = getApplicationInfo().nativeLibraryDir;
                File cc = new File(nativeDir, "libclang_exec.so");
                File ld = new File(nativeDir, "liblld_exec.so");
                if (!cc.isFile() || !ld.isFile()) {
                    return res.put("ok", false)
                            .put("error", "Compiler binaries are missing")
                            .toString();
                }
                return res.put("ok", true)
                        .put("abi", abi)
                        .put("python", repo.pythonTag())
                        .put("api", Build.VERSION.SDK_INT)
                        .put("version", VERSION)
                        .put("zip_size", target.length())
                        .put("cc", cc.getAbsolutePath())
                        .put("ld", ld.getAbsolutePath())
                        .put("file", target.getAbsolutePath())
                        .put("filename", filename)
                        .toString();
            }
            if ("source".equals(op)) {
                String name = req.optString("name", "");
                String version = req.optString("version", "");
                return repo.source(name, version).toString();
            }
            if ("resolve".equals(op)) {
                String name = req.optString("name", "");
                String version = req.optString("version", "");
                String abi = req.optString("abi", "");
                if (abi.isEmpty() && Build.SUPPORTED_ABIS.length > 0) {
                    abi = Build.SUPPORTED_ABIS[0];
                }
                int api = req.optInt("api", Build.VERSION.SDK_INT);
                String py = req.optString("python", repo.pythonTag());
                return repo.resolve(name, version, abi, api, py).toString();
            }
            if ("versions".equals(op) || "search".equals(op)) {
                String name = req.optString("name", "");
                String abi = req.optString("abi", "");
                if (abi.isEmpty() && Build.SUPPORTED_ABIS.length > 0) {
                    abi = Build.SUPPORTED_ABIS[0];
                }
                int api = req.optInt("api", Build.VERSION.SDK_INT);
                String py = req.optString("python", repo.pythonTag());
                return repo.versions(name, abi, api, py).toString();
            }
            if ("stats".equals(op)) {
                return repo.stats().toString();
            }
            if ("list".equals(op)) {
                return repo.listCache().toString();
            }
            if ("clear".equals(op)) {
                return repo.clearCache().toString();
            }
            return res.put("ok", false).put("error", "Unknown op: " + op).toString();
        } catch (Exception exc) {
            try {
                return res.put("ok", false).put("error", String.valueOf(exc.getMessage())).toString();
            } catch (Exception ignored) {
                return "{\"ok\":false}";
            }
        }
    }
}
