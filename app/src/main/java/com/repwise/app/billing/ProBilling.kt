package com.repwise.app.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ironcue Pro on Google Play: one subscription ("ironcue_pro") with two base plans, "monthly" and "yearly",
 * each with a 7-day free-trial offer. Set these up in Play Console > Monetize > Subscriptions.
 * Prices come from Play, in the buyer's currency (set lower regional prices there).
 */
class ProBilling(context: Context, private val accounts: com.repwise.app.auth.AccountStore? = null) : PurchasesUpdatedListener {

    private val prefs = context.getSharedPreferences("pro", Context.MODE_PRIVATE)
    private val io = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    /** Pro according to the Ironcue server (follows your account to other phones). Cached for offline use. */
    private val _serverPro = MutableStateFlow(prefs.getLong("serverUntil", 0) > System.currentTimeMillis())
    val serverPro: StateFlow<Boolean> = _serverPro.asStateFlow()

    /** Asks the server for this account's Pro status (on app start and after a purchase). */
    fun refreshServerPro() {
        val token = accounts?.sessionToken ?: return
        io.launch {
            val r = com.repwise.app.auth.IroncueApi.proStatus(token)
            if (r is com.repwise.app.auth.IroncueApi.Result.Ok) {
                val until = if (r.value.pro) r.value.expiresAt ?: 0 else 0
                prefs.edit().putLong("serverUntil", until).putString("serverPlan", r.value.plan).apply()
                _serverPro.value = until > System.currentTimeMillis()
                updateRenewal()
            } else if (r is com.repwise.app.auth.IroncueApi.Result.Rejected && r.code == 401) {
                prefs.edit().remove("serverUntil").apply()
                _serverPro.value = false
            }
        }
    }

    /** Signed out: Pro from the account no longer applies on this phone. */
    fun clearServerPro() {
        prefs.edit().remove("serverUntil").remove("serverPlan").apply()
        _serverPro.value = false
        updateRenewal()
    }

    /** Sends Play purchases to the server, which checks them with Google and links them to the account. */
    private fun sendToServer(purchases: List<Purchase>) {
        val token = accounts?.sessionToken ?: return
        if (purchases.isEmpty()) return
        io.launch {
            for (p in purchases) {
                val r = if (LIFETIME_ID in p.products) com.repwise.app.auth.IroncueApi.linkGoogleLifetime(token, p.purchaseToken, LIFETIME_ID)
                else com.repwise.app.auth.IroncueApi.linkGooglePurchase(token, p.purchaseToken)
                // Google doesn't know this purchase: made up on the phone. After two such answers it no longer unlocks Pro
                // (two, in case Google is a moment behind right after buying). A yes clears it at once.
                val key = refusedKey(p.purchaseToken)
                when {
                    r is com.repwise.app.auth.IroncueApi.Result.Ok -> prefs.edit().remove(key).apply()
                    r is com.repwise.app.auth.IroncueApi.Result.Rejected && r.code == 400 -> prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
                }
            }
            recount()
            refreshServerPro()
        }
    }

    private fun refusedKey(purchaseToken: String) =
        "refused_" + java.security.MessageDigest.getInstance("SHA-256").digest(purchaseToken.toByteArray()).take(8).joinToString("") { "%02x".format(it) }
    private fun genuine(p: Purchase) = prefs.getInt(refusedKey(p.purchaseToken), 0) < 2

    @Volatile private var subs: List<Purchase> = emptyList()
    @Volatile private var lifetimes: List<Purchase> = emptyList()
    private fun recount() { _entitled.value = subs.any(::genuine) || lifetimes.any(::genuine) }

    /** Ties a purchase to the Ironcue account (Play's obfuscated account id): SHA-256 of "ironcue:<account id>". */
    private fun accountTag(): String? = accounts?.userId?.let { id ->
        java.security.MessageDigest.getInstance("SHA-256").digest("ironcue:$id".toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private val _renewal = MutableStateFlow<com.repwise.app.engine.ProReminder.Plan?>(null)
    /** The current subscription's next renewal; null without one (or when we can't tell the date). */
    val renewal: StateFlow<com.repwise.app.engine.ProReminder.Plan?> = _renewal.asStateFlow()
    private var current: Purchase? = null

    private fun updateRenewal() {
        val p = current ?: run { _renewal.value = null; return }
        val now = System.currentTimeMillis()
        // What was bought: the server knows (from Google); otherwise what this phone bought.
        val base = prefs.getString("serverPlan", null) ?: prefs.getString("boughtPlan", null)
        val trial = prefs.getInt("boughtTrial", 0).takeIf { it > 0 }
        val yearly = base == "yearly"
        val ends = prefs.getLong("serverUntil", 0).takeIf { it > now }
            ?: base?.let { com.repwise.app.engine.ProReminder.periodEnd(p.purchaseTime, trial, yearly, now) }
        _renewal.value = ends?.let {
            com.repwise.app.engine.ProReminder.Plan(
                endsAt = it, autoRenew = p.isAutoRenewing, yearly = yearly,
                // The first weeks after buying: free days (trial or reward code) or the first month.
                free = it - p.purchaseTime <= com.repwise.app.engine.ProReminder.LONGEST_FREE * com.repwise.app.engine.ProReminder.DAY,
                price = _plans.value.firstOrNull { pl -> pl.basePlanId == base }?.price,
            )
        }
    }

    data class Plan(
        val basePlanId: String,
        /** Price per period, formatted by Play in the buyer's currency. */
        val price: String,
        val priceMicros: Long,
        val months: Int,
        val currencyCode: String,
        /** Free-trial length in days, if this buyer can still get the trial. */
        val trialDays: Int?,
        internal val details: ProductDetails,
        internal val offerToken: String,
    )

    enum class Status { LOADING, READY, UNAVAILABLE }

    /** Pro for life: a one-time purchase. null until Play returns it (or if it isn't set up in Play Console). */
    data class Lifetime(val price: String, internal val details: ProductDetails)
    private val _lifetime = MutableStateFlow<Lifetime?>(null)
    val lifetime: StateFlow<Lifetime?> = _lifetime.asStateFlow()
    private val _plans = MutableStateFlow<List<Plan>>(emptyList())
    val plans: StateFlow<List<Plan>> = _plans.asStateFlow()
    private val _entitled = MutableStateFlow(false)
    val entitled: StateFlow<Boolean> = _entitled.asStateFlow()
    private val _status = MutableStateFlow(Status.LOADING)
    val status: StateFlow<Status> = _status.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    /** One-off feedback for the Pro screen (restore result, purchase error). */
    val message: StateFlow<String?> = _message.asStateFlow()

    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        if (client.isReady) { refresh(); return }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
                else _status.value = Status.UNAVAILABLE
            }
            override fun onBillingServiceDisconnected() {}
        })
    }

    private fun refresh() {
        loadPlans()
        loadLifetime()
        checkPurchases(reportRestore = false)
    }

    private fun loadLifetime() {
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(LIFETIME_ID).setProductType(BillingClient.ProductType.INAPP).build()),
        ).build()
        client.queryProductDetailsAsync(params) { result, details ->
            val d = details.productDetailsList.firstOrNull()
            val price = d?.oneTimePurchaseOfferDetails?.formattedPrice
            _lifetime.value = if (result.responseCode == BillingClient.BillingResponseCode.OK && d != null && price != null) Lifetime(price, d) else null
        }
    }

    fun buyLifetime(activity: Activity, l: Lifetime) {
        val builder = BillingFlowParams.newBuilder().setProductDetailsParamsList(
            listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(l.details).build()),
        )
        accountTag()?.let { builder.setObfuscatedAccountId(it) }
        client.launchBillingFlow(activity, builder.build())
    }

    private fun loadPlans() {
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(PRODUCT_ID)
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build(),
            ),
        ).build()
        client.queryProductDetailsAsync(params) { result, details ->
            val product = details.productDetailsList.firstOrNull()
            if (result.responseCode != BillingClient.BillingResponseCode.OK || product == null) {
                _status.value = Status.UNAVAILABLE
                return@queryProductDetailsAsync
            }
            val offers = product.subscriptionOfferDetails.orEmpty()
            _plans.value = listOf("yearly", "monthly").mapNotNull { base ->
                val forBase = offers.filter { it.basePlanId == base }
                if (forBase.isEmpty()) return@mapNotNull null
                // Play only returns the trial offer to buyers who are eligible for it.
                val trial = forBase.firstOrNull { o -> o.offerId != null && o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }
                val plain = forBase.firstOrNull { it.offerId == null } ?: forBase.first()
                val offer = trial ?: plain
                val recurring = offer.pricingPhases.pricingPhaseList.last()
                val free = trial?.pricingPhases?.pricingPhaseList?.firstOrNull { it.priceAmountMicros == 0L }
                Plan(
                    basePlanId = base,
                    price = recurring.formattedPrice,
                    priceMicros = recurring.priceAmountMicros,
                    months = if (base == "yearly") 12 else 1,
                    currencyCode = recurring.priceCurrencyCode,
                    trialDays = free?.let { days(it.billingPeriod) },
                    details = product,
                    offerToken = offer.offerToken,
                )
            }
            _status.value = if (_plans.value.isEmpty()) Status.UNAVAILABLE else Status.READY
            updateRenewal()
        }
    }

    fun buy(activity: Activity, plan: Plan) {
        prefs.edit().putString("boughtPlan", plan.basePlanId).putInt("boughtTrial", plan.trialDays ?: 0).apply()
        val builder = BillingFlowParams.newBuilder().setProductDetailsParamsList(
            listOf(
                BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(plan.details)
                    .setOfferToken(plan.offerToken)
                    .build(),
            ),
        )
        accountTag()?.let { builder.setObfuscatedAccountId(it) }
        val params = builder.build()
        client.launchBillingFlow(activity, params)
    }

    /** "Restore purchases": asks Play again which subscriptions this account owns. */
    fun restore() = checkPurchases(reportRestore = true)

    fun clearMessage() { _message.value = null }

    private fun checkPurchases(reportRestore: Boolean) {
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) handle(purchases, lifetime = false)
            // Then the one-time lifetime purchase.
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
            ) { r2, inapp ->
                if (r2.responseCode == BillingClient.BillingResponseCode.OK) handle(inapp, lifetime = true)
                if (reportRestore) {
                    _message.value = if (result.responseCode != BillingClient.BillingResponseCode.OK) STORE_UNREACHABLE
                    else if (_entitled.value) RESTORED else NOTHING_TO_RESTORE
                }
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val list = purchases.orEmpty()
                handle(list.filter { PRODUCT_ID in it.products }, lifetime = false)
                handle(list.filter { LIFETIME_ID in it.products }, lifetime = true)
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> checkPurchases(reportRestore = false)
            else -> _message.value = PURCHASE_FAILED
        }
    }

    private fun handle(purchases: List<Purchase>, lifetime: Boolean) {
        val id = if (lifetime) LIFETIME_ID else PRODUCT_ID
        val active = purchases.filter { id in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }
        if (lifetime) lifetimes = active else subs = active
        recount()
        if (!lifetime) { current = active.maxByOrNull { it.purchaseTime }; updateRenewal() }
        sendToServer(active)
        active.filter { !it.isAcknowledged }.forEach { p ->
            // Unacknowledged purchases are refunded by Play after 3 days.
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) {}
        }
    }

    companion object {
        const val PRODUCT_ID = "ironcue_pro"
        /** Play Console → Products → In-app products: a one-time product with this id. */
        const val LIFETIME_ID = "ironcue_pro_lifetime"
        // Message keys; the screen translates them with tr().
        const val RESTORED = "Pro restored on this phone."
        const val NOTHING_TO_RESTORE = "No Ironcue Pro subscription found for this Google account."
        const val STORE_UNREACHABLE = "Couldn't reach Google Play. Check your connection and try again."
        const val PURCHASE_FAILED = "The purchase didn't go through. You weren't charged."

        /** ISO 8601 period ("P7D", "P1W") to days. */
        fun days(period: String): Int {
            val m = Regex("P(?:(\\d+)Y)?(?:(\\d+)M)?(?:(\\d+)W)?(?:(\\d+)D)?").matchEntire(period) ?: return 7
            val (y, mo, w, d) = m.destructured
            return (y.toIntOrNull() ?: 0) * 365 + (mo.toIntOrNull() ?: 0) * 30 + (w.toIntOrNull() ?: 0) * 7 + (d.toIntOrNull() ?: 0)
        }
    }
}
