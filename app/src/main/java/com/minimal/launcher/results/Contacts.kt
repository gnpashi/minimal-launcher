package com.minimal.launcher.results

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import com.minimal.launcher.search.SearchKey

data class ContactRecord(val contactId: Long, val name: String, val number: String)

/** A contact under "call …" or "sms …". */
class ContactEntry(private val record: ContactRecord, private val sms: Boolean) : ResultItem {
    override val id = (if (sms) "sms:" else "call:") + record.contactId
    override val label = record.name
    override val subtitle = (if (sms) "✉ " else "📞 ") + record.number
    override val keys = listOf(SearchKey(record.name))

    override fun open(context: Context) {
        context.startActivity(Intents.callOrSms(record.number, sms).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

object Intents {
    /** Opens the dialer with the number filled in (no CALL_PHONE permission needed). */
    fun callOrSms(number: String, sms: Boolean): Intent =
        if (sms) Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)))
        else Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
}

/** Phone contacts, read once and cached until [invalidate]. */
class ContactsSource(private val context: Context) {
    @Volatile private var cache: List<ContactRecord>? = null

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun invalidate() {
        cache = null
    }

    /** Blocking; call off the main thread. */
    fun load(): List<ContactRecord> {
        cache?.let { return it }
        if (!hasPermission()) return emptyList()
        val list = mutableListOf<ContactRecord>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                ),
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1) ?: continue
                    val number = c.getString(2) ?: continue
                    list += ContactRecord(c.getLong(0), name, number)
                }
            }
        }
        return list.distinctBy { it.contactId }.also { cache = it }
    }
}
