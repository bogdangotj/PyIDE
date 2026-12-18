package ru.pyide;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.os.IBinder;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Client for the optional PyPIP helper app (package ru.pypip).
 * All calls block, so call them from a worker thread only.
 */
public final class PypipClient {

    public static final String PACKAGE = "ru.pypip";
    public static final String SERVICE = "ru.pypip.PypipService";
    private static final String DESCRIPTOR = "ru.pypip.IPypip";

    private PypipClient() {
    }

    /** Returns the installed PyPIP version name, or null if PyPIP is absent. */
    public static String installedVersion(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(PACKAGE, 0);
            return pi.versionName != null ? pi.versionName : "?";
        } catch (Exception exc) {
            return null;
        }
    }

    /**
     * Sends a JSON request to PyPIP and returns the JSON reply.
     * Returns null on timeout or when PyPIP is not installed.
     */
    public static String request(Context context, String requestJson, long timeoutMs) {
        final AtomicReference<IBinder> binderRef = new AtomicReference<>();
        final CountDownLatch connected = new CountDownLatch(1);
        final ServiceConnection conn = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder binder) {
                binderRef.set(binder);
                connected.countDown();
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
            }
        };
        boolean bound;
        try {
            Intent intent = new Intent();
            intent.setClassName(PACKAGE, SERVICE);
            bound = context.bindService(intent, conn, Context.BIND_AUTO_CREATE);
        } catch (Exception exc) {
            bound = false;
        }
        if (!bound) {
            return null;
        }
        String result = null;
        try {
            if (!connected.await(15, TimeUnit.SECONDS)) {
                return null;
            }
            IBinder binder = binderRef.get();
            if (binder == null) {
                return null;
            }
            Parcel data = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(DESCRIPTOR);
                data.writeString(requestJson);
                binder.transact(1, data, reply, 0);
                reply.readException();
                result = reply.readString();
                int hasFd = reply.readInt();
                if (hasFd == 1) {
                    ParcelFileDescriptor pfd = reply.readFileDescriptor();
                    if (pfd != null) {
                        try {
                            JSONObject jo = new JSONObject(result);
                            String filename = jo.optString("filename", "package.whl");
                            filename = new File(filename).getName();
                            File dir = new File(context.getCacheDir(), "pypip");
                            if (!dir.isDirectory()) {
                                dir.mkdirs();
                            }
                            File out = new File(dir, filename);
                            try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd);
                                 FileOutputStream fo = new FileOutputStream(out)) {
                                byte[] buf = new byte[32768];
                                int n;
                                while ((n = in.read(buf)) > 0) {
                                    fo.write(buf, 0, n);
                                }
                            }
                            jo.put("file", out.getAbsolutePath());
                            result = jo.toString();
                        } catch (Exception exc) {
                            try {
                                pfd.close();
                            } catch (Exception ignored) {
                            }
                            result = null;
                        }
                    }
                }
            } finally {
                data.recycle();
                reply.recycle();
            }
        } catch (Exception exc) {
            result = null;
        } finally {
            try {
                context.unbindService(conn);
            } catch (Exception ignored) {
            }
        }
        return result;
    }
}
