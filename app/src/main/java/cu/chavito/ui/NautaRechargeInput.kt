package cu.chavito.ui

import cu.chavito.ussd.NautaTextEncoding

/** Local input checks; account type and server-side limits must still be verified with the provider. */
internal object NautaRechargeInput {
    fun validUsername(value: String): Boolean {
        val text = value.trim()
        val parts = text.split('@')
        return parts.size <= 2 && parts[0].length in 1..20 && parts[0].all { it.isLetterOrDigit() || it == '.' || it == '_' || it == '-' } && NautaTextEncoding.encode(parts[0]) != null && (parts.size == 1 || parts[1].equals("nauta.com.cu", true) || parts[1].equals("nauta.co.cu", true))
    }
    fun validConfirmationPhone(value: String): Boolean = value.isEmpty() || MobileRechargeInput.validPhone(value)
    fun matchesType(value: String, type: String?): Boolean {
        val domain = value.trim().substringAfter('@', "")
        return domain.isEmpty() || domain.equals(if (type == "international") "nauta.com.cu" else "nauta.co.cu", true)
    }
}
