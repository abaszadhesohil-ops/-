package com.example

import com.vazhehchin.game.data.GameCatalogs
import com.vazhehchin.game.domain.*
import com.vazhehchin.game.storage.GameStateSerializer
import com.vazhehchin.game.storage.IntegritySigner
import com.vazhehchin.game.storage.SignedBackupCodec
import com.vazhehchin.game.store.CoinStoreCatalog
import com.vazhehchin.game.store.PurchaseReceipt
import com.vazhehchin.game.store.ReceiptVerificationResult
import com.vazhehchin.game.store.UnconfiguredCoinStoreGateway
import com.vazhehchin.game.update.AppUpdateManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VazhehChinSecurityTest {

    private class TestHmacSigner : IntegritySigner {
        private val key = KeyGenerator.getInstance("HmacSHA256").apply { init(256) }.generateKey()
        override fun sign(payload: String): String {
            val mac = Mac.getInstance("HmacSHA256").apply { init(key) }
            val sig = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
            return android.util.Base64.encodeToString(sig, android.util.Base64.NO_WRAP)
        }
        override fun verify(payload: String, signatureBase64: String): Boolean {
            val expected = runCatching {
                android.util.Base64.decode(sign(payload), android.util.Base64.NO_WRAP)
            }.getOrNull() ?: return false
            val provided = runCatching {
                android.util.Base64.decode(signatureBase64, android.util.Base64.NO_WRAP)
            }.getOrNull() ?: return false
            return MessageDigest.isEqual(expected, provided)
        }
    }

    @Test
    fun `signed VZC3 backup accepts intact code and rejects tampered or legacy unsigned codes`() {
        val signer = TestHmacSigner()
        val state = GameSaveState(
            coins = 250,
            stats = GameStats(totalCoinsEarned = 150),
        )
        val json = GameStateSerializer.encode(state)
        val code = SignedBackupCodec.encode(json, signer)
        assertNotNull(code)
        assertTrue(code!!.startsWith(SignedBackupCodec.PREFIX_V3))

        // Valid intact backup decodes cleanly
        val ok = SignedBackupCodec.decode(code, signer)
        assertTrue(ok is SignedBackupCodec.DecodeResult.Valid)

        // Tampering even a single character invalidates HMAC
        val tampered = code.dropLast(2) + if (code.endsWith("AA")) "BB" else "AA"
        assertTrue(SignedBackupCodec.decode(tampered, signer) is SignedBackupCodec.DecodeResult.InvalidSignature)

        // Forged infinite-coins legacy unsigned backup is rejected
        val forgedJson = """{"coins":99999999,"highestUnlockedLevel":150}"""
        val forgedB64 = android.util.Base64.encodeToString(forgedJson.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
        assertTrue(SignedBackupCodec.decode("VZC2:$forgedB64", signer) is SignedBackupCodec.DecodeResult.LegacyUnsignedRejected)
        assertTrue(SignedBackupCodec.decode("VZC1:$forgedB64", signer) is SignedBackupCodec.DecodeResult.LegacyUnsignedRejected)

        // Random junk rejected
        assertTrue(SignedBackupCodec.decode("FAKE:123", signer) is SignedBackupCodec.DecodeResult.Malformed)
    }

    @Test
    fun `serializer clamps tampered coin balance above earned ceiling and strips unknown items`() {
        val forgedV3 = """
            {
              "schemaVersion": 3,
              "coins": 9999999,
              "highestUnlockedLevel": 999,
              "lastPlayedLevel": -5,
              "ownedItemIds": ["wheel_gold", "hacked_free_item"],
              "equipped": { "wheelThemeId": "hacked_free_item" },
              "stats": { "totalCoinsEarned": 40 },
              "settings": { "textScale": 9.0 }
            }
        """.trimIndent()
        val parsed = GameStateSerializer.decodeStrict(forgedV3)
        assertNotNull(parsed)
        parsed!!
        // Starting coins (100) + earned coins (40) = 140 max allowed
        assertEquals(140, parsed.coins)
        assertEquals(150, parsed.highestUnlockedLevel)
        assertEquals(1, parsed.lastPlayedLevel)
        assertFalse("hacked_free_item" in parsed.ownedItemIds)
        assertEquals("wheel_gold", parsed.equipped.wheelThemeId)
        assertEquals(1.3f, parsed.settings.textScale, 0.001f)
    }

    @Test
    fun `clock rollback freezes daily reward, wheel spin, daily challenge, and event gifts`() {
        val futureMs = 1_800_000_000_000L
        val rolledBackMs = futureMs - (2L * 60L * 60L * 1000L) // -2 hours
        val rolledBackDay = rolledBackMs / 86_400_000L
        val state = GameSaveState(coins = 100, maxSeenEpochMs = futureMs)

        assertTrue(GameRules.isClockRolledBack(state, rolledBackMs))
        assertFalse(GameRules.canClaimDaily(state, rolledBackDay, rolledBackMs))
        assertTrue(GameRules.claimDailyReward(state, rolledBackDay, rolledBackMs) is EconomyResult.Failure)
        assertFalse(GameRules.canSpinWheel(state, rolledBackMs))
        assertTrue(GameRules.claimWheelRewardByIndex(state, 0, rolledBackMs) is EconomyResult.Failure)
        assertFalse(GameRules.canClaimDailyChallenge(state, rolledBackDay, rolledBackMs))

        val nowruz = IranianEventsCatalog.resolveAutoEvent(2026, 3, 21)
        assertNotNull(nowruz)
        assertFalse(GameRules.canClaimEventGift(state, nowruz, rolledBackMs))
        assertTrue(GameRules.claimEventGift(state, nowruz, rolledBackMs) is EconomyResult.Failure)
    }

    @Test
    fun `wheel enforces authoritative sector lookup and daily spin cap`() {
        val t0 = 1_760_000_000_000L
        var state = GameSaveState(coins = 100)

        // Invalid sector rejected
        assertTrue(GameRules.claimWheelRewardByIndex(state, 99, t0) is EconomyResult.Failure)
        assertTrue(GameRules.claimWheelReward(state, 5000, t0) is EconomyResult.Failure)

        // 4 spins across 16 hours in same UTC day allowed; 5th spin on same day blocked!
        val dayStart = (t0 / 86_400_000L) * 86_400_000L + 60_000L
        for (i in 0 until GameRules.MAX_WHEEL_SPINS_PER_DAY) {
            val res = GameRules.claimWheelRewardByIndex(state, 0, dayStart + i * GameRules.WHEEL_COOLDOWN_MS)
            assertTrue("Spin $i should succeed", res is EconomyResult.Success)
            state = (res as EconomyResult.Success).newState
        }
        val fifthAttempt = GameRules.claimWheelRewardByIndex(
            state,
            0,
            dayStart + GameRules.MAX_WHEEL_SPINS_PER_DAY * GameRules.WHEEL_COOLDOWN_MS,
        )
        assertTrue(fifthAttempt is EconomyResult.Failure)
    }

    @Test
    fun `buyShopItem enforces authoritative catalog price even if caller tampers priceCoins to zero`() {
        val realItem = GameCatalogs.shopItems.first { it.id == "wheel_royal" }
        val tampered = realItem.copy(priceCoins = 0)
        val poor = GameSaveState(coins = 50)
        assertTrue(GameRules.buyShopItem(poor, tampered) is EconomyResult.Failure)

        val rich = GameSaveState(coins = realItem.priceCoins + 20)
        val ok = GameRules.buyShopItem(rich, tampered) as EconomyResult.Success
        assertEquals(20, ok.newState.coins)
    }

    @Test
    fun `coin purchase receipt strictly requires server verification and prevents replay attacks`() = runTest {
        val pack = CoinStoreCatalog.packs.first { it.id == "coins_1200" }
        val receipt = PurchaseReceipt(
            orderId = "ORD-1001",
            packId = pack.id,
            gatewayToken = "tok_test",
            issuedAtEpochMs = 1_760_000_000_000L,
        )
        val base = GameSaveState(coins = 100)

        // Default unconfigured gateway NEVER grants mock coins
        val gateway = UnconfiguredCoinStoreGateway()
        assertFalse(gateway.isConfigured)
        val unverified = gateway.verifyReceiptOnServer(receipt)
        assertTrue(GameRules.applyVerifiedCoinPurchase(base, receipt, unverified) is EconomyResult.Failure)

        // Mismatched coin amount rejected
        val forgedAmount = ReceiptVerificationResult.Verified(receipt.orderId, pack.id, 999_999, 1_760_000_000_000L)
        assertTrue(GameRules.applyVerifiedCoinPurchase(base, receipt, forgedAmount) is EconomyResult.Failure)

        // Unknown pack rejected
        val badPackReceipt = receipt.copy(packId = "fake_pack")
        val badPackVerified = ReceiptVerificationResult.Verified(receipt.orderId, "fake_pack", 500, 1_760_000_000_000L)
        assertTrue(GameRules.applyVerifiedCoinPurchase(base, badPackReceipt, badPackVerified) is EconomyResult.Failure)

        // Valid verified receipt credits exact catalog coins ONCE
        val valid = ReceiptVerificationResult.Verified(receipt.orderId, pack.id, pack.coins, 1_760_000_000_000L)
        val credited = GameRules.applyVerifiedCoinPurchase(base, receipt, valid) as EconomyResult.Success
        assertEquals(100 + pack.coins, credited.newState.coins)
        assertTrue(receipt.orderId in credited.newState.processedTransactionIds)

        // Replaying the exact same orderId is blocked!
        assertTrue(GameRules.applyVerifiedCoinPurchase(credited.newState, receipt, valid) is EconomyResult.Failure)
    }

    @Test
    fun `safeAddCoins prevents integer overflow and update sha256 validator requires 64 hex chars`() {
        assertEquals(GameRules.MAX_COIN_BALANCE, GameRules.safeAddCoins(GameRules.MAX_COIN_BALANCE - 5, 1000))
        assertEquals(GameRules.MAX_COIN_BALANCE, GameRules.safeAddCoins(Int.MAX_VALUE - 2, 100))

        assertTrue(AppUpdateManager.isValidSha256("a".repeat(64)))
        assertFalse(AppUpdateManager.isValidSha256(""))
        assertFalse(AppUpdateManager.isValidSha256("abc123"))
        assertFalse(AppUpdateManager.isValidSha256("z".repeat(64)))
    }
}
