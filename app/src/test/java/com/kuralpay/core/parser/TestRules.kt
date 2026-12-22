package com.kuralpay.core.parser

import java.io.File

/** Loads the real assets/parser_rules.json so tests exercise the shipped rules. */
object TestRules {

    val parser: PaymentParser by lazy { PaymentParser { RuleLoader.load(readRulesJson()) } }

    fun readRulesJson(): String {
        // Gradle runs unit tests from the module dir; IDEs sometimes use the project root.
        val candidates = listOf(
            "src/main/assets/${RuleLoader.ASSET_NAME}",
            "app/src/main/assets/${RuleLoader.ASSET_NAME}",
        ).map(::File)
        val file = candidates.firstOrNull { it.exists() }
            ?: error("parser_rules.json not found; tried ${candidates.map { it.absolutePath }}")
        return file.readText(Charsets.UTF_8)
    }
}
