package com.sisco.tabpigs.utils

data class ActiveMole(
    val id: Long,
    val holeIndex: Int,
    val type: ItemType,
    val expiresAtMs: Long,
)

data class LevelBalanceConfig(
    val maxConcurrentMoles: Int,
    val extraSpawnIntervalMs: Long,
    val secondMoleChance: Int,
    val thirdMoleChance: Int,
    val normalDurationMs: Long,
    val goldenDurationMs: Long,
    val bombDurationMs: Long,
    val goldenChance: Int,
    val bombChance: Int,
)

/**
 * Target skor memakai pola gelombang per 10 level agar ada jeda adaptasi setelah mengalahkan Boss:
 * - Lv 1–9  : 21, 24, 27, 30, 33, 36, 39, 42, 45
 * - Lv 11–19: 36, 39, 42, 45, 48, 51, 54, 57, 60 (mulai setara Lv 6)
 */
fun calculateTargetScore(level: Int): Int {
    val safeLevel = level.coerceAtLeast(1)
    val tier = (safeLevel - 1) / 10
    val stageInTier = (safeLevel - 1) % 10
    val tierBase = 21 + (tier * 15)
    return tierBase + (stageInTier * 3)
}

/**
 * Durasi bermain level normal: 25 detik untuk Lv 1–19.
 */
fun getNormalTotalTimeMs(@Suppress("UNUSED_PARAMETER") level: Int): Long {
    return 25000L
}

fun getLevelBalanceConfig(level: Int): LevelBalanceConfig {
    val safeLevel = level.coerceAtLeast(1)
    // Chapter 2 (Lv 11+) memulai ritme kecepatan & multi-spawn dari setara Lv 6 (mundur 5 tahap per chapter)
    val tier = (safeLevel - 1) / 10
    val effectiveLevel = (safeLevel - tier * 5).coerceAtLeast(1)

    return LevelBalanceConfig(
        maxConcurrentMoles = when {
            safeLevel <= 3 -> 1
            safeLevel <= 16 -> 2
            else -> 3
        },
        // Jeda cek multi-spawn mengikuti effectiveLevel (Lv 11 = setara Lv 6 yaitu 580ms -> turun ke 300ms)
        extraSpawnIntervalMs = when {
            effectiveLevel <= 3 -> 1000L
            else -> (700L - (effectiveLevel - 4) * 60L).coerceAtLeast(300L)
        },
        // Lv 11 mulai di 44% (setara Lv 6), lalu naik ke maksimal 70%
        secondMoleChance = when {
            effectiveLevel <= 3 -> 0
            else -> (20 + (effectiveLevel - 4) * 12).coerceAtMost(70)
        },
        // Lubang ke-3 baru terbuka di Lv 17–19 secara perlahan (15% -> 25% -> 35%)
        thirdMoleChance = when {
            safeLevel <= 16 -> 0
            safeLevel == 17 -> 15
            safeLevel == 18 -> 25
            safeLevel == 19 -> 35
            else -> (35 + (safeLevel - 20) * 10).coerceAtMost(70)
        },
        // Durasi tampil babi biasa di Lv 11 = 1700ms (sama seperti Lv 6), turun bertahap ke 1100ms
        normalDurationMs = (2200L - (effectiveLevel - 1) * 100L).coerceAtLeast(1100L),
        goldenDurationMs = (1450L - (effectiveLevel - 1) * 30L).coerceAtLeast(950L),
        bombDurationMs = 1050L,
        goldenChance = 8,
        bombChance = if (safeLevel <= 3) 10 else 12
    )
}

/**
 * Total HP Boss pada kelipatan level 10.
 * Lv 10 = 50 pukulan, Lv 20 = 65 pukulan, dst. (mentok 95 agar tetap nyaman dimainkan kasual).
 */
fun getBossMaxHp(level: Int): Int {
    val bossTier = ((level - 1) / 10).coerceAtLeast(0)
    return (50 + bossTier * 15).coerceAtMost(95)
}

/**
 * Waktu bertarung Boss (Lv 10 = 30 detik, Lv 20 = 30 detik, Lv 30+ naik bertahap mentok 42 detik).
 */
fun getBossTotalTimeMs(level: Int): Long {
    if (level <= 20) return 30000L
    val extraTier = ((level - 21) / 10) + 1
    return (30000L + extraTier * 3000L).coerceAtMost(42000L)
}

/**
 * Jumlah pukulan sebelum Boss menyelam & memunculkan jebakan Pig Bomb.
 * Lv 10 = 8..10 pukulan, Lv 20+ = 7..9 pukulan.
 */
fun getBossDiveHitRange(level: Int): IntRange {
    return if (level >= 20) 7..9 else 8..10
}

/**
 * Durasi jebakan Pig Bomb tampil sebelum menghilang di arena Boss.
 */
fun getBossTrapDurationMs(level: Int): Long {
    return if (level >= 20) 850L else 950L
}
