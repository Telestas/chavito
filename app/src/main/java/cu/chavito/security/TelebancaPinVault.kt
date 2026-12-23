package cu.chavito.security

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores only authenticated encryption of the PIN; the key never leaves Android Keystore. */
class TelebancaPinVault(private val context: Context) {
    private val prefs get() = context.getSharedPreferences("telebanca_vault", Context.MODE_PRIVATE)
    val isEnabled: Boolean get() = prefs.contains("pin")
    val hasDeviceLock: Boolean get() = context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        check(create && !isEnabled && hasDeviceLock) { "PIN key unavailable" }
        val builder = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setUserAuthenticationParameters(60, KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(60)
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply { init(builder.build()) }.generateKey()
    }

    fun save(pin: CharArray) {
        require(pin.size == 4 && pin.all { it in '0'..'9' })
        val bytes = ByteArray(pin.size) { pin[it].code.toByte() }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key(create = true))
            val encrypted = cipher.iv + cipher.doFinal(bytes)
            check(prefs.edit().putString("pin", Base64.encodeToString(encrypted, Base64.NO_WRAP)).commit())
        } finally {
            bytes.fill(0)
            pin.fill('\u0000')
        }
    }

    fun load(): CharArray {
        val encoded = checkNotNull(prefs.getString("pin", null))
        val data = Base64.decode(encoded, Base64.NO_WRAP)
        require(data.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(create = false), GCMParameterSpec(128, data.copyOfRange(0, 12)))
        val decoded = cipher.doFinal(data.copyOfRange(12, data.size))
        return try {
            require(decoded.size == 4 && decoded.all { it.toInt() in '0'.code..'9'.code })
            CharArray(decoded.size) { decoded[it].toInt().toChar() }
        } finally { decoded.fill(0) }
    }

    fun disable() { check(prefs.edit().remove("pin").commit()) }

    private companion object { const val ALIAS = "chavito_telebanca_pin_v1" }
}
