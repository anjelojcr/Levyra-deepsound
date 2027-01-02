package com.luc4n3x.levyra.feature.assistant

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

private const val SMALL_REVISION = "Qwen3-0.6B-int4/resolve/677c3daa175e7950962460ef052355a7f92e3049/"
internal const val MIB = 1048576L

internal enum class DjSize(
    val label: String,
    val fileName: String,
    val bytes: Long,
    val sha256: String,
    source: String,
    val minimumRam: Int,
    val freeRam: Int,
    val contextTokens: Int
) {
    Light(
        "Qwen3 0.6B", "dj-qwen3-06b-q4.litertlm", 347251840L,
        "2df6821ec12702dafd33915e7a1a1adc7c4b053f3672fd9555dfaf3a114c4139",
        SMALL_REVISION + "qwen3_0.6b_nothink_q4_block32_ekv1280.litertlm", 3500, 1536, 1280
    ),
    Think(
        "Qwen3 0.6B Thinking", "dj-qwen3-06b-thinking.litertlm", 347251840L,
        "312ce4e6bc0816edf844b9b7e66542648a89440b54822c3581e48a19e9ff5715",
        SMALL_REVISION + "qwen3_0.6b_q4_block32_ekv1280.litertlm", 3500, 1536, 1280
    ),
    Medium(
        "Qwen3 1.7B", "dj-qwen3-17b.litertlm", 977184032L,
        "2a72330b504a6596d53a2c00923c57173b10f1b83e6a541213ffec08d1fc5de8",
        "Qwen3-1.7B/resolve/3e71fdc616e563401dead2e0992fbf39c79390f6/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
        5200, 2304, 2048
    ),
    Large(
        "Qwen3 4B Thinking", "dj-qwen3-4b-thinking.litertlm", 2274213888L,
        "7552c685cecd29145f92e7ba3b0f075eecdc5d2c5c15f45fda1e7bc9bda7d183",
        "Qwen3-4B-Thinking-2507/resolve/53dbe669b8b6be7a942d015eaf496fee98b95e2b/Qwen3_4b_thinking_dynamic_wi4b32_afp32.litertlm",
        7100, 3584, 2560
    );

    val url = "https://huggingface.co/litert-community/" + source
    val cacheReserve get() = bytes + 144 * MIB
    val downloadReserve get() = bytes + cacheReserve
    fun thinking(requested: Boolean) = this == Think || this == Large || this == Medium && requested
}

internal enum class DjLength(val key: String, val tokens: Int, val sentences: String) {
    Short("djShort", 96, "1 or 2 short sentences"),
    Normal("djNormal", 192, "3 or 4 sentences"),
    Detailed("djDetailed", 320, "up to 7 sentences with practical examples")
}

internal data class DjLocalOptions(
    val selected: DjSize = DjSize.Light,
    val active: Boolean = false,
    val think: Boolean = false,
    val length: DjLength = DjLength.Short,
    val remember: Boolean = false
)

internal data class DjHardware(
    val total: Long,
    val available: Long,
    val low: Boolean,
    val storage: Long,
    val ready: Boolean,
    val cores: Int,
    val graphics: Int,
    val battery: Int,
    val thermal: Int,
    val processor: String
) {
    fun fits(model: DjSize) = enoughDjMemory(total, available, low, model)

    fun recommend(installed: Set<DjSize>, firstMs: Map<DjSize, Long>): DjSize {
        val medium = DjSize.Medium
        return if (ready && total >= 7000 * MIB && cores >= 6 && graphics >= 0x30000 &&
            fits(medium) && (medium in installed || storage >= medium.downloadReserve) &&
            (firstMs[medium] ?: 0) <= 30000 && (firstMs[DjSize.Light] ?: 0) <= 15000
        ) medium else DjSize.Light
    }
}

internal fun enoughDjMemory(total: Long, available: Long, low: Boolean, size: DjSize = DjSize.Light) =
    !low && total >= size.minimumRam * MIB && available >= size.freeRam * MIB

internal fun Context.djHardware(): DjHardware {
    val service = getSystemService(ActivityManager::class.java)
    val memory = ActivityManager.MemoryInfo()
    service?.getMemoryInfo(memory)
    val battery = getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    val heat = if (Build.VERSION.SDK_INT >= 29) getSystemService(PowerManager::class.java)?.currentThermalStatus else null
    return DjHardware(
        memory.totalMem, memory.availMem, memory.lowMemory, noBackupFilesDir.usableSpace, canAnalyzeMusic(),
        Runtime.getRuntime().availableProcessors(), service?.deviceConfigurationInfo?.reqGlEsVersion ?: 0,
        battery?.takeIf { it in 0..100 } ?: -1, heat ?: -1,
        if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE
    )
}

internal data class DjReport(
    val hardware: DjHardware,
    val installed: Set<DjSize>,
    val firstMs: Map<DjSize, Long>
)
