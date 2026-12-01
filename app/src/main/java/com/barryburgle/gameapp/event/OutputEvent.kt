package com.barryburgle.gameapp.event

sealed interface OutputEvent : GenericEvent {
    object SwitchShowIndexFormula : OutputEvent
    object SwitchShowCustomSummaryDialog : OutputEvent
}
