package moe.shizuku.common.util;

import android.content.pm.UserInfo;
import android.os.Build;
import android.os.IUserManager;
import android.os.RemoteException;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import rikka.hidden.compat.util.SystemServiceBinder;

/**
 * Android 17 (API 37) removed
 * {@code IUserManager.getUsers(boolean excludePartial, boolean excludeDying,
 * boolean excludePreCreated)}; only {@code getUsers(boolean excludeDying)} is left.
 * <p>
 * The compat library in use is compiled against the three-argument version and calls it on every
 * release from Android 11 up, so on Android 17 it throws {@link NoSuchMethodError} and only user 0
 * is seen (apps in a work profile or dual-app space disappear). The one-argument spelling is used
 * from Android 16 up, with the other spelling as a fallback for devices that still have only that.
 */
public final class UsersCompat {

    private static final int ANDROID_16 = 36;

    private static final SystemServiceBinder<IUserManager> USER_MANAGER =
            new SystemServiceBinder<>("user", IUserManager.Stub::asInterface);

    private UsersCompat() {
    }

    public static List<UserInfo> getUsers(boolean excludePartial, boolean excludeDying, boolean excludePreCreated) throws RemoteException {
        IUserManager um = USER_MANAGER.get();
        if (um == null) {
            return Collections.emptyList();
        }

        if (Build.VERSION.SDK_INT >= ANDROID_16) {
            try {
                return um.getUsers(excludeDying);
            } catch (NoSuchMethodError ignored) {
                // fall through to the three-argument spelling
            }
        }

        try {
            return um.getUsers(excludePartial, excludeDying, excludePreCreated);
        } catch (NoSuchMethodError ignored) {
            return um.getUsers(excludeDying);
        }
    }

    public static List<UserInfo> getUsersNoThrow(boolean excludePartial, boolean excludeDying, boolean excludePreCreated) {
        try {
            return getUsers(excludePartial, excludeDying, excludePreCreated);
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    public static Collection<Integer> getUserIdsNoThrow() {
        Set<Integer> result = new LinkedHashSet<>();
        try {
            for (UserInfo it : getUsers(true, true, true)) {
                result.add(it.id);
            }
        } catch (Throwable ignored) {
        }
        if (result.isEmpty()) {
            result.add(0);
        }
        return result;
    }
}
