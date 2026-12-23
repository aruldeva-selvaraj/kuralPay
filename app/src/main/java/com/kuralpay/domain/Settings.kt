package com.kuralpay.domain

/** Supported announcement languages. Tamil is the default ("Kural" = voice). */
enum class VoiceLanguage(val localeTag: String) {
    TAMIL("ta-IN"),
    HINDI("hi-IN"),
    ENGLISH("en-IN"),
}

/**
 * User preferences. Phase 1 only reads [onboardingCompleted]; the other fields
 * are wired up in the Announcer and Settings phases.
 */
data class Settings(
    val onboardingCompleted: Boolean = false,
    val announcementsEnabled: Boolean = true,
    val language: VoiceLanguage = VoiceLanguage.TAMIL,
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val volumeBoostPercent: Int = 0,
    val repeatCount: Int = 1,
    val sayAppName: Boolean = false,
    /** Pause songs/videos during an announcement and resume them after (false = only lower them). */
    val pauseMediaDuringAnnouncement: Boolean = true,
    /** Play a moment of silence first when a Bluetooth speaker is connected, so it wakes up in time. */
    val wakeBluetoothSpeaker: Boolean = true,
    val minimumAmount: Int = 0,
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = 22 * 60,
    val quietEndMinutes: Int = 7 * 60,
    val allowedPackages: Set<String> = SourceApp.defaultAllowlist,
    val smsBackupEnabled: Boolean = false,
    val statusNotificationEnabled: Boolean = false,
    val logOnlyMode: Boolean = false,
)
