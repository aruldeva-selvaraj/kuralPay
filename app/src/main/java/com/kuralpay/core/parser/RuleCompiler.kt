package com.kuralpay.core.parser

import android.content.Context
import kotlinx.serialization.json.Json
import java.util.regex.Pattern

/** Turns a [RuleFile] into ready-to-use [CompiledRules]. Pure JVM, so it's unit-testable. */
object RuleCompiler {

    private val macroToken = Regex("""\$\{([A-Z][A-Z_]*)\}""")
    private const val MAX_MACRO_DEPTH = 3

    /** Case-insensitive (incl. non-ASCII); ^ and $ match at line breaks. */
    private const val FLAGS = Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE or Pattern.MULTILINE

    fun compile(file: RuleFile): CompiledRules {
        fun List<RuleDef>.compileAll() = map { compileRule(it, file.macros) }
        return CompiledRules(
            version = file.version,
            reject = file.reject.compileAll(),
            common = file.common.compileAll(),
            apps = file.apps.mapValues { (_, app) ->
                CompiledAppRules(
                    useCommon = app.useCommon,
                    skipCategories = app.skipCategories.toSet(),
                    credit = app.credit.compileAll(),
                    reject = app.reject.compileAll(),
                )
            },
            smsSenders = file.sms.senders.map { it.trim().uppercase() }.filter { it.isNotEmpty() },
        )
    }

    fun compileRule(def: RuleDef, macros: Map<String, String>): CompiledRule {
        val expanded = expandMacros(def.pattern, macros)
        val (plain, groups) = stripNamedGroups(expanded)
        val pattern = try {
            Pattern.compile(plain, FLAGS)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid regex in rule '${def.id}': ${e.message}", e)
        }
        return CompiledRule(def.id, pattern, groups)
    }

    /** Replaces ${NAME} tokens with macro bodies (macros may reference other macros). */
    internal fun expandMacros(pattern: String, macros: Map<String, String>): String {
        var result = pattern
        repeat(MAX_MACRO_DEPTH) {
            if (!macroToken.containsMatchIn(result)) return result
            // The lambda form of replace() inserts the text literally (no $ / \ processing).
            result = macroToken.replace(result) { match ->
                macros[match.groupValues[1]]
                    ?: throw IllegalArgumentException("Unknown macro ${match.value} in: $pattern")
            }
        }
        require(!macroToken.containsMatchIn(result)) { "Macros nested too deeply in: $pattern" }
        return result
    }

    /**
     * Rewrites (?<name>...) as plain (...) and returns name -> group number.
     * Skips escapes and character classes; leaves (?:...), lookarounds and (?<=...)/(?<!...) alone.
     */
    internal fun stripNamedGroups(pattern: String): Pair<String, Map<String, Int>> {
        val out = StringBuilder(pattern.length)
        val groups = mutableMapOf<String, Int>()
        var groupCount = 0
        var inClass = false
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            when {
                c == '\\' -> {
                    out.append(c)
                    if (i + 1 < pattern.length) out.append(pattern[i + 1])
                    i += 2
                    continue
                }
                inClass -> {
                    if (c == ']') inClass = false
                    out.append(c)
                }
                c == '[' -> {
                    inClass = true
                    out.append(c)
                }
                c == '(' && isNamedGroupStart(pattern, i) -> {
                    val end = pattern.indexOf('>', i + 3)
                    require(end > i + 3) { "Unterminated group name in: $pattern" }
                    val name = pattern.substring(i + 3, end)
                    require(name !in groups) { "Duplicate group <$name> in: $pattern" }
                    groupCount++
                    groups[name] = groupCount
                    out.append('(')
                    i = end + 1
                    continue
                }
                c == '(' && pattern.startsWith("(?", i) -> out.append(c) // non-capturing / lookaround / flags
                c == '(' -> {
                    groupCount++
                    out.append(c)
                }
                else -> out.append(c)
            }
            i++
        }
        return out.toString() to groups
    }

    private fun isNamedGroupStart(pattern: String, i: Int): Boolean =
        pattern.startsWith("(?<", i) &&
            i + 3 < pattern.length &&
            pattern[i + 3] != '=' &&
            pattern[i + 3] != '!'
}

/** Loads the rule file from JSON text or from the app's assets. */
object RuleLoader {

    const val ASSET_NAME = "parser_rules.json"

    private val json = Json { ignoreUnknownKeys = true }

    fun load(jsonText: String): CompiledRules =
        RuleCompiler.compile(json.decodeFromString(RuleFile.serializer(), jsonText))

    fun loadFromAssets(context: Context): CompiledRules =
        context.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { load(it.readText()) }
}
