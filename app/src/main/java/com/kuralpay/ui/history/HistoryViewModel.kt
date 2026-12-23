package com.kuralpay.ui.history

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import com.kuralpay.R
import com.kuralpay.core.announcer.Announcer
import com.kuralpay.core.time.DayBoundaries
import com.kuralpay.core.time.TimeSource
import com.kuralpay.data.export.PaymentCsvExporter
import com.kuralpay.data.repo.PaymentRepository
import com.kuralpay.domain.HistoryFilter
import com.kuralpay.domain.Payment
import com.kuralpay.domain.SearchField
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.TodaySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A row in the History list: a day header or a payment. */
sealed interface HistoryItem {
    data class Header(val dayStart: Long) : HistoryItem
    data class Row(val payment: Payment) : HistoryItem
}

data class HistoryMessage(@StringRes val resId: Int, val arg: Any? = null)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: PaymentRepository,
    private val exporter: PaymentCsvExporter,
    private val announcer: Announcer,
    private val time: TimeSource,
) : ViewModel() {

    private val _search = MutableStateFlow("")
    val search: StateFlow<String> = _search.asStateFlow()

    private val _field = MutableStateFlow(SearchField.ALL)
    val field: StateFlow<SearchField> = _field.asStateFlow()

    private val _apps = MutableStateFlow<Set<SourceApp>>(emptySet())
    val apps: StateFlow<Set<SourceApp>> = _apps.asStateFlow()

    private val _range = MutableStateFlow<DateRange?>(null)
    val range: StateFlow<DateRange?> = _range.asStateFlow()

    private val _selected = MutableStateFlow<Payment?>(null)
    val selected: StateFlow<Payment?> = _selected.asStateFlow()

    /** Debounced so the query isn't re-run on every keystroke. */
    val filter: StateFlow<HistoryFilter> = combine(
        _search.debounce(SEARCH_DEBOUNCE_MS),
        _field,
        _apps,
        _range,
    ) { s, f, a, r ->
        HistoryFilter(search = s, field = f, apps = a, from = r?.from, to = r?.to)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HistoryFilter())

    /** Count and total of the filtered payments (shown above the list while filtering). */
    val summary: StateFlow<TodaySummary?> = filter
        .flatMapLatest { repository.observeHistorySummary(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val items: Flow<PagingData<HistoryItem>> = filter
        .flatMapLatest { repository.pagedHistory(it) }
        .map { paging ->
            paging
                .map { HistoryItem.Row(it) }
                .insertSeparators<HistoryItem.Row, HistoryItem> { before, after ->
                    val afterDay = after?.payment?.timestamp?.let(DayBoundaries::startOfDay)
                        ?: return@insertSeparators null
                    val beforeDay = before?.payment?.timestamp?.let(DayBoundaries::startOfDay)
                    if (beforeDay != afterDay) HistoryItem.Header(afterDay) else null
                }
        }
        .cachedIn(viewModelScope)

    private val _messages = Channel<HistoryMessage>(Channel.BUFFERED)
    val messages: Flow<HistoryMessage> = _messages.receiveAsFlow()

    fun onSearchChange(text: String) {
        _search.value = text
    }

    fun setField(value: SearchField) {
        _field.value = value
    }

    /** Selects a quick date chip; tapping the selected chip again clears the date filter. */
    fun togglePreset(preset: DatePreset) {
        _range.value = if (_range.value?.preset == preset) null else DatePresets.range(preset, time.now())
    }

    fun toggleApp(app: SourceApp) {
        _apps.value = _apps.value.let { if (app in it) it - app else it + app }
    }

    /** @param startUtc/endUtc date-picker values (UTC midnight of the chosen dates). */
    fun setDateRange(startUtc: Long, endUtc: Long) {
        val from = DayBoundaries.localStartOfUtcDate(startUtc)
        val to = DayBoundaries.startOfNextDay(DayBoundaries.localStartOfUtcDate(endUtc)) - 1
        _range.value = DateRange(from, to, DatePreset.CUSTOM)
    }

    fun clearDateRange() {
        _range.value = null
    }

    fun select(payment: Payment?) {
        _selected.value = payment
    }

    fun replay(payment: Payment) = announcer.replay(payment)

    fun export(uri: Uri) {
        viewModelScope.launch {
            val message = try {
                HistoryMessage(R.string.history_export_done, exporter.export(uri, filter.value))
            } catch (e: Exception) {
                HistoryMessage(R.string.history_export_failed)
            }
            _messages.send(message)
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
