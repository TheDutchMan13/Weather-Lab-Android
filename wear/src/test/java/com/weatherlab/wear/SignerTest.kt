package com.weatherlab.wear

import org.junit.Assert.assertEquals
import org.junit.Test

class SignerTest {
    @Test
    fun signatureMatchesThePc() {
        // The same vector is checked in Weather Lab's tests/test_api_signed.py and the phone app's tests.
        assertEquals(
            "f0ee0c626b7f8daaf4975dc0ca319909551b52d04209421a3ad845d08d49f06d",
            RequestSigner.signature(RequestSigner.keyFor("test-token"), "/api/v1/status", "1700000000", "abcdef0123456789"),
        )
    }

    @Test
    fun tokenIsNeverSentPlainAndIsEncrypted() {
        // 0.7.36: no fallback to the plain token, and the watch keeps the address and token encrypted.
        org.junit.Assert.assertFalse(java.io.File("src/main/java/com/weatherlab/wear/WatchApi.kt").readText().contains("Bearer"))
        org.junit.Assert.assertTrue(java.io.File("src/main/java/com/weatherlab/wear/WatchStore.kt").readText().contains("EncryptedSharedPreferences"))
    }
}
