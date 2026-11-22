package moe.shizuku.manager.adb

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.fragment.app.Fragment

/**
 * Android 17 (API 37) blocks traffic to the local network, mDNS included, for every app that
 * targets it. The wireless debugging ports are found with [android.net.nsd.NsdManager], so without
 * this permission discovery returns nothing and the pairing screen searches forever.
 */
object LocalNetworkPermission {

    const val REQUEST_CODE = 0x1a11

    val isRequired: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN

    fun isGranted(context: Context): Boolean {
        if (!isRequired) {
            return true
        }
        return context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) ==
                PackageManager.PERMISSION_GRANTED
    }

    fun isGrantedResult(requestCode: Int, grantResults: IntArray): Boolean {
        return requestCode == REQUEST_CODE &&
                grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
    }

    /** Returns true when discovery can start right away. */
    fun request(from: Fragment): Boolean {
        if (isGranted(from.requireContext())) {
            return true
        }
        from.requestPermissions(arrayOf(Manifest.permission.ACCESS_LOCAL_NETWORK), REQUEST_CODE)
        return false
    }
}
