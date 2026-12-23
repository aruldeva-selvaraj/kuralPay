package com.kuralpay.core.time

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.util.Calendar
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/** Wall-clock time, injectable so tests can control it. */
interface TimeSource {
    fun now(): Long
}

@Singleton
class SystemTimeSource @Inject constructor() : TimeSource {
    override fun now(): Long = System.currentTimeMillis()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TimeModule {
    @Binds
    abstract fun bindTimeSource(impl: SystemTimeSource): TimeSource
}

/** Local-day boundaries using Calendar (java.time needs API 26 or desugaring; minSdk is 24). */
object DayBoundaries {

    fun startOfDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun startOfNextDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = startOfDay(millis, timeZone)
            add(Calendar.DAY_OF_MONTH, 1) // DST-safe, unlike adding 24h
        }.timeInMillis

    /**
     * Material date pickers return the selected *date* as UTC midnight. Converts that to
     * the start of the same calendar date in [timeZone].
     */
    fun localStartOfUtcDate(utcMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        return Calendar.getInstance(timeZone).apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        }.timeInMillis
    }

    /** Local midnight on the 1st of [millis]'s month. */
    fun startOfMonth(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = startOfDay(millis, timeZone)
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis

    /** The [count] local-midnight starts ending with today's, oldest first. */
    fun lastDays(todayStart: Long, count: Int, timeZone: TimeZone = TimeZone.getDefault()): List<Long> =
        (count - 1 downTo 0).map { back ->
            Calendar.getInstance(timeZone).apply {
                timeInMillis = todayStart
                add(Calendar.DAY_OF_MONTH, -back)
            }.timeInMillis
        }

    /** Emits the start of today, then again just after each midnight while collected. */
    fun todayStarts(time: TimeSource): Flow<Long> = flow {
        while (true) {
            val now = time.now()
            emit(startOfDay(now))
            delay((startOfNextDay(now) - now).coerceAtLeast(0) + 1_000)
        }
    }.distinctUntilChanged()
}
