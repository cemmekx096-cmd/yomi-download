// app/src/main/java/id/yomi/app/download/NetworkMonitor.kt
package id.yomi.app.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import id.yomi.app.download.manager.NetworkKind
import id.yomi.app.download.manager.NetworkPolicy
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Membaca jaringan aktif untuk fitur "Hanya Wi-Fi". Android melaporkan dua kemampuan (ada internet,
 * tidak berkuota); aturan sisanya ada di [NetworkPolicy]. Butuh izin ACCESS_NETWORK_STATE.
 */
class NetworkMonitor(context: Context) {

    private val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    private fun kindOf(caps: NetworkCapabilities?): NetworkKind =
        if (caps == null) {
            NetworkKind.NONE
        } else {
            NetworkPolicy.kindOf(
                hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                notMetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            )
        }

    /** Jaringan sekarang (sekali baca). Gagal membaca dianggap berkuota agar "Hanya Wi-Fi" tidak bocor. */
    fun current(): NetworkKind = try {
        val cm = manager
        val network = cm?.activeNetwork
        if (cm == null || network == null) NetworkKind.NONE else kindOf(cm.getNetworkCapabilities(network))
    } catch (e: SecurityException) {
        Log.w(TAG, "tidak bisa membaca jaringan: $e")
        NetworkKind.METERED
    }

    /** Perubahan jaringan aktif; nilai pertama langsung dikirim. */
    fun observe(): Flow<NetworkKind> = callbackFlow {
        val cm = manager
        if (cm == null) {
            trySend(NetworkKind.METERED)
            awaitClose { }
            return@callbackFlow
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(kindOf(caps))
            }

            override fun onLost(network: Network) {
                trySend(current())
            }
        }
        trySend(current())
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (e: SecurityException) {
            Log.w(TAG, "tidak bisa memantau jaringan: $e")
        }
        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (e: IllegalArgumentException) {
                // belum terdaftar
            }
        }
    }.distinctUntilChanged()

    private companion object {
        const val TAG = "YomiNetwork"
    }
}
