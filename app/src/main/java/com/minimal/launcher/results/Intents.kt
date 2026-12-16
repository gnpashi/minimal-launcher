package com.minimal.launcher.results

import android.app.SearchManager
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock

/** Intent builders shared by typed commands and agent actions. */
object Intents {
    /** Opens the dialer / SMS composer filled in; the user still presses send. No CALL_PHONE needed. */
    fun callOrSms(number: String, sms: Boolean, body: String? = null): Intent =
        if (sms) Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)))
            .apply { if (!body.isNullOrBlank()) putExtra("sms_body", body) }
        else Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))

    /** Calls right away when CALL_PHONE was granted; otherwise opens the dialer with the number. */
    fun call(context: Context, number: String): Intent {
        val granted = context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val action = if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL
        return Intent(action, Uri.parse("tel:" + Uri.encode(number)))
    }

    fun navigate(place: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place)))

    fun alarm(hour: Int, minute: Int, label: String? = null): Intent =
        Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .apply { if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label) }

    fun url(raw: String): Intent {
        val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
        return Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }

    fun webSearch(text: String): Intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text)

    fun webSearchFallback(text: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(text)))
}
