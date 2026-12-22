package com.kuralpay.core.listener

import android.app.Notification
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterTest {

    private val allowed = setOf("com.phonepe.app", "net.one97.paytm")

    @Test
    fun `allowlisted package passes`() {
        assertTrue(NotificationFilter.shouldProcess(snapshot(packageName = "com.phonepe.app"), allowed, testConfig))
    }

    @Test
    fun `other packages are rejected`() {
        assertFalse(NotificationFilter.shouldProcess(snapshot(packageName = "com.whatsapp"), allowed, testConfig))
    }

    @Test
    fun `group summaries, ongoing and foreground-service notifications are rejected`() {
        listOf(
            Notification.FLAG_GROUP_SUMMARY,
            Notification.FLAG_ONGOING_EVENT,
            Notification.FLAG_FOREGROUND_SERVICE,
        ).forEach { flag ->
            assertFalse(NotificationFilter.shouldProcess(snapshot(flags = flag), allowed, testConfig))
        }
    }

    @Test
    fun `own debug test notifications pass only in debug config`() {
        val own = snapshot(packageName = "com.kuralpay.debug", channelId = NotificationFilter.DEBUG_CHANNEL_ID)
        assertTrue(NotificationFilter.shouldProcess(own, allowed, testConfig))
        assertFalse(
            NotificationFilter.shouldProcess(own, allowed, testConfig.copy(allowDebugTestNotifications = false)),
        )
    }

    @Test
    fun `own notifications on other channels are rejected`() {
        val own = snapshot(packageName = "com.kuralpay.debug", channelId = "status")
        assertFalse(NotificationFilter.shouldProcess(own, allowed, testConfig))
    }
}
