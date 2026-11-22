package moe.shizuku.common.util;

import android.content.pm.IPackageManager;
import android.content.pm.PackageInfo;
import android.content.pm.ParceledListSlice;
import android.os.Build;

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
 * Both the Android 13+ {@code long} flags variant and the {@code PackageInfoList} return type are
 * resolved at runtime. {@code PackageInfoList} extends {@code ParceledListSlice}, so
 * {@code getList()} works for either return type without touching the concrete class.
 */
public final class InstalledPackagesCompat {

    private static final int ANDROID_13 = 33;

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
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @SuppressWarnings("unchecked")
    public static List<PackageInfo> getInstalledPackages(long flags, int userId) throws Throwable {
        IPackageManager pm = PACKAGE_MANAGER.get();
        if (pm == null) {
            return Collections.emptyList();
        }

        Method method = getInstalledPackages;
        if (method == null) {
            Class<IPackageManager> iface = IPackageManager.class;
            method = Build.VERSION.SDK_INT >= ANDROID_13
                    ? iface.getMethod("getInstalledPackages", long.class, int.class)
                    : iface.getMethod("getInstalledPackages", int.class, int.class);
            getInstalledPackages = method;
        }

        Object slice;
        try {
            slice = Build.VERSION.SDK_INT >= ANDROID_13
                    ? method.invoke(pm, flags, userId)
                    : method.invoke(pm, (int) flags, userId);
        } catch (InvocationTargetException e) {
            throw e.getCause() != null ? e.getCause() : e;
        }

        if (slice == null) {
            return Collections.emptyList();
        }

        List<PackageInfo> list = ((ParceledListSlice<PackageInfo>) slice).getList();
        return list != null ? list : Collections.<PackageInfo>emptyList();
    }
}
