package com.kuralpay.ui.debug

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuralpay.R
import com.kuralpay.core.debug.TestNotificationPoster
import com.kuralpay.core.listener.ListenerHealth
import com.kuralpay.core.listener.ListenerHealthMonitor
import com.kuralpay.core.listener.NotificationTextExtractor
import com.kuralpay.core.parser.ParseResult
import com.kuralpay.core.parser.PaymentParser
import com.kuralpay.core.sms.SmsProcessor
import com.kuralpay.data.db.RawSampleDao
import com.kuralpay.data.db.RawSampleEntity
import com.kuralpay.data.export.RawSampleExporter
import com.kuralpay.data.prefs.SettingsRepository
import com.kuralpay.domain.SourceApp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A recorded sample plus what the current rules make of it. */
data class SampleUi(val sample: RawSampleEntity, val result: ParseResult)

data class DebugUiState(
    val health: ListenerHealth? = null,
    val recording: Boolean = false,
    val sampleCount: Int = 0,
    val samples: List<SampleUi> = emptyList(),
)

/** Parser tester input. Kept separate from results so typing stays synchronous. */
data class ParserTesterInput(
    val text: String = "",
    val packageName: String = SourceApp.GPAY.packageName.orEmpty(),
)

/** One-off message for the snackbar. [arg] fills a %1$ placeholder when present. */
data class DebugMessage(@StringRes val resId: Int, val arg: Any? = null)

@HiltViewModel
class DebugViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val rawSampleDao: RawSampleDao,
    private val exporter: RawSampleExporter,
    private val healthMonitor: ListenerHealthMonitor,
    private val testPoster: TestNotificationPoster,
    private val parser: PaymentParser,
    private val smsProcessor: SmsProcessor,
) : ViewModel() {

    val uiState: StateFlow<DebugUiState> = combine(
        healthMonitor.health,
        settingsRepository.settings.map { it.logOnlyMode },
        rawSampleDao.observeCount(),
        rawSampleDao.observeRecent(VISIBLE_SAMPLES),
    ) { health, recording, count, samples ->
        DebugUiState(
            health = health,
            recording = recording,
            sampleCount = count,
            samples = samples.map { SampleUi(it, parser.parse(it.packageName, it.text, it.category)) },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DebugUiState())

    private val _testerInput = MutableStateFlow(ParserTesterInput())
    val testerInput: StateFlow<ParserTesterInput> = _testerInput.asStateFlow()

    /** Null while the input is blank. */
    val testerResult: StateFlow<ParseResult?> = _testerInput
        .map { input ->
            val text = NotificationTextExtractor.normalize(input.text)
            if (text.isBlank()) null else parser.parse(input.packageName, text)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<DebugMessage>(Channel.BUFFERED)
    val messages: Flow<DebugMessage> = _messages.receiveAsFlow()

    fun refresh() = healthMonitor.refresh()

    fun reconnect() = healthMonitor.reconnect()

    fun setRecording(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLogOnlyMode(enabled) }
    }

    fun onTesterTextChange(text: String) {
        _testerInput.value = _testerInput.value.copy(text = text)
    }

    fun onTesterPackageChange(packageName: String) {
        _testerInput.value = _testerInput.value.copy(packageName = packageName)
    }

    fun clearSamples() {
        viewModelScope.launch {
            rawSampleDao.clear()
            _messages.send(DebugMessage(R.string.debug_cleared))
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            val message = try {
                DebugMessage(R.string.debug_export_done, exporter.exportTo(uri))
            } catch (e: Exception) {
                DebugMessage(R.string.debug_export_failed, e.message ?: e::class.simpleName)
            }
            _messages.send(message)
        }
    }

    /** Runs a sample bank SMS through the full SMS pipeline (works even if SMS backup is off). */
    fun simulateSms() {
        viewModelScope.launch {
            val index = smsCounter++ % SAMPLE_SMS.size
            val (sender, body) = SAMPLE_SMS[index]
            val result = smsProcessor.process(sender, body, System.currentTimeMillis(), force = true)
            _messages.send(DebugMessage(R.string.debug_sms_result, "$sender → $result"))
        }
    }

    fun sendTestNotification() {
        viewModelScope.launch {
            val sent = testPoster.post()
            _messages.send(DebugMessage(if (sent) R.string.debug_test_sent else R.string.debug_notifications_blocked))
        }
    }

    private var smsCounter = 0

    private companion object {
        const val VISIBLE_SAMPLES = 200

        /** Third is a personal number: must be ignored (anti-spoofing check). */
        val SAMPLE_SMS = listOf(
            "AX-HDFCBK" to "Money Received - INR 120.00 in your A/c XX1234 on 23-12-26 from VPA ramesh@okaxis (UPI Ref No 512345678901)",
            "JM-ICICIT" to "Dear Customer, Acct XX123 is credited with Rs 340.00 on 23-Dec-26 from MEENA S. UPI:512345678902-ICICI Bank.",
            "+919876543210" to "Rs.5000.00 credited to your A/c XX1234 by VPA fraud@ybl",
        )
    }
}
