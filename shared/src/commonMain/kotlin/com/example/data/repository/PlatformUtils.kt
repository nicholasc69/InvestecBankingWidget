package com.example.data.repository

/**
 * Computes the inclusive `(fromDate, toDate)` ISO-8601 date strings covering the past 3 months
 * for Investec transaction synchronization.
 */
expect fun getSyncDateRange(): Pair<String, String>

/** Returns the current wall-clock time in milliseconds since the Unix epoch. */
expect fun getCurrentTimeMillis(): Long

/** Lightweight platform mutual-exclusion lock primitive for KMP common code. */
expect class PlatformLock()

/** Executes [block] while holding this [PlatformLock] monitor. */
expect fun <T> PlatformLock.withLock(block: () -> T): T
