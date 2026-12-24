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
    SESSIONS(
        "sessions",
        "Sessions charts",
        "Horizontally scrollable session metric charts"
    ),
    WEEKS(
        "weeks",
        "Weeks charts",
        "Horizontally scrollable weekly metric charts"
    ),
    MONTHS(
        "months",
        "Months charts",
        "Horizontally scrollable monthly metric charts"
    ),
    LEADS(
        "leads",
        "Recent leads",
        "Scrollable list of recent leads with edit, history and contact actions"
    ),
    LIVE_SESSION(
        "live_session",
        "Live session",
        "Start a live session or update its counters from the home screen"
    );

    companion object {
        fun fromReceiver(className: String?): WidgetType? {
            if (className == null) return null
            return when (className) {
                SummaryWeekWidgetReceiver::class.java.name -> SUMMARY_WEEK
                SummaryMonthWidgetReceiver::class.java.name -> SUMMARY_MONTH
                SummaryChallengeWidgetReceiver::class.java.name -> SUMMARY_CHALLENGE
                HeatmapWidgetReceiver::class.java.name -> HEATMAP
                SessionsWidgetReceiver::class.java.name -> SESSIONS
                WeeksWidgetReceiver::class.java.name -> WEEKS
                MonthsWidgetReceiver::class.java.name -> MONTHS
                LeadsWidgetReceiver::class.java.name -> LEADS
                LiveSessionWidgetReceiver::class.java.name -> LIVE_SESSION
                else -> null
            }
        }
    }
}
