package com.deseneplay.data.remote

import android.os.SystemClock
import android.util.Log
import okhttp3.Call
import okhttp3.EventListener
import java.io.IOException

/**
 * Debug-only request log: one line per call with its size and wall time.
 *
 * `adb logcat -s NetTraffic`. It covers page fetches and poster images,
 * because Coil shares the app's client. Every line is data, no behaviour.
 */
class NetTrafficLog : EventListener() {

    private val startedAt = HashMap<Call, Long>()

    override fun callStart(call: Call) {
        startedAt[call] = SystemClock.elapsedRealtime()
    }

    override fun responseBodyEnd(call: Call, byteCount: Long) {
        val ms = SystemClock.elapsedRealtime() - (startedAt[call] ?: SystemClock.elapsedRealtime())
        Log.d(TAG, "GET ${call.request().url} bytes=$byteCount ms=$ms")
    }

    override fun callFailed(call: Call, ioe: IOException) {
        val ms = SystemClock.elapsedRealtime() - (startedAt[call] ?: SystemClock.elapsedRealtime())
        Log.d(TAG, "FAIL ${call.request().url} ms=$ms ${ioe.javaClass.simpleName}")
    }

    override fun callEnd(call: Call) {
        startedAt.remove(call)
    }

    private companion object {
        const val TAG = "NetTraffic"
    }
}
