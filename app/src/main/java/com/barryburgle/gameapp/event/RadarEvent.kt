package com.barryburgle.gameapp.event

import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.ping.Ping

sealed interface RadarEvent : GenericEvent {
    object SwitchShowLeadLegend : RadarEvent
    object SwitchJustSavedPingsOrSentPings : RadarEvent

    data class EditLead(val lead: Lead, val isUpdatingLead: Boolean = true) : RadarEvent
    object HideLeadDialog : RadarEvent
    data class SetLeadName(val name: String) : RadarEvent
    data class SetLeadCountrySearch(val countrySearch: String) : RadarEvent
    data class SetLeadNationality(val nationality: String) : RadarEvent
    data class SetLeadContact(val contact: String) : RadarEvent
    data class SetLeadContactLookupKey(val contactLookupKey: String) : RadarEvent
    data class SetLeadInstagramUrl(val instagramUrl: String) : RadarEvent
    data class SetLeadAge(val age: String) : RadarEvent
    data class SaveLead(val lead: Lead) : RadarEvent
    data class DeleteLead(val leadId: Long) : RadarEvent
    object ShowPingEditDialog : RadarEvent
    object HidePingEditDialog : RadarEvent
    data class SavePing(val ping: Ping) : RadarEvent
    data class EditPing(val ping: Ping) : RadarEvent
    data class DeletePing(val pingId: Long) : RadarEvent
    data class WriteSentPing(val leadId: Long, val pingId: Long, val sent: Boolean) : RadarEvent
}
