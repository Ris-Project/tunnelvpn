package com.oneftunnel.app

import android.net.VpnService

/** VPNService entry point scaffold. TUN routing and engine lifecycle must be implemented. */
class TunnelVpnService : VpnService() {
    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
        // TODO: create foreground notification, establish Builder().establish(),
        // connect the TUN file descriptor to the selected native tunnel engine,
        // handle stop/reconnect and close all descriptors safely.
        return START_NOT_STICKY
    }
}
