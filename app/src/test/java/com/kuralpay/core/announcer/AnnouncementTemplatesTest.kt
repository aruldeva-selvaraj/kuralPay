package com.kuralpay.core.announcer

import com.kuralpay.domain.VoiceLanguage.ENGLISH
import com.kuralpay.domain.VoiceLanguage.HINDI
import com.kuralpay.domain.VoiceLanguage.TAMIL
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class AnnouncementTemplatesTest {

    private fun amt(value: String) = BigDecimal(value)

    // English
    @Test
    fun `english with name`() = assertEquals(
        "Received 500 rupees from Ramesh",
        AnnouncementTemplates.build(ENGLISH, amt("500"), "Ramesh", null),
    )

    @Test
    fun `english with paise and app`() = assertEquals(
        "Received 1250 rupees and 50 paise from Priya on Google Pay",
        AnnouncementTemplates.build(ENGLISH, amt("1250.50"), "Priya", "Google Pay"),
    )

    @Test
    fun `english without name`() = assertEquals(
        "Received 500 rupees",
        AnnouncementTemplates.build(ENGLISH, amt("500.00"), null, null),
    )

    @Test
    fun `english singular forms`() {
        assertEquals("1 rupee", AnnouncementTemplates.amountPhrase(ENGLISH, amt("1")))
        assertEquals("1 rupee and 1 paisa", AnnouncementTemplates.amountPhrase(ENGLISH, amt("1.01")))
        assertEquals("50 paise", AnnouncementTemplates.amountPhrase(ENGLISH, amt("0.50")))
    }

    @Test
    fun `large amounts are plain digits`() =
        assertEquals("125000 rupees", AnnouncementTemplates.amountPhrase(ENGLISH, amt("125000")))

    @Test
    fun `blank name is omitted`() = assertEquals(
        "Received 10 rupees",
        AnnouncementTemplates.build(ENGLISH, amt("10"), "  ", null),
    )

    // Tamil
    @Test
    fun `tamil with name`() = assertEquals(
        "Ramesh அவர்களிடமிருந்து 500 ரூபாய் வந்துள்ளது",
        AnnouncementTemplates.build(TAMIL, amt("500"), "Ramesh", null),
    )

    @Test
    fun `tamil with app and paise`() = assertEquals(
        "Ramesh அவர்களிடமிருந்து Google Pay மூலம் 1250 ரூபாய் 50 பைசா வந்துள்ளது",
        AnnouncementTemplates.build(TAMIL, amt("1250.50"), "Ramesh", "Google Pay"),
    )

    @Test
    fun `tamil without name`() = assertEquals(
        "500 ரூபாய் வந்துள்ளது",
        AnnouncementTemplates.build(TAMIL, amt("500"), null, null),
    )

    // Hindi
    @Test
    fun `hindi with name`() = assertEquals(
        "Ramesh से 500 रुपये प्राप्त हुए",
        AnnouncementTemplates.build(HINDI, amt("500"), "Ramesh", null),
    )

    @Test
    fun `hindi with app`() = assertEquals(
        "Ramesh से Google Pay पर 500 रुपये प्राप्त हुए",
        AnnouncementTemplates.build(HINDI, amt("500"), "Ramesh", "Google Pay"),
    )

    @Test
    fun `hindi amounts`() {
        assertEquals("1 रुपया", AnnouncementTemplates.amountPhrase(HINDI, amt("1")))
        assertEquals("1250 रुपये और 50 पैसे", AnnouncementTemplates.amountPhrase(HINDI, amt("1250.50")))
    }
}
