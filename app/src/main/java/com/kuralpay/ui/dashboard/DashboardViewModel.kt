package com.kuralpay.ui.dashboard

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuralpay.R
import com.kuralpay.core.announcer.Announcer
import com.kuralpay.core.announcer.VoiceStatus
import com.kuralpay.core.billing.AccessRepository
import com.kuralpay.core.billing.AccessState
import com.kuralpay.core.billing.BillingManager
import com.kuralpay.core.listener.ListenerHealth
import com.kuralpay.core.listener.ListenerHealthMonitor
import com.kuralpay.core.oem.SystemChecks
import com.kuralpay.core.time.DayBoundaries
import com.kuralpay.core.time.TimeSource
import com.kuralpay.data.repo.PaymentRepository
import com.kuralpay.domain.DayTotal
import com.kuralpay.domain.Payment
import com.kuralpay.domain.TodaySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    /** Null until the first value loads, so the card doesn't flash the wrong status. */
    val health: ListenerHealth? = null,
    val voiceStatus: VoiceStatus = VoiceStatus.Unknown,
    /** False when Android battery optimization may kill the listener. */
    val batteryUnrestricted: Boolean = true,
    val summary: TodaySummary = TodaySummary(),
    val todayPayments: List<Payment> = emptyList(),
    /** Last 7 local days, oldest first, zero-filled. */
    val week: List<DayTotal> = emptyList(),
    /** Trial / Pro state; null until loaded. */
    val access: AccessState? = null,
)

/** A snackbar message; [needsPro] adds a "Subscribe" action that opens the Pro screen. */
data class DashboardMessage(@StringRes val resId: Int, val needsPro: Boolean = false)

private data class TodayData(val summary: TodaySummary, val payments: List<Payment>, val week: List<DayTotal>)

/** Live listener + voice status, today's totals and payments; rolls over at local midnight. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val healthMonitor: ListenerHealthMonitor,
    private val announcer: Announcer,
    private val systemChecks: SystemChecks,
    private val billing: BillingManager,
    private val accessRepository: AccessRepository,
    private val paymentRepository: PaymentRepository,
    time: TimeSource,
) : ViewModel() {

    private val _messages = Channel<DashboardMessage>(Channel.BUFFERED)

    /** One-off messages for a snackbar. */
    val messages: Flow<DashboardMessage> = _messages.receiveAsFlow()

    private val today = DayBoundaries.todayStarts(time).flatMapLatest { start ->
        combine(
            paymentRepository.observeSummarySince(start),
            paymentRepository.observePaymentsSince(start, RECENT_LIMIT),
            paymentRepository.observeDailyTotals(DayBoundaries.lastDays(start, CHART_DAYS)),
        ) { summary, payments, week -> TodayData(summary, payments, week) }
    }

    val uiState: StateFlow<DashboardUiState> =
        combine(
            healthMonitor.health,
            announcer.voiceStatus,
            systemChecks.batteryUnrestricted,
            today,
            accessRepository.access,
        ) { health, voice, battery, data, access ->
            DashboardUiState(
                health = health,
                voiceStatus = voice,
                batteryUnrestricted = battery,
                summary = data.summary,
                todayPayments = data.payments,
                week = data.week,
                access = access,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    /** Call on resume: notification access and installed voices can only be polled. */
    fun refresh() {
        healthMonitor.refresh()
        systemChecks.refresh()
        viewModelScope.launch { announcer.checkVoice() }
        viewModelScope.launch { billing.refresh() }
    }

    fun reconnect() = healthMonitor.reconnect()

    fun testAnnouncement() = announcer.test()

    /**
     * Speaks the most recent payment again: who paid and how much, whichever day it was.
     * A Pro feature: after the free trial it offers the subscription instead.
     */
    fun announceLastPayment() {
        viewModelScope.launch {
            if (!accessRepository.current().canAnnounce) {
                _messages.send(DashboardMessage(R.string.dashboard_last_payment_pro, needsPro = true))
                return@launch
            }
            val last = paymentRepository.latestPayment()
            if (last == null) {
                _messages.send(DashboardMessage(R.string.dashboard_no_payments_yet))
            } else {
                announcer.replay(last)
            }
        }
    }

    private companion object {
        const val RECENT_LIMIT = 50
        const val CHART_DAYS = 7
    }
}
