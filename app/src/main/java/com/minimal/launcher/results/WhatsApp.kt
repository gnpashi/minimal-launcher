package com.minimal.launcher.results

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import com.minimal.launcher.query.PhoneNumbers
import java.util.Locale

object WhatsApp {
    private const val PACKAGE = "com.whatsapp"
    private const val PROFILE_MIME = "vnd.android.cursor.item/vnd.com.whatsapp.profile"

    /**
     * Opens a chat. A saved contact with WhatsApp opens through its contact data row (like the
     * contacts app does); otherwise, or when there's text to prefill, via a wa.me link.
     */
    fun openChat(context: Context, contactId: Long?, number: String, text: String?) {
        if (text.isNullOrBlank() && contactId != null) {
            profileIntent(context, contactId)?.let { intent ->
                try {
                    context.startActivity(intent)
                    return
                } catch (e: ActivityNotFoundException) {
                    // fall through to wa.me
                }
            }
        }
        context.startActivity(linkIntent(context, number, text))
    }

    /** wa.me link for [number] in local or international format. */
    fun linkIntent(context: Context, number: String, text: String?): Intent {
        val international = PhoneNumbers.toInternational(number, defaultCallingCode(context))
            ?: throw IllegalArgumentException(number)
        val query = if (text.isNullOrBlank()) "" else "?text=" + Uri.encode(text)
        return Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$international$query"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun profileIntent(context: Context, contactId: Long): Intent? = runCatching {
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data._ID),
            "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
            arrayOf(contactId.toString(), PROFILE_MIME),
            null,
        )?.use { c ->
            if (!c.moveToFirst()) return@use null
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, c.getLong(0)), PROFILE_MIME)
                .setPackage(PACKAGE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }.getOrNull()

    private fun defaultCallingCode(context: Context): String? {
        val tm = context.getSystemService(TelephonyManager::class.java)
        val iso = listOfNotNull(tm?.simCountryIso, tm?.networkCountryIso, Locale.getDefault().country)
            .firstOrNull { it.isNotBlank() }
        return PhoneNumbers.callingCode(iso)
    }
}
