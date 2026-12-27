package cu.chavito.ussd

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/** Stores only parsed fields for the current pending recharge, never the SMS body. */
class RechargeSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val sender = messages.firstOrNull()?.originatingAddress ?: return
        if (messages.any { it.originatingAddress != sender }) return
        val body = messages.joinToString("") { it.messageBody.orEmpty() }
        val nauta = context.getSharedPreferences("nauta_pending", Context.MODE_PRIVATE)
        val nautaStarted = nauta.getLong("started", 0L)
        if (nauta.getBoolean("pending", false) && !nauta.getBoolean("sms_matched", false) && nautaStarted != 0L && System.currentTimeMillis() - nautaStarted in 0..86_400_000L) {
            val receipt = NautaRechargeSms.parseBank(sender, body)
            if (receipt != null && NautaRechargeSms.matches(receipt, nauta.getString("amount", null), nauta.getString("attempt_id", null), nauta.getString("account_hash", null))) {
                nauta.edit().putBoolean("sms_matched", true).putString("paid", receipt.paid.toPlainString()).putString("transaction", receipt.transaction).commit()
            }
        }
        val prefs = context.getSharedPreferences("recharge_pending", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("pending", false) || prefs.getBoolean("sms_matched", false) || prefs.getBoolean("sms_limit", false)) return
        val started = prefs.getLong("started", 0L)
        val elapsed = System.currentTimeMillis() - started
        if (started == 0L || elapsed !in 0..86_400_000L) return
        val failure = RechargeSms.parseLimitFailure(sender, body)
        if (failure != null && RechargeSms.matchesPhone(failure.phone, prefs.getString("id", null), prefs.getString("phone_hash", null))) {
            prefs.edit().putBoolean("sms_limit", true).putString("limit", failure.limit.toPlainString())
                .putString("after_date", failure.afterDate).commit()
            return
        }
        val receipt = RechargeSms.parse(sender, body) ?: return
        if (!RechargeSms.matches(receipt, prefs.getString("amount", null), prefs.getString("id", null), prefs.getString("phone_hash", null))) return
        prefs.edit().putBoolean("sms_matched", true).putString("paid", receipt.paid.toPlainString())
            .putString("transaction", receipt.transaction).commit()
    }
}
