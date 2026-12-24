package com.kuralpay.core.billing

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.kuralpay.core.di.ApplicationScope
import com.kuralpay.core.time.TimeSource
import com.kuralpay.data.prefs.EntitlementStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** The yearly plan as Play sells it to this user (price in their currency). */
data class YearlyOffer(
    val formattedPrice: String,
    internal val details: ProductDetails,
    internal val offerToken: String,
)

enum class PurchaseEvent { PURCHASED, PENDING, FAILED }

/**
 * Google Play Billing: loads the yearly offer, starts the purchase, and keeps
 * [EntitlementStore] in sync with what Play says the user owns.
 *
 * There is no server: purchases are checked and acknowledged on the phone. Play refunds any
 * purchase that isn't acknowledged within 3 days, so [refresh] acknowledges on every run.
 */
@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: EntitlementStore,
    private val time: TimeSource,
    @ApplicationScope private val scope: CoroutineScope,
) : PurchasesUpdatedListener {

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    private val connectLock = Mutex()
    private val refreshLock = Mutex()

    private val _offer = MutableStateFlow<YearlyOffer?>(null)

    /** Null until loaded, or if Play isn't available (no Play Store, not signed in, offline). */
    val offer: StateFlow<YearlyOffer?> = _offer.asStateFlow()

    private val _events = MutableSharedFlow<PurchaseEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PurchaseEvent> = _events.asSharedFlow()

    /** Asks Play what the user owns and loads the price. Safe to call often (app start, screen resume). */
    suspend fun refresh() {
        if (!AccessRepository.paywallEnabled) return
        refreshLock.withLock {
            if (!connect()) return
            if (_offer.value == null) _offer.value = loadOffer()
            syncPurchases()
        }
    }

    /** [refresh] without waiting (app start). */
    fun refreshInBackground() {
        if (AccessRepository.paywallEnabled) scope.launch { refresh() }
    }

    /** Opens Play's purchase sheet for the yearly plan. @return false if the offer isn't loaded. */
    fun launchPurchase(activity: Activity): Boolean {
        val offer = _offer.value ?: return false
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(offer.details)
                        .setOfferToken(offer.offerToken)
                        .build(),
                ),
            )
            .build()
        return client.launchBillingFlow(activity, params).responseCode == BillingResponseCode.OK
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingResponseCode.OK -> {
                val ours = purchases.orEmpty().filter { it.isOurs() }
                val event = when {
                    ours.any { it.purchaseState == Purchase.PurchaseState.PURCHASED } -> PurchaseEvent.PURCHASED
                    ours.any { it.purchaseState == Purchase.PurchaseState.PENDING } -> PurchaseEvent.PENDING
                    else -> null
                }
                event?.let { _events.tryEmit(it) }
            }
            BillingResponseCode.USER_CANCELED -> Unit
            BillingResponseCode.ITEM_ALREADY_OWNED -> _events.tryEmit(PurchaseEvent.PURCHASED)
            else -> {
                Log.w(TAG, "Purchase failed: ${result.responseCode}")
                _events.tryEmit(PurchaseEvent.FAILED)
            }
        }
        // Re-read everything from Play: acknowledges the new purchase and updates the cache.
        scope.launch { refresh() }
    }

    private suspend fun connect(): Boolean = connectLock.withLock {
        if (client.isReady) return true
        suspendCancellableCoroutine<Boolean> { cont ->
            try {
                client.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (cont.isActive) cont.resume(result.responseCode == BillingResponseCode.OK)
                    }

                    override fun onBillingServiceDisconnected() {
                        // Reconnected on the next refresh().
                        if (cont.isActive) cont.resume(false)
                    }
                })
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Billing connection failed", e)
                if (cont.isActive) cont.resume(false)
            }
        }
    }

    private suspend fun loadOffer(): YearlyOffer? {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(ProProducts.SUBSCRIPTION)
                        .setProductType(ProductType.SUBS)
                        .build(),
                ),
            )
            .build()
        // Explicit type: without it Kotlin infers Nothing? from the callback and the rest fails.
        val details = suspendCancellableCoroutine<ProductDetails?> { cont ->
            client.queryProductDetailsAsync(params) { result, queryResult ->
                val list = if (result.responseCode == BillingResponseCode.OK) queryResult.productDetailsList else emptyList()
                if (cont.isActive) cont.resume(list.firstOrNull())
            }
        } ?: return null
        val offers = details.subscriptionOfferDetails.orEmpty().filter { it.basePlanId == ProProducts.YEARLY_BASE_PLAN }
        // Prefer the plain base plan; Play Console offers (if any are added later) come second.
        val offer = offers.firstOrNull { it.offerId == null } ?: offers.firstOrNull() ?: return null
        val price = offer.pricingPhases.pricingPhaseList.lastOrNull()?.formattedPrice ?: return null
        return YearlyOffer(price, details, offer.offerToken)
    }

    private suspend fun syncPurchases() {
        // Null = Play didn't answer: keep the cached state (offline grace in AccessPolicy).
        val subs = queryPurchases(ProductType.SUBS) ?: return
        val inApp = queryPurchases(ProductType.INAPP) ?: return
        val ours = (subs + inApp).filter { it.isOurs() }
        val owned = ours.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        owned.filterNot { it.isAcknowledged }.forEach { acknowledge(it) }
        store.save(
            Entitlement(
                pro = owned.isNotEmpty(),
                lifetime = owned.any { ProProducts.LIFETIME in it.products },
                pending = ours.any { it.purchaseState == Purchase.PurchaseState.PENDING },
                verifiedAt = time.now(),
            ),
        )
    }

    private suspend fun queryPurchases(type: String): List<Purchase>? = suspendCancellableCoroutine<List<Purchase>?> { cont ->
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { result, list ->
            if (cont.isActive) cont.resume(if (result.responseCode == BillingResponseCode.OK) list else null)
        }
    }

    private suspend fun acknowledge(purchase: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        suspendCancellableCoroutine<Unit> { cont ->
            client.acknowledgePurchase(params) { result ->
                if (result.responseCode != BillingResponseCode.OK) Log.w(TAG, "Acknowledge failed: ${result.responseCode}")
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    private fun Purchase.isOurs() = products.any { it in ProProducts.all }

    companion object {
        private const val TAG = "KuralBilling"

        /** Play's own "redeem a code" screen; the user types the code there. */
        fun openRedeemCode(context: Context) = openPlay(context, "https://play.google.com/redeem")

        /** Play's subscription page for Kural Pay, where the user can cancel or change payment method. */
        fun openManageSubscription(context: Context) = openPlay(
            context,
            "https://play.google.com/store/account/subscriptions?sku=${ProProducts.SUBSCRIPTION}&package=${context.packageName}",
        )

        private fun openPlay(context: Context, url: String) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No app to open $url", e)
            }
        }
    }
}
