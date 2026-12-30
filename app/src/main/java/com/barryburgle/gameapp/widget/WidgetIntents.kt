package com.barryburgle.gameapp.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import com.barryburgle.gameapp.MainActivity
import com.barryburgle.gameapp.model.enums.ContactTypeEnum
import com.barryburgle.gameapp.model.lead.Lead

object WidgetIntents {
    const val EXTRA_OPEN = "widget_open"
    const val EXTRA_LEAD_ID = "widget_lead_id"
    const val OPEN_LEAD_HISTORY = "lead_history"
    const val OPEN_LEAD_EDIT = "lead_edit"
    const val OPEN_STATS = "stats"
    const val OPEN_HOME = "home"

    fun openAppIntent(
        context: Context,
        open: String? = null,
        leadId: Long? = null
    ): Intent {
        // A unique data URI per widget action prevents Glance's PendingIntents from being
        // conflated when rows differ only by extras (for example different lead ids).
        val uniqueUri = Uri.Builder()
            .scheme("daygame")
            .authority("widget")
            .appendPath(open ?: "app")
            .appendPath((leadId ?: -1L).toString())
            .build()
        return Intent(context, MainActivity::class.java).apply {
            data = uniqueUri
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            if (open != null) putExtra(EXTRA_OPEN, open)
            if (leadId != null) putExtra(EXTRA_LEAD_ID, leadId)
        }
    }

    fun openAppAction(context: Context, open: String? = null, leadId: Long? = null): Action =
        actionStartActivity(openAppIntent(context, open, leadId))

    fun contactIntent(lead: Lead): Intent? {
        val number = lead.contact == ContactTypeEnum.NUMBER.getField() && !lead.contactLookupKey.isNullOrBlank()
        if (number) {
            val uri = Uri.withAppendedPath(
                ContactsContract.Contacts.CONTENT_LOOKUP_URI,
                lead.contactLookupKey
            )
            return Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val social = lead.contact == ContactTypeEnum.SOCIAL.getField() && !lead.instagramUrl.isNullOrBlank()
        if (social) {
            return Intent(Intent.ACTION_VIEW, Uri.parse(lead.instagramUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return null
    }

    fun contactAction(lead: Lead): Action? = contactIntent(lead)?.let { actionStartActivity(it) }
}
