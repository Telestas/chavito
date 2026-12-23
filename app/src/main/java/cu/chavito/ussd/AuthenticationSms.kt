package cu.chavito.ussd

import java.text.Normalizer
import java.util.Locale

/** Matches the observed Metropolitano confirmation; unknown texts remain unclassified. */
internal object AuthenticationSms {
    private fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("\\s+"), " ")
        .trim()

    fun isAlreadyAuthenticated(body: String): Boolean =
        normalize(body).startsWith("usted ya se encuentra autenticado en el sistema")

    fun isKnownSender(sender: String?): Boolean = sender?.trim()?.equals("PAGOxMOVIL", ignoreCase = true) == true

    fun isMetropolitanoSuccess(sender: String?, body: String): Boolean {
        if (!isKnownSender(sender)) return false
        val message = normalize(body)
        return message.contains("usted se ha autenticado en la plataforma de pagos moviles") &&
            message.contains("banco metropolitano")
    }
}
