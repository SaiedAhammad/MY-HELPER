package com.myhelper.app.feature.vpn

internal object OpenVpn3Native {
    @Volatile
    private var loadAttempted = false

    @Volatile
    var isAvailable: Boolean = false
        private set

    fun ensureLoaded(): Boolean {
        if (loadAttempted) return isAvailable
        synchronized(this) {
            if (!loadAttempted) {
                loadAttempted = true
                isAvailable = runCatching {
                    System.loadLibrary("myhelper_vpn_engine")
                    true
                }.getOrDefault(false)
            }
        }
        return isAvailable
    }

    external fun nativeCreate(bridge: Any, profile: ByteArray, debugLog: Boolean): Long
    external fun nativeCreateWithCreds(
        bridge: Any,
        profile: ByteArray,
        username: String,
        password: String,
        debugLog: Boolean
    ): Long
    external fun nativeStart(handle: Long): Int
    external fun nativeStop(handle: Long)
    external fun nativeReconnect(handle: Long, seconds: Int): Int
    external fun nativeDestroy(handle: Long)
    external fun nativeVersion(): String
}
