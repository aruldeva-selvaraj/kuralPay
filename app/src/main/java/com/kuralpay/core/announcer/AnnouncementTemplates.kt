package com.kuralpay.core.announcer

import com.kuralpay.domain.VoiceLanguage
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Builds the sentence the TTS engine speaks.
 *
 * These are speech scripts, not UI strings: the announcement language is chosen in
 * Settings independently of the phone's UI language, so they live here rather than
 * in strings.xml. Numbers are written as plain digits (no grouping commas); every
 * Indian TTS voice reads digits natively in its own language ("500" -> "ஐநூறு").
 */
object AnnouncementTemplates {

    /**
     * @param senderName payer's display name, or null to omit it.
     * @param appName e.g. "Google Pay", or null to omit the app.
     */
    fun build(
        language: VoiceLanguage,
        amount: BigDecimal,
        senderName: String?,
        appName: String?,
    ): String {
        val money = amountPhrase(language, amount)
        val name = senderName?.trim()?.takeIf { it.isNotEmpty() }
        val app = appName?.trim()?.takeIf { it.isNotEmpty() }
        return when (language) {
            VoiceLanguage.ENGLISH -> buildString {
                append("Received ").append(money)
                if (name != null) append(" from ").append(name)
                if (app != null) append(" on ").append(app)
            }
            VoiceLanguage.TAMIL -> buildString {
                if (name != null) append(name).append(" அவர்களிடமிருந்து ")
                if (app != null) append(app).append(" மூலம் ")
                append(money).append(" வந்துள்ளது")
            }
            VoiceLanguage.HINDI -> buildString {
                if (name != null) append(name).append(" से ")
                if (app != null) append(app).append(" पर ")
                append(money).append(" प्राप्त हुए")
            }
        }
    }

    /** "1250 rupees and 50 paise" / "1250 ரூபாய் 50 பைசா" / "1250 रुपये और 50 पैसे". */
    fun amountPhrase(language: VoiceLanguage, amount: BigDecimal): String {
        val scaled = amount.setScale(2, RoundingMode.HALF_UP)
        val rupees = scaled.toBigInteger()
        val paise = scaled.remainder(BigDecimal.ONE).movePointRight(2).toInt()
        val isOneRupee = rupees == java.math.BigInteger.ONE

        val rupeePart = when (language) {
            VoiceLanguage.ENGLISH -> "$rupees ${if (isOneRupee) "rupee" else "rupees"}"
            VoiceLanguage.TAMIL -> "$rupees ரூபாய்"
            VoiceLanguage.HINDI -> "$rupees ${if (isOneRupee) "रुपया" else "रुपये"}"
        }
        if (paise == 0) return rupeePart

        val paisePart = when (language) {
            VoiceLanguage.ENGLISH -> "$paise ${if (paise == 1) "paisa" else "paise"}"
            VoiceLanguage.TAMIL -> "$paise பைசா"
            VoiceLanguage.HINDI -> "$paise पैसे"
        }
        if (rupees.signum() == 0) return paisePart
        return when (language) {
            VoiceLanguage.ENGLISH -> "$rupeePart and $paisePart"
            VoiceLanguage.TAMIL -> "$rupeePart $paisePart"
            VoiceLanguage.HINDI -> "$rupeePart और $paisePart"
        }
    }
}
