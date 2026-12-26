package com.vazhehchin.game.store

/**
 * Payment-gateway-ready architecture for Vazheh Chin's future coin store.
 *
 * Security rule (CRITICAL):
 * - NEVER grant real-money coins purely on the Android client!
 * - When connecting a payment gateway (Zarinpal, Cafe Bazaar, Myket, or Google Play Billing),
 *   send the gateway token / receipt to your own HTTPS backend, verify the payment status and
 *   exact amount on the server, record the transaction ID in a server-side ledger, and return a
 *   signed `ReceiptVerificationResult`.
 * - `GameRules.applyVerifiedCoinPurchase` enforces strict idempotency so a single receipt can
 *   never be credited twice even if replayed.
 */
data class CoinPack(
    val id: String,
    val title: String,
    val coins: Int,
    val bonusLabel: String? = null,
    val displayPriceToman: String,
    val badge: String? = null,
)

object CoinStoreCatalog {
    val packs: List<CoinPack> = listOf(
        CoinPack(
            id = "coins_500",
            title = "کیسه مسافر",
            coins = 500,
            displayPriceToman = "۲۹,۰۰۰ تومان",
        ),
        CoinPack(
            id = "coins_1200",
            title = "صندوقچه نقره‌ای",
            coins = 1200,
            bonusLabel = "+۲۰۰ سکه هدیه",
            displayPriceToman = "۵۹,۰۰۰ تومان",
            badge = "محبوب",
        ),
        CoinPack(
            id = "coins_3000",
            title = "گنجینه طلایی",
            coins = 3000,
            bonusLabel = "+۶۰۰ سکه هدیه",
            displayPriceToman = "۱۲۹,۰۰۰ تومان",
        ),
        CoinPack(
            id = "coins_8000",
            title = "خزانه سلطنتی",
            coins = 8000,
            bonusLabel = "+۲۰۰۰ سکه هدیه",
            displayPriceToman = "۲۸۹,۰۰۰ تومان",
            badge = "بیشترین صرفه",
        ),
    )

    fun packById(id: String): CoinPack? = packs.firstOrNull { it.id == id }
}

data class PurchaseReceipt(
    val orderId: String,
    val packId: String,
    val gatewayToken: String,
    val issuedAtEpochMs: Long,
)

sealed class ReceiptVerificationResult {
    data class Verified(
        val orderId: String,
        val packId: String,
        val coinsGranted: Int,
        val verifiedAtEpochMs: Long,
    ) : ReceiptVerificationResult()

    data class Rejected(val reason: String) : ReceiptVerificationResult()
}

sealed class CheckoutResult {
    data class ReceiptReady(val receipt: PurchaseReceipt) : CheckoutResult()
    data object Cancelled : CheckoutResult()
    data class Unavailable(val reason: String) : CheckoutResult()
}

interface CoinStoreGateway {
    val isConfigured: Boolean
    val gatewayDisplayName: String
    suspend fun initiateCheckout(pack: CoinPack): CheckoutResult
    suspend fun verifyReceiptOnServer(receipt: PurchaseReceipt): ReceiptVerificationResult
}

/**
 * Default safe implementation shipped before a backend & payment gateway are connected.
 * Never grants mock/free coins and reports honestly that checkout is awaiting gateway setup.
 */
class UnconfiguredCoinStoreGateway : CoinStoreGateway {
    override val isConfigured: Boolean = false
    override val gatewayDisplayName: String = "در انتظار اتصال درگاه رسمی"

    override suspend fun initiateCheckout(pack: CoinPack): CheckoutResult =
        CheckoutResult.Unavailable("درگاه پرداخت رسمی هنوز فعال نشده است؛ به‌زودی با تأیید سروری در دسترس خواهد بود.")

    override suspend fun verifyReceiptOnServer(receipt: PurchaseReceipt): ReceiptVerificationResult =
        ReceiptVerificationResult.Rejected("سرور تأیید تراکنش هنوز پیکربندی نشده است.")
}
