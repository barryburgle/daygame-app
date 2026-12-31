package com.barryburgle.gameapp.ui.tool

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.event.GenericEvent
import com.barryburgle.gameapp.event.ToolEvent
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import com.barryburgle.gameapp.ui.utilities.setting.CountSetting
import com.barryburgle.gameapp.ui.utilities.setting.SwitchSetting

@ExperimentalMaterial3Api
@Composable
fun LiveSessionCard(
    state: ToolsState,
    modifier: Modifier,
    onEvent: (ToolEvent) -> Unit
) {
    GenericSettingsCard("Live Session", modifier) {
        SwitchSetting(
            "Live Session persistent notification", state.liveSessionNotificationEnabled,
            description = "Show persistent notification with set, conversation and contact buttons during Live Session"
        ) {
            onEvent(ToolEvent.SwitchLiveSessionNotification)
        }
        Spacer(modifier = Modifier.height(5.dp))
        SwitchSetting(
            "Pinpoint interactions",
            state.pinPointInteractions,
            description = "When enabled space and time for each new interaction on Live Session are acquired. Requires full location access"
        ) {
            onEvent(ToolEvent.SwitchPinPointInteractions)
        }
        if (state.liveSessionNotificationEnabled) {
            Spacer(modifier = Modifier.height(5.dp))
            SwitchSetting(
                "Show past sticking points",
                state.showStickingPointsInLiveSessionNotificationEnabled && state.liveSessionNotificationEnabled,
                description = "Show the last non-empty sticking points in Live Session persistent notification from past sessions"
            ) {
                onEvent(ToolEvent.SwitchShowStickingPointsInLiveSessionNotification)
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        SwitchSetting(
            "Follow count",
            state.followCount,
            description = "When inserting a live or normal session increases sets if conversations is increased, increases sets and conversations if contacts is increased, increase sets conversations and contacts if a new lead is inserted"
        ) {
            onEvent(ToolEvent.SwitchFollowCount)
        }
        Spacer(modifier = Modifier.height(5.dp))
        SwitchSetting(
            "Live Session sitting reminder", state.liveSessionSittingReminderEnabled,
            description = "Reminds you to have a sit every ${state.liveSessionSittingReminderInterval} minutes during Live Session"
        ) {
            onEvent(ToolEvent.SwitchLiveSessionSittingReminder)
        }
        Spacer(modifier = Modifier.height(5.dp))
        CountSetting(
            text = "Sitting reminder every ${state.liveSessionSittingReminderInterval} minutes",
            count = state.liveSessionSittingReminderInterval,
            countBy = 5,
            onEvent = onEvent as (GenericEvent) -> Unit,
            saveEvent = ToolEvent::SetLiveSessionSittingReminderInterval
        )
        Spacer(modifier = Modifier.height(5.dp))
        SwitchSetting(
            "Remind to write her",
            state.writeHerAfterReminderEnabled,
            description = "If enabled reminds you to write every lead you got after a settable amount of minutes"
        ) {
            onEvent(ToolEvent.SwitchWriteHerReminder)
        }
        Spacer(modifier = Modifier.height(5.dp))
        CountSetting(
            text = "Write her after ${state.writeHerReminderInterval} minutes",
            description = "After every new lead insertion a notification will be scheduled in ${state.writeHerReminderInterval} minutes to remind you to write her",
            count = state.writeHerReminderInterval,
            countBy = 5,
            onEvent = onEvent as (GenericEvent) -> Unit,
            saveEvent = ToolEvent::SetWriteHerReminderInterval
        )
        Spacer(modifier = Modifier.height(5.dp))
        SwitchSetting(
            "Share Live Session", state.liveSessionShareEnabled,
            description = "After starting Live Sessions or inserting any event allows sharing a tweet about it"
        ) {
            onEvent(ToolEvent.SwitchLiveSessionShare)
        }
        Spacer(modifier = Modifier.height(5.dp))
        SwitchSetting(
            "Shake for Daygame Dice", state.liveSessionShakeDiceEnabled,
            description = "While on a Live Session shaking your phone rolls the Daygame Dice challenge"
        ) {
            onEvent(ToolEvent.SwitchLiveSessionShakeDice)
        }
        Spacer(modifier = Modifier.height(5.dp))
        CountSetting(
            text = "Pull o'clock after ${state.pullOClockReminderInterval} minutes",
            description = "Press the stopwatch button on Live Session card just before starting the set and receive ${state.pullOClockReminderInterval} minutes later a gentle stealthy reminder to close/pull for iDate",
            count = state.pullOClockReminderInterval,
            countBy = 1,
            onEvent = onEvent as (GenericEvent) -> Unit,
            saveEvent = ToolEvent::SetPullOClockReminderInterval
        )
    }
}