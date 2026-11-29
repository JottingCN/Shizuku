package moe.shizuku.common.util;

import android.content.pm.IPackageManager;
import android.content.pm.PackageInfo;
import android.util.Log;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;

import rikka.hidden.compat.util.SystemServiceBinder;

/**
 * Android 17 (API 37) changed the return type of
 * {@code IPackageManager.getInstalledPackages(long, int)} from {@code ParceledListSlice} to
 * {@code PackageInfoList}. The JVM method descriptor contains the return type, so code compiled
 * against the old signature fails with {@link NoSuchMethodError} and the app list ends up empty
 * (the manager shows no authorized apps, and the server cannot send its binder to clients).
 * <p>
 * Both the Android 13+ {@code long} flags variant and the list wrapper's {@code getList()} method
 * are resolved at runtime, so neither the old nor the new return type is linked directly.
 */
public final class InstalledPackagesCompat {

    private static final String TAG = "InstalledPackagesCompat";

    // Shares the Shizuku binder wrapper the manager installs through
    // SystemServiceBinder.setOnGetBinderListener, so privileged calls still go through the server.
    private static final SystemServiceBinder<IPackageManager> PACKAGE_MANAGER =
            new SystemServiceBinder<>("package", IPackageManager.Stub::asInterface);

    private static volatile Method getInstalledPackages;

    private InstalledPackagesCompat() {
    }

    public static List<PackageInfo> getInstalledPackagesNoThrow(long flags, int userId) {
        try {
            return getInstalledPackages(flags, userId);
        } catch (Throwable tr) {
            Log.w(TAG, "Failed to get installed packages for user " + userId, tr);
            return Collections.emptyList();
        }
    }

    public static List<PackageInfo> getInstalledPackages(long flags, int userId) throws Throwable {
        IPackageManager pm = PACKAGE_MANAGER.get();
        if (pm == null) {
            return Collections.emptyList();
        }

        Method method = getInstalledPackages;
        if (method == null) {
            try {
                method = IPackageManager.class.getMethod("getInstalledPackages", long.class, int.class);
            } catch (NoSuchMethodException e) {
                method = IPackageManager.class.getMethod("getInstalledPackages", int.class, int.class);
            }
            getInstalledPackages = method;
        }

        Object slice;
        try {
            slice = method.getParameterTypes()[0] == long.class
                    ? method.invoke(pm, flags, userId)
                    : method.invoke(pm, (int) flags, userId);
        } catch (InvocationTargetException e) {
            throw e.getCause() != null ? e.getCause() : e;
        }

        if (slice == null) {
            return Collections.emptyList();
        }

        Object result;
        try {
            result = slice.getClass().getMethod("getList").invoke(slice);
        } catch (InvocationTargetException e) {
            throw e.getCause() != null ? e.getCause() : e;
        }
        if (result == null) {
            return Collections.emptyList();
        }
        if (!(result instanceof List<?>)) {
            throw new IllegalStateException("Unexpected installed package list type: "
                    + result.getClass().getName());
        }
        @SuppressWarnings("unchecked")
        List<PackageInfo> list = (List<PackageInfo>) result;
        return list;
    }
}
