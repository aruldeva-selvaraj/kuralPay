package com.kuralpay.core.listener

/** Builds snapshots for tests with sensible defaults. */
fun snapshot(
    packageName: String = "com.phonepe.app",
    title: String? = null,
    text: String? = null,
    bigText: String? = null,
    subText: String? = null,
    summaryText: String? = null,
    textLines: List<String> = emptyList(),
    ticker: String? = null,
    flags: Int = 0,
    channelId: String? = null,
    key: String = "0|$packageName|1|null|10001",
    whenTime: Long = 1_000L,
    postTime: Long = 1_000L,
) = NotificationSnapshot(
    key = key,
    packageName = packageName,
    postTime = postTime,
    whenTime = whenTime,
    flags = flags,
    channelId = channelId,
    category = null,
    title = title,
    text = text,
    bigText = bigText,
    subText = subText,
    summaryText = summaryText,
    textLines = textLines,
    ticker = ticker,
)

val testConfig = ProcessorConfig(ownPackageName = "com.kuralpay.debug", allowDebugTestNotifications = true)
