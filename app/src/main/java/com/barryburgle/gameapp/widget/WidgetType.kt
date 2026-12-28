package com.barryburgle.gameapp.widget

enum class WidgetType(
    val id: String,
    val displayName: String,
    val description: String
) {
    SUMMARY_WEEK(
        "summary_week",
        "Summary · Week",
        "Current week summary: sets, contacts, dates and time spent"
    ),
    SUMMARY_MONTH(
        "summary_month",
        "Summary · Month",
        "Current month summary: sets, contacts, dates and time spent"
    ),
    SUMMARY_CHALLENGE(
        "summary_challenge",
        "Summary · Challenge",
        "Current challenge progress with goal, achieved and medal"
    ),
    HEATMAP(
        "heatmap",
        "History heatmap",
        "Scrollable history heatmap with selectable event type"
    ),
    LEADS(
        "leads",
        "Recent leads",
        "Scrollable list of recent leads with edit, history and contact actions"
    );

    companion object {
        fun fromReceiver(className: String?): WidgetType? {
            if (className == null) return null
            return when (className) {
                SummaryWeekWidgetReceiver::class.java.name -> SUMMARY_WEEK
                SummaryMonthWidgetReceiver::class.java.name -> SUMMARY_MONTH
                SummaryChallengeWidgetReceiver::class.java.name -> SUMMARY_CHALLENGE
                HeatmapWidgetReceiver::class.java.name -> HEATMAP
                LeadsWidgetReceiver::class.java.name -> LEADS
                else -> null
            }
        }
    }
}
