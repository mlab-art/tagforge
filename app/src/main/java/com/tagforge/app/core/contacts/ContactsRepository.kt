package com.tagforge.app.core.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads Gmail/Google contacts via ContactsContract.RawContacts (ACCOUNT_TYPE = "com.google").
 * Extracts structured Name (First / Last / Middle), Organization, Title, Phones, Emails,
 * Websites, Addresses, and Notes for vCard 3.0 creation.
 */
class ContactsRepository(private val context: Context) {

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Queries ContactsContract.RawContacts where ACCOUNT_TYPE = "com.google" and DELETED = 0,
     * returning distinct Gmail accounts sorted alphabetically with contact counts.
     */
    suspend fun getGoogleAccounts(): List<GoogleAccountInfo> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) return@withContext emptyList()

        val counts = linkedMapOf<String, MutableSet<Long>>()
        val projection = arrayOf(
            ContactsContract.RawContacts.ACCOUNT_NAME,
            ContactsContract.RawContacts.CONTACT_ID
        )
        val selection =
            "${ContactsContract.RawContacts.ACCOUNT_TYPE} = ? AND ${ContactsContract.RawContacts.DELETED} = 0"
        val selectionArgs = arrayOf(GOOGLE_ACCOUNT_TYPE)

        runCatching {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.RawContacts.ACCOUNT_NAME} ASC"
            )?.use { cursor ->
                val accountIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_NAME)
                val contactIdx = cursor.getColumnIndex(ContactsContract.RawContacts.CONTACT_ID)
                while (cursor.moveToNext()) {
                    val accountName = cursor.getString(accountIdx)?.trim().orEmpty()
                    val contactId = if (contactIdx >= 0) cursor.getLong(contactIdx) else -1L
                    if (accountName.isNotEmpty() && contactId > 0L) {
                        counts.getOrPut(accountName) { linkedSetOf() }.add(contactId)
                    }
                }
            }
        }

        counts.entries.map { (name, ids) ->
            GoogleAccountInfo(accountName = name, contactCount = ids.size)
        }.sortedBy { it.accountName.lowercase() }
    }

    /**
     * Returns contacts belonging strictly to the selected Gmail account (ACCOUNT_TYPE = "com.google").
     */
    suspend fun getContactsForGoogleAccount(accountName: String): List<ContactSummary> =
        withContext(Dispatchers.IO) {
            if (!hasContactsPermission() || accountName.isBlank()) return@withContext emptyList()

            val contacts = linkedMapOf<Long, ContactSummary>()
            val projection = arrayOf(
                ContactsContract.RawContacts._ID,
                ContactsContract.RawContacts.CONTACT_ID,
                ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY
            )
            val selection =
                "${ContactsContract.RawContacts.ACCOUNT_TYPE} = ? AND " +
                    "${ContactsContract.RawContacts.ACCOUNT_NAME} = ? AND " +
                    "${ContactsContract.RawContacts.DELETED} = 0"
            val selectionArgs = arrayOf(GOOGLE_ACCOUNT_TYPE, accountName)

            runCatching {
                context.contentResolver.query(
                    ContactsContract.RawContacts.CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    "${ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY} ASC"
                )?.use { cursor ->
                    val rawIdIdx = cursor.getColumnIndex(ContactsContract.RawContacts._ID)
                    val contactIdIdx = cursor.getColumnIndex(ContactsContract.RawContacts.CONTACT_ID)
                    val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY)

                    while (cursor.moveToNext()) {
                        val rawId = cursor.getLong(rawIdIdx)
                        val contactId = cursor.getLong(contactIdIdx)
                        val displayName = cursor.getString(nameIdx)?.trim().orEmpty()
                        if (contactId > 0L && displayName.isNotEmpty() && !contacts.containsKey(rawId)) {
                            contacts[rawId] = ContactSummary(
                                contactId = contactId,
                                rawContactId = rawId,
                                displayName = displayName,
                                accountName = accountName
                            )
                        }
                    }
                }
            }

            contacts.values.sortedBy { it.displayName.lowercase() }
        }

    /**
     * Loads all vCard-relevant data fields belonging to a specific RawContact ID,
     * splitting structured name into First Name / Last Name / Middle Name.
     */
    suspend fun loadContactDetail(summary: ContactSummary): ContactDetail = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) {
            return@withContext ContactDetail(
                contactId = summary.contactId,
                rawContactId = summary.rawContactId,
                displayName = summary.displayName,
                accountName = summary.accountName,
                fields = emptyList()
            )
        }

        val fields = mutableListOf<ContactFieldItem>()
        var addedAnyName = false
        var fieldCounter = 0

        val projection = arrayOf(
            ContactsContract.Data.MIMETYPE,
            ContactsContract.Data.DATA1,
            ContactsContract.Data.DATA2,
            ContactsContract.Data.DATA3,
            ContactsContract.Data.DATA4,
            ContactsContract.Data.DATA5
        )
        val selection = "${ContactsContract.Data.RAW_CONTACT_ID} = ?"
        val selectionArgs = arrayOf(summary.rawContactId.toString())

        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val mimeIdx = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
                val d1Idx = cursor.getColumnIndex(ContactsContract.Data.DATA1)
                val d2Idx = cursor.getColumnIndex(ContactsContract.Data.DATA2)
                val d3Idx = cursor.getColumnIndex(ContactsContract.Data.DATA3)
                val d4Idx = cursor.getColumnIndex(ContactsContract.Data.DATA4)
                val d5Idx = cursor.getColumnIndex(ContactsContract.Data.DATA5)

                while (cursor.moveToNext()) {
                    val mime = cursor.getString(mimeIdx) ?: continue
                    val data1 = cursor.getString(d1Idx)?.trim().orEmpty()
                    val data2 = cursor.getString(d2Idx)?.trim().orEmpty()
                    val data3 = cursor.getString(d3Idx)?.trim().orEmpty()
                    val data4 = cursor.getString(d4Idx)?.trim().orEmpty()
                    val data5 = if (d5Idx >= 0) cursor.getString(d5Idx)?.trim().orEmpty() else ""

                    when (mime) {
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                            if (!addedAnyName) {
                                // DATA2 = GIVEN_NAME (Имя), DATA3 = FAMILY_NAME (Фамилия), DATA5 = MIDDLE_NAME (Отчество)
                                if (data2.isNotBlank()) {
                                    fields += ContactFieldItem(
                                        id = "first_${fieldCounter++}",
                                        type = ContactFieldType.FIRST_NAME,
                                        label = "Имя",
                                        value = data2,
                                        selected = true
                                    )
                                    addedAnyName = true
                                }
                                if (data3.isNotBlank()) {
                                    fields += ContactFieldItem(
                                        id = "last_${fieldCounter++}",
                                        type = ContactFieldType.LAST_NAME,
                                        label = "Фамилия",
                                        value = data3,
                                        selected = true
                                    )
                                    addedAnyName = true
                                }
                                if (data5.isNotBlank()) {
                                    fields += ContactFieldItem(
                                        id = "middle_${fieldCounter++}",
                                        type = ContactFieldType.MIDDLE_NAME,
                                        label = "Отчество",
                                        value = data5,
                                        selected = false
                                    )
                                    addedAnyName = true
                                }
                                if (!addedAnyName && data1.isNotBlank()) {
                                    fields += ContactFieldItem(
                                        id = "first_${fieldCounter++}",
                                        type = ContactFieldType.FIRST_NAME,
                                        label = "Имя",
                                        value = data1,
                                        selected = true
                                    )
                                    addedAnyName = true
                                }
                            }
                        }

                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                            if (data1.isNotBlank()) {
                                val phoneType = data2.toIntOrNull()
                                val (ruLabel, vCardSub) = mapPhoneType(phoneType, data3)
                                fields += ContactFieldItem(
                                    id = "tel_${fieldCounter++}",
                                    type = ContactFieldType.PHONE,
                                    label = ruLabel,
                                    value = data1,
                                    vCardSubType = vCardSub,
                                    selected = true
                                )
                            }
                        }

                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                            if (data1.isNotBlank()) {
                                val emailType = data2.toIntOrNull()
                                val (ruLabel, vCardSub) = mapEmailType(emailType, data3)
                                fields += ContactFieldItem(
                                    id = "email_${fieldCounter++}",
                                    type = ContactFieldType.EMAIL,
                                    label = ruLabel,
                                    value = data1,
                                    vCardSubType = vCardSub,
                                    selected = true
                                )
                            }
                        }

                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                            if (data1.isNotBlank()) {
                                fields += ContactFieldItem(
                                    id = "org_${fieldCounter++}",
                                    type = ContactFieldType.ORGANIZATION,
                                    label = "Организация",
                                    value = data1,
                                    selected = true
                                )
                            }
                            if (data4.isNotBlank()) {
                                fields += ContactFieldItem(
                                    id = "title_${fieldCounter++}",
                                    type = ContactFieldType.TITLE,
                                    label = "Должность",
                                    value = data4,
                                    selected = true
                                )
                            }
                        }

                        ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE -> {
                            if (data1.isNotBlank()) {
                                fields += ContactFieldItem(
                                    id = "url_${fieldCounter++}",
                                    type = ContactFieldType.WEBSITE,
                                    label = "Сайт",
                                    value = data1,
                                    selected = false
                                )
                            }
                        }

                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                            if (data1.isNotBlank()) {
                                fields += ContactFieldItem(
                                    id = "adr_${fieldCounter++}",
                                    type = ContactFieldType.ADDRESS,
                                    label = "Адрес",
                                    value = data1.replace("\n", ", "),
                                    selected = false
                                )
                            }
                        }

                        ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                            if (data1.isNotBlank()) {
                                fields += ContactFieldItem(
                                    id = "note_${fieldCounter++}",
                                    type = ContactFieldType.NOTE,
                                    label = "Заметка",
                                    value = data1.take(160),
                                    selected = false
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!addedAnyName && summary.displayName.isNotBlank()) {
            fields.add(
                0,
                ContactFieldItem(
                    id = "first_fallback",
                    type = ContactFieldType.FIRST_NAME,
                    label = "Имя",
                    value = summary.displayName,
                    selected = true
                )
            )
        }

        val unique = fields
            .distinctBy { it.type to it.value.trim().lowercase() }
            .map { it.copy(originalValue = it.value) }

        ContactDetail(
            contactId = summary.contactId,
            rawContactId = summary.rawContactId,
            displayName = summary.displayName,
            accountName = summary.accountName,
            fields = unique
        )
    }

    private fun mapPhoneType(type: Int?, customLabel: String): Pair<String, String?> = when (type) {
        ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> "Номер мобильного" to "CELL"
        ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "Рабочий тел." to "WORK"
        ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "Домашний тел." to "HOME"
        ContactsContract.CommonDataKinds.Phone.TYPE_CUSTOM -> customLabel.ifBlank { "Телефон" } to null
        else -> "Телефон" to "CELL"
    }

    private fun mapEmailType(type: Int?, customLabel: String): Pair<String, String?> = when (type) {
        ContactsContract.CommonDataKinds.Email.TYPE_WORK -> "Рабочий Email" to "WORK"
        ContactsContract.CommonDataKinds.Email.TYPE_HOME -> "Личный Email" to "HOME"
        ContactsContract.CommonDataKinds.Email.TYPE_CUSTOM -> customLabel.ifBlank { "Email" } to null
        else -> "Email" to null
    }

    companion object {
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
    }
}
