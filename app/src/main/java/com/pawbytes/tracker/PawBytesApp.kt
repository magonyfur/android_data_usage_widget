package com.pawbytes.tracker

import android.app.Application
import com.pawbytes.tracker.tracking.TrackingScheduler

class PawBytesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Make sure the sniffer is scheduled and listening for network changes.
        TrackingScheduler.ensureRunning(this)
    }
}
