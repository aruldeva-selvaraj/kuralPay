package com.kuralpay.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleCompilerTest {

    @Test
    fun `named groups become numbered groups`() {
        val (plain, groups) = RuleCompiler.stripNamedGroups("(?<amount>\\d+) from (?<name>\\w+)")
        assertEquals("(\\d+) from (\\w+)", plain)
        assertEquals(mapOf("amount" to 1, "name" to 2), groups)
    }

    @Test
    fun `plain groups are counted, non-capturing groups and lookbehinds are not`() {
        val (plain, groups) = RuleCompiler.stripNamedGroups("(a)(?:b)(?<=c)(?<!d)(?=e)(?<x>f)")
        assertEquals("(a)(?:b)(?<=c)(?<!d)(?=e)(f)", plain)
        assertEquals(mapOf("x" to 2), groups)
    }

    @Test
    fun `parentheses inside escapes and character classes are ignored`() {
        val (plain, groups) = RuleCompiler.stripNamedGroups("\\(x\\)[()](?<n>y)")
        assertEquals("\\(x\\)[()](y)", plain)
        assertEquals(mapOf("n" to 1), groups)
    }

    @Test
    fun `unicode property escapes survive`() {
        val (plain, _) = RuleCompiler.stripNamedGroups("(?<name>\\p{L}[\\p{L}\\p{M} ]+)")
        assertEquals("(\\p{L}[\\p{L}\\p{M} ]+)", plain)
    }

    @Test
    fun `macros expand literally, including backslashes and dollars`() {
        val result = RuleCompiler.expandMacros("x\${A}y", mapOf("A" to "\\d+\\$"))
        assertEquals("x\\d+\\\$y", result)
    }

    @Test
    fun `nested macros expand`() {
        val result = RuleCompiler.expandMacros("\${OUTER}", mapOf("OUTER" to "<\${INNER}>", "INNER" to "i"))
        assertEquals("<i>", result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unknown macro fails loudly`() {
        RuleCompiler.expandMacros("\${MISSING}", emptyMap())
    }

    @Test
    fun `quantifier braces are not mistaken for macros`() {
        assertEquals("\\d{1,2}", RuleCompiler.expandMacros("\\d{1,2}", emptyMap()))
    }

    @Test
    fun `compiled rule finds named groups case-insensitively`() {
        val rule = RuleCompiler.compileRule(
            RuleDef("t", "received (?<amount>\\d+) from (?<name>\\w+)"),
            emptyMap(),
        )
        val matcher = rule.find("RECEIVED 500 FROM Ramesh")
        assertNotNull(matcher)
        assertEquals("500", rule.group(matcher!!, "amount"))
        assertEquals("Ramesh", rule.group(matcher, "name"))
        assertNull(rule.group(matcher, "vpa"))
    }

    @Test
    fun `shipped rules file compiles`() {
        val rules = RuleLoader.load(TestRules.readRulesJson())
        assertTrue(rules.version >= 1)
        assertTrue(rules.common.isNotEmpty())
        assertTrue(rules.reject.isNotEmpty())
    }
}
