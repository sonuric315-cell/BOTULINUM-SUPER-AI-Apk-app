package com.example.domain

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import com.example.data.model.HardwareProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

data class HardwareTelemetry(
    val deviceModel: String,
    val cpuCores: Int,
    val abi: String,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val freeStorageGb: Double,
    val totalStorageGb: Double,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val thermalStatusLabel: String,
    val networkAvailable: Boolean,
    val recommendedProfile: HardwareProfile,
    val recommendedModelNote: String
)

data class BenchmarkReport(
    val cpuScoreOpsPerSec: Long,
    val cpuElapsedMs: Long,
    val ramThroughputMbPerSec: Double,
    val storageWriteMs: Long,
    val recommendedProfile: HardwareProfile
)

object HardwareTelemetryEngine {

    fun initialPlaceholder(): HardwareTelemetry {
        val cores = Runtime.getRuntime().availableProcessors()
        return HardwareTelemetry(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            cpuCores = cores,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            totalRamMb = 4096L,
            availableRamMb = 2048L,
            freeStorageGb = 16.0,
            totalStorageGb = 64.0,
            batteryPercent = 100,
            isCharging = true,
            thermalStatusLabel = "Nominal",
            networkAvailable = true,
            recommendedProfile = HardwareProfile.BALANCED,
            recommendedModelNote = "Use Gemini 4 Hydrogen with Flash-Lite fallback (8K context)"
        )
    }

    fun collectTelemetry(context: Context): HardwareTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStorageGb = (stat.blockCountLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val freeStorageGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val thermalLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            when (pm?.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Light Warmth"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate (Throttle)"
                PowerManager.THERMAL_STATUS_SEVERE,
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "High Thermal Alert"
                else -> "Nominal"
            }
        } else {
            "Nominal"
        }

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        val caps = if (network != null) cm.getNetworkCapabilities(network) else null
        val isOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val cores = Runtime.getRuntime().availableProcessors()
        val profile = when {
            totalRamMb < 3500 || availRamMb < 700 || batteryPct < 15 && !isCharging || thermalLabel.contains("Alert") ->
                HardwareProfile.LOW_RESOURCE
            totalRamMb >= 7500 && cores >= 8 ->
                HardwareProfile.HIGH_PERFORMANCE
            else ->
                HardwareProfile.BALANCED
        }

        val modelRec = when (profile) {
            HardwareProfile.LOW_RESOURCE -> "Use Gemini 3.5 Flash-Lite or Local RAG (compact 3.2K context)"
            HardwareProfile.BALANCED -> "Use Gemini 4 Hydrogen with Flash-Lite fallback (8K context)"
            HardwareProfile.HIGH_PERFORMANCE -> "Full Gemini 4 Hydrogen / Argon + multi-agent parallel plan"
        }

        return HardwareTelemetry(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            cpuCores = cores,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            freeStorageGb = freeStorageGb,
            totalStorageGb = totalStorageGb,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            thermalStatusLabel = thermalLabel,
            networkAvailable = isOnline,
            recommendedProfile = profile,
            recommendedModelNote = modelRec
        )
    }

    suspend fun runMicroBenchmark(context: Context): BenchmarkReport = withContext(Dispatchers.Default) {
        // 1. CPU Integer + Floating-point prime/trig benchmark
        val cpuStart = System.nanoTime()
        var acc = 0.0
        val iterations = 180_000
        for (i in 1..iterations) {
            acc += sqrt(i.toDouble()) * 1.000123
        }
        val cpuElapsedMs = ((System.nanoTime() - cpuStart) / 1_000_000L).coerceAtLeast(1L)
        val opsPerSec = ((iterations.toDouble() / cpuElapsedMs) * 1000.0).toLong() + if (acc > 0) 0 else 0

        // 2. RAM allocation & copy throughput (4 MB buffer)
        val memStart = System.nanoTime()
        val bufA = ByteArray(4 * 1024 * 1024) { (it and 0xFF).toByte() }
        val bufB = bufA.copyOf()
        val memElapsedNs = (System.nanoTime() - memStart).coerceAtLeast(1L)
        val ramMbPerSec = (4.0 / (memElapsedNs / 1_000_000_000.0))

        // 3. Temp storage write/cleanup test in app cache
        val ioStart = System.nanoTime()
        val tempFile = java.io.File(context.cacheDir, "bench_tmp.bin")
        tempFile.writeBytes(bufB.copyOfRange(0, 512 * 1024))
        tempFile.delete()
        val storageMs = ((System.nanoTime() - ioStart) / 1_000_000L).coerceAtLeast(1L)

        val telemetry = collectTelemetry(context)
        val profile = when {
            cpuElapsedMs > 90 || telemetry.totalRamMb < 3500 -> HardwareProfile.LOW_RESOURCE
            cpuElapsedMs < 25 && telemetry.totalRamMb >= 7000 -> HardwareProfile.HIGH_PERFORMANCE
            else -> HardwareProfile.BALANCED
        }

        BenchmarkReport(
            cpuScoreOpsPerSec = opsPerSec,
            cpuElapsedMs = cpuElapsedMs,
            ramThroughputMbPerSec = ramMbPerSec,
            storageWriteMs = storageMs,
            recommendedProfile = profile
        )
    }
}
