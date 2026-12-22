package com.kuralpay.core.parser

import kotlinx.serialization.Serializable
import java.util.regex.Matcher
import java.util.regex.Pattern

// ---------------------------------------------------------------------------
// JSON model of assets/parser_rules.json
// ---------------------------------------------------------------------------

@Serializable
data class RuleFile(
    val version: Int,
    /** Reusable regex fragments, referenced in patterns as ${NAME}. */
    val macros: Map<String, String> = emptyMap(),
    /** Checked first for every app: any match means "not an incoming payment". */
    val reject: List<RuleDef> = emptyList(),
    /** Credit rules shared by all apps (unless an app sets useCommon = false). */
    val common: List<RuleDef> = emptyList(),
    /** Per-package additions, keyed by Android package name (and "sms" for bank SMS). */
    val apps: Map<String, AppRules> = emptyMap(),
    val sms: SmsRules = SmsRules(),
)

@Serializable
data class SmsRules(
    /**
     * Bank codes found in DLT sender IDs ("AX-HDFCBK" -> HDFCBK). Only these senders are read;
     * SMS from phone numbers are ignored, so a person can't fake a credit message.
     */
    val senders: List<String> = emptyList(),
)

@Serializable
data class RuleDef(
    val id: String,
    /** Java regex. Use named groups (?<amount>..), (?<name>..), (?<vpa>..), (?<utr>..). */
    val pattern: String,
)

@Serializable
data class AppRules(
    /** Also try the shared [RuleFile.common] rules after this app's own rules. */
    val useCommon: Boolean = true,
    /** Notification categories to ignore for this app, e.g. "msg" for chat messages. */
    val skipCategories: List<String> = emptyList(),
    val credit: List<RuleDef> = emptyList(),
    val reject: List<RuleDef> = emptyList(),
)

// ---------------------------------------------------------------------------
// Compiled form
// ---------------------------------------------------------------------------

/**
 * A compiled rule. Named groups are rewritten to numbered groups at compile time,
 * because Matcher.group(String) only exists on Android 8.0+ and minSdk is 24.
 */
class CompiledRule(
    val id: String,
    val pattern: Pattern,
    private val groupIndex: Map<String, Int>,
) {
    /** Returns a matcher positioned on the first match, or null. */
    fun find(text: String): Matcher? = pattern.matcher(text).takeIf { it.find() }

    fun group(matcher: Matcher, name: String): String? =
        groupIndex[name]?.let { matcher.group(it) }
}

class CompiledAppRules(
    val useCommon: Boolean,
    val skipCategories: Set<String>,
    val credit: List<CompiledRule>,
    val reject: List<CompiledRule>,
)

class CompiledRules(
    val version: Int,
    val reject: List<CompiledRule>,
    val common: List<CompiledRule>,
    val apps: Map<String, CompiledAppRules>,
    /** Upper-case bank codes for SMS sender IDs. */
    val smsSenders: List<String> = emptyList(),
)
