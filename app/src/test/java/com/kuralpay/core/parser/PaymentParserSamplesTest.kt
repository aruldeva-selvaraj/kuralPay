package com.kuralpay.core.parser

import com.kuralpay.domain.SourceApp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.math.BigDecimal

@Serializable
data class SampleCase(
    val app: String,
    val text: String,
    val expect: String,
    val category: String? = null,
    val amount: String? = null,
    val name: String? = null,
    val vpa: String? = null,
    val utr: String? = null,
)

@Serializable
data class SampleFile(val cases: List<SampleCase>)

object Samples {
    private val json = Json { ignoreUnknownKeys = true }

    val all: List<SampleCase> by lazy {
        val stream = Samples::class.java.classLoader!!.getResourceAsStream("samples/notification_samples.json")
            ?: error("samples/notification_samples.json missing from test resources")
        json.decodeFromString(SampleFile.serializer(), stream.bufferedReader(Charsets.UTF_8).use { it.readText() }).cases
    }
}

/** Runs every sample in samples/notification_samples.json through the shipped rules. */
@RunWith(Parameterized::class)
class PaymentParserSamplesTest(
    @Suppress("unused") private val label: String,
    private val case: SampleCase,
) {

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = Samples.all.map { case ->
            val app = SourceApp.fromPackage(case.app).let { if (it == SourceApp.OTHER) "Bank app" else it.displayName }
            arrayOf("[${case.expect}] $app: ${case.text.replace("\n", " / ")}", case)
        }
    }

    @Test
    fun parsesAsExpected() {
        val result = TestRules.parser.parse(case.app, case.text, case.category)
        when (case.expect) {
            "credit" -> {
                if (result !is ParseResult.Credit) fail("Expected a credit but got $result")
                val payment = (result as ParseResult.Credit).payment
                val expectedAmount = BigDecimal(requireNotNull(case.amount) { "credit sample needs amount" })
                assertEquals("amount (rule ${payment.ruleId})", 0, expectedAmount.compareTo(payment.amount))
                assertEquals("name (rule ${payment.ruleId})", case.name, payment.senderName)
                assertEquals("vpa (rule ${payment.ruleId})", case.vpa, payment.senderVpa)
                assertEquals("utr (rule ${payment.ruleId})", case.utr, payment.utr)
            }
            "ignore" -> assertTrue("Expected no credit but got $result", result !is ParseResult.Credit)
            else -> fail("Unknown expect '${case.expect}'")
        }
    }
}

/** Guards against the sample file silently losing coverage. */
class SampleCoverageTest {

    @Test
    fun `every default app has positive and negative samples`() {
        SourceApp.defaultAllowlist.forEach { pkg ->
            val forApp = Samples.all.filter { it.app == pkg }
            val positives = forApp.count { it.expect == "credit" }
            val negatives = forApp.count { it.expect == "ignore" }
            assertTrue("$pkg needs >= 3 credit samples (has $positives)", positives >= 3)
            assertTrue("$pkg needs >= 3 ignore samples (has $negatives)", negatives >= 3)
        }
    }
}
