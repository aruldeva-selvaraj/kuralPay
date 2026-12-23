package com.kuralpay.core.parser

import com.kuralpay.domain.Payment
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import java.math.BigDecimal

/** Fields extracted from one incoming-payment notification. */
data class ParsedPayment(
    val amount: BigDecimal,
    val senderName: String?,
    val senderVpa: String?,
    val utr: String?,
    /** Id of the rule that matched, for debugging. */
    val ruleId: String,
) {
    fun toPayment(
        sourceApp: SourceApp,
        sourceType: SourceType,
        rawText: String,
        timestamp: Long,
        sourcePackage: String? = null,
    ) = Payment(
        amount = amount,
        senderName = senderName,
        senderVpa = senderVpa,
        utr = utr,
        sourceApp = sourceApp,
        sourceType = sourceType,
        rawText = rawText,
        timestamp = timestamp,
        sourcePackage = sourcePackage,
    )
}

sealed interface ParseResult {
    /** An incoming payment. */
    data class Credit(val payment: ParsedPayment) : ParseResult

    /** Matched a reject rule (sent money, cashback, request, failed, ...). */
    data class Rejected(val ruleId: String) : ParseResult

    /** Nothing recognisable: not a payment, or wording the rules don't know yet. */
    data object NoMatch : ParseResult
}

/**
 * Rule-based parser for UPI notifications.
 *
 * 1. App-level skipped categories (e.g. WhatsApp chat messages) -> Rejected.
 * 2. App + global reject rules -> Rejected. Rejects always win, so "You won ₹50
 *    cashback, received from..." is never announced.
 * 3. Credit rules (app first, then common). A match that yields a sender name wins
 *    immediately; otherwise the first nameless match is used.
 *
 * Rules load lazily on first use (asset read + regex compile, a few ms).
 */
class PaymentParser(rulesProvider: () -> CompiledRules) {

    private val rules: CompiledRules by lazy(rulesProvider)

    val rulesVersion: Int get() = rules.version

    /**
     * True for bank DLT sender IDs such as "AX-HDFCBK", "VM-SBIUPI-S" or a bare "HDFCBK".
     * Phone numbers (digits, '+') never match, so personal SMS are never treated as payments.
     */
    fun isBankSender(sender: String): Boolean {
        val match = dltHeader.matchEntire(sender.trim().uppercase()) ?: return false
        val id = match.groupValues[1]
        if (id.all(Char::isDigit)) return false
        return rules.smsSenders.any { it in id }
    }

    fun parse(packageName: String, text: String, category: String? = null): ParseResult {
        val app = rules.apps[packageName]

        if (category != null && app != null && category in app.skipCategories) {
            return ParseResult.Rejected("category:$category")
        }

        val rejectRules = app?.reject.orEmpty() + rules.reject
        rejectRules.firstOrNull { it.find(text) != null }?.let { return ParseResult.Rejected(it.id) }

        val creditRules = app?.credit.orEmpty() + if (app?.useCommon != false) rules.common else emptyList()
        var fallback: ParsedPayment? = null

        for (rule in creditRules) {
            val matcher = rule.find(text) ?: continue
            val amount = AmountNormalizer.parse(rule.group(matcher, "amount")) ?: continue
            val parsed = ParsedPayment(
                amount = amount,
                senderName = NameCleaner.clean(rule.group(matcher, "name")),
                senderVpa = rule.group(matcher, "vpa")?.let(VpaExtractor::normalize) ?: VpaExtractor.find(text),
                utr = rule.group(matcher, "utr") ?: UtrExtractor.find(text),
                ruleId = rule.id,
            )
            if (parsed.senderName != null) return ParseResult.Credit(parsed)
            if (fallback == null) fallback = parsed
        }

        return fallback?.let { ParseResult.Credit(it) } ?: ParseResult.NoMatch
    }

    companion object {
        /** Key in parser_rules.json "apps" for bank-SMS rules. */
        const val SMS_KEY = "sms"

        /** Optional 2-letter operator prefix, 3–9 char header, optional "-S/-T/-P/-G" suffix. */
        private val dltHeader = Regex("""^(?:[A-Z]{2}-)?([A-Z0-9]{3,9})(?:-[A-Z])?$""")
    }
}
