package cu.chavito.ussd

import cu.chavito.data.BalanceRefreshControl
import java.text.Normalizer
import java.util.Locale

/** Local accounting is conservative: other applications can consume the bank's quota too. */
internal object BalanceQuota {
    private fun normalize(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()

    fun exhausted(sender: String?, body: String): Boolean = AuthenticationSms.isKnownSender(sender) &&
        normalize(body).contains("ha superado la cantidad de consultas permitidas en el dia")
    fun lastQuery(sender: String?, body: String): Boolean = AuthenticationSms.isKnownSender(sender) &&
        normalize(body).contains("esta es su ultima consulta en el dia")
    fun isDue(control: BalanceRefreshControl, day: String, manual: Boolean): Boolean = manual || control.automaticDay != day
    fun canRequest(control: BalanceRefreshControl, day: String): Boolean =
        control.blockedDay != day && (control.countDay != day || control.count < 12)
    fun reserve(control: BalanceRefreshControl, day: String): BalanceRefreshControl = control.copy(
        countDay = day, count = if (control.countDay == day) control.count + 1 else 1
    )
}
