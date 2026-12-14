package com.example

import com.example.pdf.NormalizedRect
import com.example.security.KeystoreVaultCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun `vault crypto encrypts and decrypts payload cleanly`() {
    val payload = "FolioPDF offline AES-256-GCM test payload".toByteArray()
    val encrypted = KeystoreVaultCrypto.encrypt(payload)
    assertFalse(payload.contentEquals(encrypted))
    val decrypted = KeystoreVaultCrypto.decrypt(encrypted)
    assertArrayEquals(payload, decrypted)
  }

  @Test
  fun `normalized rect hit testing detects taps inside bounds`() {
    val rect = NormalizedRect(left = 0.2f, top = 0.3f, width = 0.4f, height = 0.1f)
    assertTrue(rect.contains(0.35f, 0.35f))
    assertFalse(rect.contains(0.80f, 0.80f))
  }
}
