package cu.chavito.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The database key is random; only its AES-GCM wrapped form is stored in preferences. */
class DatabaseKey(private val context: Context) {
    fun load(): ByteArray {
        val prefs = context.getSharedPreferences("database_key", Context.MODE_PRIVATE)
        val encoded = prefs.getString("wrapped", null)
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (encoded == null && context.getDatabasePath("chavito.db").exists()) error("Database key missing")
        val key = (store.getKey(ALIAS, null) as? SecretKey) ?: run {
            check(encoded == null) { "Keystore key missing" }
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            }.generateKey()
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        if (encoded != null) {
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            return cipher.doFinal(bytes.copyOfRange(12, bytes.size))
        }
        val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val wrapped = cipher.iv + cipher.doFinal(passphrase)
        check(prefs.edit().putString("wrapped", Base64.encodeToString(wrapped, Base64.NO_WRAP)).commit())
        return passphrase
    }
    private companion object { const val ALIAS = "chavito_database_key" }
}
