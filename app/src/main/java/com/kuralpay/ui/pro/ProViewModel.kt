package com.kuralpay.ui.pro

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuralpay.core.billing.AccessRepository
import com.kuralpay.core.billing.AccessState
import com.kuralpay.core.billing.BillingManager
import com.kuralpay.core.billing.PurchaseEvent
import com.kuralpay.core.billing.YearlyOffer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProViewModel @Inject constructor(
    private val billing: BillingManager,
    accessRepository: AccessRepository,
) : ViewModel() {

    /** Null until loaded. */
    val access: StateFlow<AccessState?> = accessRepository.access
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val offer: StateFlow<YearlyOffer?> = billing.offer

    val events: SharedFlow<PurchaseEvent> = billing.events

    /** On resume: picks up a code redeemed in the Play Store, or a payment finished elsewhere. */
    fun refresh() {
        viewModelScope.launch { billing.refresh() }
    }

    fun subscribe(activity: Activity): Boolean = billing.launchPurchase(activity)
}
