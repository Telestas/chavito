package cu.chavito.ussd

/** Identifies a bank message received while a balance request is pending.
 * It cannot prove the message is a response or attribute it to a specific card.
 */
internal object BalanceSms {
    fun isPotentialResponse(sender: String?, body: String): Boolean =
        AuthenticationSms.isKnownSender(sender) && body.isNotBlank() &&
            !AuthenticationSms.isMetropolitanoSuccess(sender, body) &&
            !AuthenticationSms.isAlreadyAuthenticated(body)
}
