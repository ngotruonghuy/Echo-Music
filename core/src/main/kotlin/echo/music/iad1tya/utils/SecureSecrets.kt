package echo.music.iad1tya.utils

import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encryption at rest for the YouTube login cookie (InnerTubeCookieKey).
 * The cookie grants full control of the signed-in Google account for this app's purposes,
 * so it must never be stored as plaintext in Preferences DataStore. Values are AES-256-GCM
 * ciphertext (enc:v1 iv ct) using a non-exportable Android Keystore key.
 * Legacy plaintext values are still readable (decode returns them unchanged) so existing
 * installs keep working; callers should migrate them via encode().
 */
object SecureSecrets {
  private const val KEY_ALIAS = "echo_cookie_key_v1"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val PREFIX = "enc:v1:"
  @Volatile private var cachedKey: SecretKey? = null
  private fun key(): SecretKey {
    cachedKey?.let { return it }
    return synchronized(this) {
      cachedKey ?: run {
        val ks = KeyStore.getInstance("AndroidKeyStore")
        ks.load(null)
        val existing = (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        val created = existing ?: KeyGenerator.getInstance(android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
          init(android.security.keystore.KeyGenParameterSpec.Builder(KEY_ALIAS, android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
        cachedKey = created
        created
      }
    }
  }
  fun encode(plain: String): String {
    if (plain.isEmpty()) return plain
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, key())
    val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
    return PREFIX + Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
  }
  fun decode(stored: String?): String? {
    if (stored.isNullOrEmpty()) return stored
    if (!stored.startsWith(PREFIX)) return stored
    val parts = stored.removePrefix(PREFIX).split(":", limit = 2)
    if (parts.size != 2) return null
    return try {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
      cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)).toString(Charsets.UTF_8)
    } catch (e: Exception) { null }
  }
  fun isEncoded(stored: String?): Boolean = stored?.startsWith(PREFIX) == true
}
