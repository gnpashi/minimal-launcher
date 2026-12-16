package com.minimal.launcher.results

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import com.minimal.launcher.search.SearchKey

data class ContactRecord(val contactId: Long, val name: String, val number: String)

enum class ContactMode(val verb: String, val glyph: Glyph) {
    CALL("חייג", Glyph.CALL),
    WHATSAPP("wa", Glyph.CHAT),
    SMS("הודעה", Glyph.SMS),
}

object ContactActions {
    /** [direct]: CALL places the call itself (if CALL_PHONE was granted) instead of opening the dialer. */
    fun run(context: Context, record: ContactRecord, mode: ContactMode, text: String? = null, direct: Boolean = false) {
        if (mode == ContactMode.CALL && direct) {
            context.startActivity(Intents.call(context, record.number).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        when (mode) {
            ContactMode.CALL, ContactMode.SMS -> context.startActivity(
                Intents.callOrSms(record.number, mode == ContactMode.SMS, text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            ContactMode.WHATSAPP -> WhatsApp.openChat(context, record.contactId, record.number, text)
        }
    }
}

/** A contact under "call …", "sms …" or "wa …". */
class ContactEntry(val record: ContactRecord, private val mode: ContactMode) : ResultItem {
    /** Saved as the command "<verb> <name>", so it can come back among the most used and be pinned. */
    val query = "${mode.verb} ${record.name}"
    override val id = QueryItem.idFor(query)
    override val usageLabel get() = query
    override val customizable = true
    override val label = record.name
    override val subtitle = record.number
    override val glyph = mode.glyph
    override val keys = listOf(SearchKey(record.name))
    override val permission = if (mode == ContactMode.CALL) Manifest.permission.CALL_PHONE else null

    override fun open(context: Context) = ContactActions.run(context, record, mode, direct = true)
}

/** A contact in the regular search: tap / Enter calls, the icons pick WhatsApp or SMS. */
class PersonEntry(val record: ContactRecord) : ResultItem {
    override val id = "person:${record.contactId}"
    override val label = record.name
    override val keys = listOf(SearchKey(record.name))
    override val customizable = true
    override val hasInfo = true
    override val quickActions = ContactMode.entries.map { mode ->
        val permission = if (mode == ContactMode.CALL) Manifest.permission.CALL_PHONE else null
        QuickAction(mode.glyph, permission) { ContactActions.run(it, record, mode, direct = true) }
    }

    override fun open(context: Context) = ContactActions.run(context, record, ContactMode.CALL)

    /** Long press → "info" opens the contact card. */
    override fun openInfo(context: Context) {
        val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, record.contactId)
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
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
