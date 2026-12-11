package com.chandra.clipflow.data

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chandra.clipflow.core.Monetization
import com.chandra.clipflow.core.Plan
import com.chandra.clipflow.core.enumOr
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.entStore by preferencesDataStore("entitlements")

/** A purchasable item shown on the paywall. Prices here are PLACEHOLDERS until Play Billing supplies real ones. */
data class Product(val id: String, val title: String, val price: String, val period: String, val badge: String? = null, val note: String? = null)

sealed interface BillingResult {
    data object Success : BillingResult
    data object Cancelled : BillingResult
    data class Error(val message: String) : BillingResult
}

/**
 * Seam between the app and a payment provider. Implement this with Google Play Billing
 * (`PlayBilling`) and swap it in [com.chandra.clipflow.AppContainer]; nothing else changes.
 */
interface BillingGateway {
    val products: List<Product>
    suspend fun purchase(productId: String): BillingResult
    /** Re-checks the store for existing purchases. Returns the plan the store says the user owns. */
    suspend fun restore(): Plan
}

/**
 * Development stand-in: grants Premium instantly in DEBUGGABLE builds so the whole premium UX can be
 * tested; in release builds it refuses, so a shipped app can never hand out Premium by accident.
 */
class DebugBilling(private val context: Context) : BillingGateway {
    override val products = listOf(
        Product("monthly", "Monthly", "₹11", "per month"),
        Product("yearly", "Yearly", "₹110", "per year", badge = "BEST VALUE", note = "Just ₹9/month"),
        Product("lifetime", "Lifetime", "₹500", "one time"),
    )
    private val debuggable get() = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    override suspend fun purchase(productId: String): BillingResult =
        if (debuggable) BillingResult.Success else BillingResult.Error("Billing isn't configured in this build.")

    override suspend fun restore(): Plan = Plan.FREE
}

/**
 * Owns the user's current [Plan]. The plan is cached in DataStore for instant, offline startup,
 * but a production build MUST re-verify against Play Billing on launch (a local flag alone is not proof of purchase).
 */
class EntitlementRepository(private val context: Context, private val billing: BillingGateway) {
    private val planKey = stringPreferencesKey("plan")

    val plan: Flow<Plan> = context.entStore.data.map { if (!Monetization.ENABLED) Plan.PREMIUM else enumOr(it[planKey], Plan.FREE) }
    suspend fun current(): Plan = plan.first()

    val products get() = billing.products
    val isDebugBuild get() = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    suspend fun purchase(productId: String): BillingResult =
        billing.purchase(productId).also { if (it is BillingResult.Success) set(Plan.PREMIUM) }

    /** @return true if Premium was restored. */
    suspend fun restore(): Boolean = (billing.restore() == Plan.PREMIUM).also { if (it) set(Plan.PREMIUM) }

    /** Debug builds only: flip plans to test gating. */
    suspend fun debugSetPlan(p: Plan) { if (isDebugBuild) set(p) }

    private suspend fun set(p: Plan) { context.entStore.edit { it[planKey] = p.name } }
}
