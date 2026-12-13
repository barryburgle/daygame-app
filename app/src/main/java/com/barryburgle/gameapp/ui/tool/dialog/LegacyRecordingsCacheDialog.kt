package com.barryburgle.gameapp.ui.tool.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.barryburgle.gameapp.service.recording.LegacyCacheDiagnostics
import com.barryburgle.gameapp.ui.utilities.dialog.TrackDialogOverlay
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText

data class LegacyRecordingsCacheProgress(
    val processed: Int,
    val total: Int,
    val cached: Int
)

@Composable
fun LegacyRecordingsCacheDialog(progress: LegacyRecordingsCacheProgress) {
    TrackDialogOverlay()
    val fraction = if (progress.total > 0) {
        (progress.processed.toFloat() / progress.total).coerceIn(0f, 1f)
    } else {
        0f
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        CacheCard {
            LargeTitleText("Scanning legacy recordings folder")
            Spacer(modifier = Modifier.height(12.dp))
            val percent = (fraction * 100).toInt()
            LittleBodyText("Processed $percent% of recordings")
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            LittleBodyText("${progress.cached} recordings scanned")
        }
    }
}

@Composable
fun LegacyRecordingsCacheResultDialog(
    diagnostics: LegacyCacheDiagnostics,
    onDismiss: () -> Unit
) {
    TrackDialogOverlay()

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        CacheCard {
            LargeTitleText("Legacy recordings scan finished")
            Spacer(modifier = Modifier.height(8.dp))
            LittleBodyText(
                "Read ${diagnostics.totalFiles} audio files found in the folder"
            )
            if (diagnostics.filesUnreadable > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                LittleBodyText(
                    "${diagnostics.filesUnreadable} of them could not be opened by the app at all",
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (diagnostics.filesWithFileNameDate > 0) {
                LittleBodyText(
                    "${diagnostics.filesWithFileNameDate} of ${diagnostics.totalFiles} files got their date from the name of the file (like \"Aug 7. 12.12 PM ...\")"
                )
            }
            if (diagnostics.filesWithFallbackDate == 0) {
                if (diagnostics.filesWithFileNameDate == 0) {
                    LittleBodyText("Every file has a readable date inside its own metadata")
                }
            } else {
                LittleBodyText(
                    "${diagnostics.filesWithFallbackDate} of ${diagnostics.totalFiles} files have no readable date inside their metadata: their file modification date was used instead, which is often the day you copied them and not the recording day",
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (diagnostics.duplicateTimestamps > 0) {
                LittleBodyText(
                    "${diagnostics.duplicateTimestamps} files share exactly the same date and time",
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (diagnostics.crowdedMinutes > 0) {
                LittleBodyText(
                    "${diagnostics.crowdedMinutes} single minutes contain 3 or more recordings: those dates look like copy times rather than recording times",
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (diagnostics.duplicateTimestamps > 0 || diagnostics.crowdedMinutes > 0) {
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (diagnostics.matchedEvents == 0) {
                LittleBodyText(
                    "No recording fell inside any event window: nothing will be shown under your cards",
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                LittleBodyText(
                    "${diagnostics.matchedRecordings} recordings matched ${diagnostics.matchedEvents} of ${diagnostics.totalEvents} events"
                )
            }

            if (diagnostics.sampleFileNames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                LittleBodyText(
                    "File names used: ${diagnostics.sampleFileNames.joinToString("  |  ")}"
                )
            }
            if (diagnostics.sampleRawDates.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                LittleBodyText(
                    "Raw dates read from the files: ${diagnostics.sampleRawDates.joinToString("  |  ")}"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                DismissButton { onDismiss() }
            }
        }
    }
}

@Composable
private fun CacheCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth(0.8f)
            .shadow(elevation = 10.dp, shape = RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            content()
        }
    }
}
