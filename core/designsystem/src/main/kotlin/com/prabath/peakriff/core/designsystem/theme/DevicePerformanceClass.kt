package com.prabath.peakriff.core.designsystem.theme

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

enum class DevicePerformanceClass {
    LOW,
    STANDARD,
    HIGH,
}

val LocalPerformanceClass = staticCompositionLocalOf { DevicePerformanceClass.STANDARD }

fun detectPerformanceClass(context: Context): DevicePerformanceClass {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    if (activityManager?.isLowRamDevice == true) {
        return DevicePerformanceClass.LOW
    }
    val memInfo = ActivityManager.MemoryInfo()
    activityManager?.getMemoryInfo(memInfo)
    val totalRamMb = memInfo.totalMem / (1024L * 1024L)
    val cores = Runtime.getRuntime().availableProcessors()
    return when {
        (totalRamMb in 1L..3_200L) || cores <= 4 -> DevicePerformanceClass.LOW
        totalRamMb >= 6_144L && cores >= 8 -> DevicePerformanceClass.HIGH
        else -> DevicePerformanceClass.STANDARD
    }
}
