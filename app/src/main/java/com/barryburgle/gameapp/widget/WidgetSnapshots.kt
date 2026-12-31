package com.barryburgle.gameapp.widget

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.toArgb
import com.barryburgle.gameapp.database.DaygameAppDatabase
import com.barryburgle.gameapp.manager.SessionManager
import com.barryburgle.gameapp.model.enums.ChallengeTypeEnum
import com.barryburgle.gameapp.model.enums.HeatmapEntityEnum
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.service.challenge.ChallengeMedalService
import com.barryburgle.gameapp.ui.output.ContributionEntry
import com.barryburgle.gameapp.ui.output.getSeries
import com.barryburgle.gameapp.ui.output.state.OutputState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class ChartPoint(
    val y: Float,
    val label: String
)

data class SummaryWidgetData(
    val title: String,
    val empty: Boolean,
    val sets: Int,
    val contacts: Int,
    val dates: Int,
    val chartPoints: List<ChartPoint>
)

data class ChallengeWidgetData(
    val valid: Boolean,
    val name: String = "",
    val typeDescription: String = "",
    val successVerb: String = "",
    val goal: Int = 0,
    val achieved: Double = 0.0,
    val isInteger: Boolean = true,
    val startDate: String = "",
    val endDate: String = "",
    val completionPerc: Float = 0f,
    val medalDescription: String = "",
    val medalColorArgb: Int = AndroidColor.TRANSPARENT
)

data class HeatmapWidgetData(
    val entity: HeatmapEntityEnum,
    val entries: List<ContributionEntry>
)

data class LeadsWidgetData(
    val leads: List<Lead>
)

sealed interface WidgetPayload {
    data class Summary(val data: SummaryWidgetData) : WidgetPayload
    data class Challenge(val data: ChallengeWidgetData) : WidgetPayload
    data class Heatmap(val data: HeatmapWidgetData) : WidgetPayload
    data class Leads(val data: LeadsWidgetData) : WidgetPayload
    data object Empty : WidgetPayload
    data object Error : WidgetPayload
}

data class WidgetRenderData(
    val payload: WidgetPayload,
    val style: WidgetStyle
)

class WidgetRepository(private val context: Context) {

    private val db: DaygameAppDatabase?
        get() = runCatching { DaygameAppDatabase.getInstance(context) }.getOrNull()

    suspend fun load(widgetType: WidgetType, appWidgetId: Int): WidgetRenderData {
        return withContext(Dispatchers.IO) {
            val style = WidgetTheme.resolveStyle(context, appWidgetId)
            val payload = when (widgetType) {
                WidgetType.SUMMARY_WEEK -> WidgetPayload.Summary(loadSummary(SummaryPeriod.WEEK))
                WidgetType.SUMMARY_MONTH -> WidgetPayload.Summary(loadSummary(SummaryPeriod.MONTH))
                WidgetType.SUMMARY_CHALLENGE -> WidgetPayload.Challenge(loadChallenge())
                WidgetType.HEATMAP -> WidgetPayload.Heatmap(
                    loadHeatmap(WidgetPreferences.getHeatmapEntity(context, appWidgetId))
                )
                WidgetType.LEADS -> WidgetPayload.Leads(
                    LeadsWidgetData(loadLeads(WidgetPreferences.getLeadsCount(context, appWidgetId)))
                )
            }
            WidgetRenderData(payload, style)
        }
    }

    private enum class SummaryPeriod { WEEK, MONTH }

    private suspend fun loadSummary(period: SummaryPeriod): SummaryWidgetData {
        val database = db ?: return emptySummary(period)
        val sessions = database.abstractSessionDao.getAll().first()
        val sets = database.setDao.getAll().first()
        val dates = database.dateDao.getAll().first()
        val challenges = database.challengeDao.getByStartDate().first()
        val latestDates = listOfNotNull(
            sessions.firstOrNull()?.date,
            sets.firstOrNull()?.date,
            dates.firstOrNull()?.date,
            challenges.firstOrNull()?.challenge?.startDate
        )
        val noEvents = latestDates.isEmpty()
        if (noEvents) {
            return emptySummary(period)
        }

        val sessionsByWeek = database.aggregatedSessionsDao.groupStatsByWeekNumber().first()
        val datesByWeek = database.aggregatedDatesDao.groupStatsByWeekNumber().first()
        val sessionsByMonth = database.aggregatedSessionsDao.groupStatsByMonth().first()
        val datesByMonth = database.aggregatedDatesDao.groupStatsByMonth().first()

        val weekPeriods = SessionManager.createAggregatedPeriodList(sessionsByWeek, datesByWeek)
        val monthPeriods = SessionManager.createAggregatedPeriodList(sessionsByMonth, datesByMonth)

        val aggregatedSessions = when (period) {
            SummaryPeriod.WEEK -> SessionManager.getAggregatedSessions(weekPeriods)
            SummaryPeriod.MONTH -> SessionManager.getAggregatedSessions(monthPeriods)
        }
        val aggregatedDates = when (period) {
            SummaryPeriod.WEEK -> SessionManager.getAggregatedDates(weekPeriods)
            SummaryPeriod.MONTH -> SessionManager.getAggregatedDates(monthPeriods)
        }

        val lastSession = aggregatedSessions.lastOrNull()
        val lastDate = aggregatedDates.lastOrNull()
        val chartPoints = aggregatedSessions.takeLast(3).mapIndexed { index, item ->
            ChartPoint(
                y = item.sets,
                label = item.label
            )
        }
        return SummaryWidgetData(
            title = when (period) {
                SummaryPeriod.WEEK -> "Last week"
                SummaryPeriod.MONTH -> "Last month"
            },
            empty = false,
            sets = lastSession?.sets?.toInt() ?: 0,
            contacts = lastSession?.contacts?.toInt() ?: 0,
            dates = lastDate?.dates?.toInt() ?: 0,
            chartPoints = chartPoints
        )
    }

    private fun emptySummary(period: SummaryPeriod) = SummaryWidgetData(
        title = when (period) {
            SummaryPeriod.WEEK -> "Last week"
            SummaryPeriod.MONTH -> "Last month"
        },
        empty = true,
        sets = 0,
        contacts = 0,
        dates = 0,
        chartPoints = emptyList()
    )

    private suspend fun loadChallenge(): ChallengeWidgetData {
        val database = db ?: return ChallengeWidgetData(valid = false)
        val lastChallenge = database.challengeDao.getByStartDate().first().firstOrNull()
            ?: return ChallengeWidgetData(valid = false)
        val start = runCatching { FormatService.parseDate(lastChallenge.challenge.startDate) }.getOrNull()
            ?: return ChallengeWidgetData(valid = false)
        val end = runCatching { FormatService.parseDate(lastChallenge.challenge.endDate) }.getOrNull()
            ?: return ChallengeWidgetData(valid = false)
        val now = LocalDate.now()
        val valid = now >= start && now <= end
        val medal = ChallengeMedalService.getMedal(lastChallenge)
        val type = lastChallenge.challenge.type
        return ChallengeWidgetData(
            valid = valid,
            name = lastChallenge.challenge.name.orEmpty(),
            typeDescription = ChallengeTypeEnum.getDescription(type),
            successVerb = ChallengeTypeEnum.getValue(type).getSuccessVerb(),
            goal = lastChallenge.challenge.goal,
            achieved = lastChallenge.achieved,
            isInteger = ChallengeTypeEnum.isTypeAchievedInteger(type),
            startDate = FormatService.getDate(lastChallenge.challenge.startDate),
            endDate = FormatService.getDate(lastChallenge.challenge.endDate),
            completionPerc = lastChallenge.getCompletionPerc().toFloat().coerceIn(0f, 1f),
            medalDescription = medal.getDescription().replace("\n", " "),
            medalColorArgb = medal.getColor().toArgb()
        )
    }

    private suspend fun loadHeatmap(entity: HeatmapEntityEnum): HeatmapWidgetData {
        val database = db ?: return HeatmapWidgetData(entity, emptyList())
        val allSessions = database.abstractSessionDao.getByDate().first()
        val allSets = database.setDao.getByDate().first()
        val allDates = database.dateDao.getByDate().first()
        val allLeads = database.leadDao.getAll().first()
        val leadsMap = allLeads.associateBy { it.id }
        val sessionsByDate = allSessions.groupBy { FormatService.parseDate(it.date) }
        val setsByDate = allSets.groupBy { FormatService.parseDate(it.date) }
        val datesByDate = allDates.filter { it.date != null }
            .groupBy { FormatService.parseDate(it.date!!) }
        val state = OutputState(
            allSessions = allSessions,
            allLeads = allLeads,
            allDates = allDates,
            allSets = allSets
        )
        val entries = getSeries(
            state = state,
            heatmapEntity = entity,
            sessionsByDate = sessionsByDate,
            setsByDate = setsByDate,
            datesByDate = datesByDate,
            leadsMap = leadsMap
        )
        return HeatmapWidgetData(entity, entries)
    }

    /**
     * Only the configured number of most recent leads are sent to the widget. Glance's
     * LazyColumn serializes every item (plus its click intents) into a single RemoteViews parcel,
     * and the Binder transaction limit is ~1 MB: returning the whole lead table makes widget
     * updates fail with TransactionTooLargeException and the launcher keeps showing
     * "Can't show content", so the count is capped by WidgetPreferences.MAX_LEADS_COUNT.
     */
    private suspend fun loadLeads(limit: Int): List<Lead> {
        val count = limit.coerceIn(
            WidgetPreferences.MIN_LEADS_COUNT,
            WidgetPreferences.MAX_LEADS_COUNT
        )
        return db?.leadDao?.getAll()?.first().orEmpty().take(count)
    }
}
