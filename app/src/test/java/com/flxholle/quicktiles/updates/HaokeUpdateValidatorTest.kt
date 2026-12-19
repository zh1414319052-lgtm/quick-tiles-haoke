package com.flxholle.quicktiles.updates

import com.flxholle.quicktiles.updates.HaokeUpdateModels.Availability
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Config
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Device
import com.flxholle.quicktiles.updates.HaokeUpdateModels.HaokeUpdateError
import com.flxholle.quicktiles.updates.HaokeUpdateModels.ResultKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class HaokeUpdateValidatorTest {
    private val testKeyId = "test-ed25519-key"
    private val testPubB64 = "a1B8x+XnwceQvT9JvBETvLxtrrQ4+mUjTzEJ3XC/WTg="
    private val validPayloadB64 =
        "eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IkFuZHJvaWQiLCJzb2Z0d2FyZUlkIjoiODU5YzhkMjYwNTEwY2NlOCIsImFwcGxpY2F0aW9uSWQiOiJkZS5zemFsa293c2tpLmFjdGl2aXR5bGF1bmNoZXIuaGFva2UiLCJjaGFubmVsIjoic3RhYmxlIiwiaWRlbnRpdHkiOnsia2luZCI6ImFuZHJvaWQiLCJjZXJ0aWZpY2F0ZVNoYTI1NiI6IjZlMTJkMjdkNGRlNGI0ZGU4MGMxODM5MDM4ZDQ5N2M5ZjM5ZDBkN2NlMWVmNTUzYmNlYjNkNzNmMDFiNWM2NzQifSwicmV2aXNpb24iOjEsImlzc3VlZEF0IjoiMjAyNi0xMi0xOVQwNjowMDowMC4wMDBaIiwiZXhwaXJlc0F0IjoiMjAyNi0xMi0yMFQwNjowMDowMC4wMDBaIiwic3RhdHVzIjoicHVibGlzaGVkIiwicmVsZWFzZSI6eyJyZWxlYXNlSWQiOiJyZWwtMjA1MDYiLCJzb2Z0d2FyZUlkIjoiODU5YzhkMjYwNTEwY2NlOCIsInZlcnNpb25Db2RlIjoyMDUwNiwidmVyc2lvbk5hbWUiOiIyLjUuMS1oYW9rZS40IiwicHVibGlzaGVkQXQiOiIyMDI2LTEyLTE5VDA1OjAwOjAwLjAwMFoiLCJub3RlcyI6eyJ6aCI6IuS/ruWkjemXrumimOW5tuS8mOWMluS9k+mqjCIsImVuIjoiQnVnIGZpeGVzIGFuZCByZWZpbmVtZW50cyJ9LCJwYWdlVXJsIjoiaHR0cHM6Ly9oYW9rZS5vcmcvc29mdHdhcmUvODU5YzhkMjYwNTEwY2NlOC9yZWxlYXNlcy92Mi9BbmRyb2lkL3N0YWJsZS9yZWwtMjA1MDYiLCJhcnRpZmFjdCI6eyJkaXN0cmlidXRpb24iOiJkaXJlY3QiLCJzaGEyNTYiOiJhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhIiwic2l6ZUJ5dGVzIjo0MTk0MzA0LCJtaW5PUyI6IjE2IiwiYXJjaGl0ZWN0dXJlcyI6WyJhcm02NC12OGEiLCJhcm1lYWJpLXY3YSJdLCJhY3Rpb25VcmwiOiJodHRwczovL2hhb2tlLm9yZy9hcGkvY2xpZW50LXVwZGF0ZXMvdjIvcmVsZWFzZXMvODU5YzhkMjYwNTEwY2NlOC9BbmRyb2lkL3N0YWJsZS9yZWwtMjA1MDYvZG93bmxvYWQifX19"
    private val validSigB64 =
        "GcGDRBHdMzLbiCrFvd8CBsA+SEdOGnyhIK8t8IngE//E5bt+RTTUZTQUPkIbc/IHyd1GQaDq2IKg+qzu+kRDCA=="
    private val nonePayloadB64 =
        "eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IkFuZHJvaWQiLCJzb2Z0d2FyZUlkIjoiODU5YzhkMjYwNTEwY2NlOCIsImFwcGxpY2F0aW9uSWQiOiJkZS5zemFsa293c2tpLmFjdGl2aXR5bGF1bmNoZXIuaGFva2UiLCJjaGFubmVsIjoic3RhYmxlIiwiaWRlbnRpdHkiOnsia2luZCI6ImFuZHJvaWQiLCJjZXJ0aWZpY2F0ZVNoYTI1NiI6IjZlMTJkMjdkNGRlNGI0ZGU4MGMxODM5MDM4ZDQ5N2M5ZjM5ZDBkN2NlMWVmNTUzYmNlYjNkNzNmMDFiNWM2NzQifSwicmV2aXNpb24iOjAsImlzc3VlZEF0IjoiMjAyNi0xMi0xOVQwNjowMDowMC4wMDBaIiwiZXhwaXJlc0F0IjoiMjAyNi0xMi0yMFQwNjowMDowMC4wMDBaIiwic3RhdHVzIjoibm9uZSIsInJlbGVhc2UiOm51bGx9"
    private val noneSigB64 =
        "3CtgkvutUlCmtbJltuOAd9HJez2M1j1uUNihNUoU1sfykEQZGDXcuxsvucIzJRkv3la0LTkvEpTvHi+0Y61MAw=="

    private val certHex = "6e12d27d4de4b4de80c1839038d497c9f39d0d7ce1ef553bceb3d73f01b5c674"
    private val config = Config(
        softwareId = "859c8d260510cce8",
        applicationId = "de.szalkowski.activitylauncher.haoke",
        platform = "Android",
        channel = "stable",
        certificateSha256 = certHex,
        publicKeys = mapOf(testKeyId to testPubB64),
    )
    private val device = Device(versionCode = 20505L, architecture = "arm64-v8a", osVersion = "37")
    private val validNowMs = HaokeUpdateValidator.parseUtcIsoMillis("2026-12-19T08:00:00.000Z")

    private fun envelope(payloadB64: String, sigB64: String, keyId: String = testKeyId): String {
        return """{"algorithm":"Ed25519","keyId":"$keyId","payload":"$payloadB64","signature":"$sigB64"}"""
    }

    @Test
    fun ed25519_verifiesValidAndRejectsTampered() {
        val pub = HaokeUpdateValidator.decodeBase64Strict(testPubB64, 32, 32)
        val payload = HaokeUpdateValidator.decodeBase64Strict(validPayloadB64, -1, 32768)
        val sig = HaokeUpdateValidator.decodeBase64Strict(validSigB64, 64, 64)
        assertTrue(Ed25519Verifier.verify(pub, payload, sig))

        val tampered = payload.copyOf()
        tampered[0] = (tampered[0].toInt() xor 1).toByte()
        assertFalse(Ed25519Verifier.verify(pub, tampered, sig))

        val badSig = sig.copyOf()
        badSig[0] = (badSig[0].toInt() xor 1).toByte()
        assertFalse(Ed25519Verifier.verify(pub, payload, badSig))
    }

    @Test
    fun verifyEnvelope_acceptsValidPublishedRelease() {
        val res = HaokeUpdateValidator.verifyEnvelope(
            envelopeText = envelope(validPayloadB64, validSigB64),
            config = config,
            device = device,
            checkpoint = null,
            nowMs = validNowMs,
        )
        assertEquals(Availability.AVAILABLE, res.availability)
        assertEquals(1L, res.revision)
        assertNotNull(res.release)
        assertEquals("2.5.1-haoke.4", res.release!!.versionName)
        assertEquals(20506L, res.release!!.versionCode)
    }

    @Test
    fun verifyEnvelope_rejectsExpiredAndCertMismatchAndRollback() {
        val expiredNow = HaokeUpdateValidator.parseUtcIsoMillis("2026-12-21T00:00:00.000Z")
        expectError("EXPIRED_OR_FUTURE") {
            HaokeUpdateValidator.verifyEnvelope(envelope(validPayloadB64, validSigB64), config, device, null, expiredNow)
        }

        val wrongCert = config.copy(certificateSha256 = "0".repeat(64))
        expectError("IDENTITY_MISMATCH") {
            HaokeUpdateValidator.verifyEnvelope(envelope(validPayloadB64, validSigB64), wrongCert, device, null, validNowMs)
        }

        expectError("UNTRUSTED_KEY") {
            HaokeUpdateValidator.verifyEnvelope(envelope(validPayloadB64, validSigB64, keyId = "unknown"), config, device, null, validNowMs)
        }

        val validRes = HaokeUpdateValidator.verifyEnvelope(envelope(validPayloadB64, validSigB64), config, device, null, validNowMs)
        expectError("REVISION_ROLLBACK") {
            HaokeUpdateValidator.verifyEnvelope(envelope(nonePayloadB64, noneSigB64), config, device, validRes.checkpoint, validNowMs)
        }
    }

    @Test
    fun client_handles404AsChannelNotReadyAndRespectsSnoozeAndIgnore() {
        val memory = mutableMapOf<String, String>()
        val store = object : HaokeUpdateClient.Store {
            override fun load(scope: String): String? = memory[scope]

            override fun save(scope: String, json: String) {
                memory[scope] = json
            }
        }
        var now = validNowMs
        val client404 = HaokeUpdateClient(
            config = config,
            device = device,
            store = store,
            fetcher = HaokeUpdateTransport.Fetcher { _, _ -> HaokeUpdateTransport.Response(404, "") },
            clock = { now },
        )
        assertEquals(ResultKind.CHANNEL_NOT_READY, client404.checkNow(manual = true).kind)

        val mem2 = mutableMapOf<String, String>()
        val store2 = object : HaokeUpdateClient.Store {
            override fun load(scope: String): String? = mem2[scope]

            override fun save(scope: String, json: String) {
                mem2[scope] = json
            }
        }
        val clientOk = HaokeUpdateClient(
            config = config,
            device = device,
            store = store2,
            fetcher = HaokeUpdateTransport.Fetcher { _, _ ->
                HaokeUpdateTransport.Response(200, envelope(validPayloadB64, validSigB64))
            },
            clock = { now },
        )
        clientOk.setLifecycle(nextForeground = true, nextCanPrompt = true)
        assertEquals(ResultKind.UPDATE_AVAILABLE, clientOk.checkNow(manual = false).kind)

        clientOk.dismissOfferLater(20506L)
        now += 120_000L
        assertEquals(ResultKind.SUPPRESSED, clientOk.checkNow(manual = false).kind)
        // Manual bypasses suppression.
        assertEquals(ResultKind.UPDATE_AVAILABLE, clientOk.checkNow(manual = true).kind)

        val mem3 = mutableMapOf<String, String>()
        val store3 = object : HaokeUpdateClient.Store {
            override fun load(scope: String): String? = mem3[scope]

            override fun save(scope: String, json: String) {
                mem3[scope] = json
            }
        }
        var ignoreNow = validNowMs
        val clientIgnore = HaokeUpdateClient(
            config = config,
            device = device,
            store = store3,
            fetcher = HaokeUpdateTransport.Fetcher { _, _ ->
                HaokeUpdateTransport.Response(200, envelope(validPayloadB64, validSigB64))
            },
            clock = { ignoreNow },
        )
        clientIgnore.setLifecycle(nextForeground = true, nextCanPrompt = true)
        assertEquals(ResultKind.UPDATE_AVAILABLE, clientIgnore.checkNow(manual = false).kind)
        clientIgnore.dismissOfferIgnore(20506L)
        ignoreNow += 120_000L
        assertEquals(ResultKind.SUPPRESSED, clientIgnore.checkNow(manual = false).kind)
        assertEquals(ResultKind.UPDATE_AVAILABLE, clientIgnore.checkNow(manual = true).kind)
    }

    private fun expectError(expectedCode: String, block: () -> Unit) {
        try {
            block()
            fail("Expected HaokeUpdateError($expectedCode)")
        } catch (e: HaokeUpdateError) {
            assertEquals(expectedCode, e.code)
        }
    }
}
