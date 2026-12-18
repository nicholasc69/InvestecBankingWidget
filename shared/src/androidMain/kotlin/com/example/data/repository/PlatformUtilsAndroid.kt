package com.example.data.repository

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Android implementation of [getSyncDateRange] using `java.time.LocalDate`. */
actual fun getSyncDateRange(): Pair<String, String> {
    val toDateStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
    val fromDateStr = LocalDate.now().minusMonths(3).format(DateTimeFormatter.ISO_LOCAL_DATE)
    return Pair(fromDateStr, toDateStr)
}

/** Android implementation of [getCurrentTimeMillis] delegating to [System.currentTimeMillis]. */
actual fun getCurrentTimeMillis(): Long = System.currentTimeMillis()

/** Android JVM monitor object backing [PlatformLock]. */
actual class PlatformLock

/** Android implementation of [withLock] delegating to JVM [synchronized]. */
actual fun <T> PlatformLock.withLock(block: () -> T): T = synchronized(this) { block() }
